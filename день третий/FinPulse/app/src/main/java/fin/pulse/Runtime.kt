package fin.pulse
import android.app.*
import android.content.Context
import androidx.room.Room
import androidx.work.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.*
import androidx.lifecycle.*
import androidx.paging.*
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.YearMonth
import java.util.concurrent.TimeUnit

val Context.preferences by preferencesDataStore("options")
val night=booleanPreferencesKey("dark")
@dagger.Module @InstallIn(SingletonComponent::class)
object Bindings{
 @dagger.Provides @Singleton fun dao(@ApplicationContext context:Context)=Room.databaseBuilder(context,FinPulseDatabase::class.java,"fin.db").build().dao()
 @dagger.Provides @Singleton fun cloud(@ApplicationContext context:Context)=Cloud(context)
}
@HiltAndroidApp class FinPulseApp:Application(),Configuration.Provider{
 override val workManagerConfiguration get()=Configuration.Builder().build()
 @Inject lateinit var lazyDb:dagger.Lazy<TransactionDao>
 val db get()=lazyDb.get()
 @Inject lateinit var lazyCloud:dagger.Lazy<Cloud>
 val cloud get()=lazyCloud.get()
 fun configureWork(){
  getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("limits","Бюджеты",NotificationManager.IMPORTANCE_DEFAULT))
  val periodic=PeriodicWorkRequestBuilder<SyncWorker>(6,TimeUnit.HOURS).setConstraints(net()).build()
  WorkManager.getInstance(this).enqueueUniquePeriodicWork("periodic",ExistingPeriodicWorkPolicy.KEEP,periodic)
 }
 fun net()=Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
 fun schedule(sync:Boolean=true){
  val wm=WorkManager.getInstance(this)
  wm.enqueueUniqueWork("limits",ExistingWorkPolicy.APPEND_OR_REPLACE,OneTimeWorkRequestBuilder<BudgetWorker>().build())
  if(sync && cloud.enabled) wm.enqueueUniqueWork("sync",ExistingWorkPolicy.APPEND_OR_REPLACE,OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(net()).build())
 }
}
class SyncWorker(ctx:Context,p:WorkerParameters):CoroutineWorker(ctx,p){
 override suspend fun doWork():Result{
  val app=applicationContext as FinPulseApp
  if(!app.cloud.enabled)return Result.success()
  return try{
   if(!NetworkMonitor(app).online())return Result.retry()
   val rows=app.db.pending().map{it.change}
   val changes=app.cloud.exchange(rows)
   if(app.cloud.enabled){
    app.db.merge(rows,changes)
    app.schedule(false)
   }
   Result.success()
  }catch(e:Exception){if(runAttemptCount<5)Result.retry() else Result.failure()}
 }
}
class BudgetWorker(ctx:Context,p:WorkerParameters):CoroutineWorker(ctx,p){
 override suspend fun doWork():Result{
  val app=applicationContext as FinPulseApp
  val l=app.db.ledger().first()
  val manager=app.getSystemService(NotificationManager::class.java)
  for(b in l.budgets.filter{it.periodMonth==YearMonth.now().toString()}){
   val level=b.threshold(CheckBudgetLimitUseCase()(l,b))
   if(level>(app.db.level(b.id)?:0)){
    if(!manager.areNotificationsEnabled())continue
    val intent=PendingIntent.getActivity(app,0,android.content.Intent(app,PinActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
    manager.notify(b.id.hashCode(),Notification.Builder(app,"limits").setSmallIcon(android.R.drawable.ic_dialog_info)
     .setContentTitle("Использовано $level% бюджета").setContentText(l.category(b.categoryId).title+" · "+b.currency)
     .setContentIntent(intent).setAutoCancel(true).build())
   }
   app.db.alert(Alert(b.id,level))
  }
  return Result.success()
 }
}
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel class MainVM @Inject constructor(val dao:TransactionDao,val cloud:Cloud,application:Application):ViewModel(){
 val app=application as FinPulseApp
 val dark=app.preferences.data.map{it[night]?:false}
 val connected=MutableStateFlow(cloud.enabled)
 val message=MutableSharedFlow<String>()
 val ledger=dao.ledger().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),Ledger())
 val filter=MutableStateFlow(FilterUseCase())
 val entries=filter.flatMapLatest{f->Pager(PagingConfig(pageSize=60,enablePlaceholders=true,prefetchDistance=60,maxSize=360,jumpThreshold=180)){
  dao.page(f.account,f.category,f.query)
 }.flow.map{page->page.map{it.value}}}.cachedIn(viewModelScope)
 init{change{withContext(Dispatchers.IO){app.configureWork();dao.initialize()}}}
 fun change(action:suspend ()->Unit){
  viewModelScope.launch{
   try{action();app.schedule()}
   catch(e:Exception){message.emit("Не удалось выполнить действие. Проверьте данные и подключение.")}
  }
 }
 fun save(t:Transaction)=change{CreateTransactionUseCase{dao.record(it)}(t)}
 fun export(uri:android.net.Uri)=change{
  withContext(Dispatchers.IO){
   val rows=dao.all().map{it.value}
   ExportCsvUseCase()(app.contentResolver.openOutputStream(uri)!!,ledger.value,rows)
  }
  message.emit("Выписка сохранена")
 }
}
