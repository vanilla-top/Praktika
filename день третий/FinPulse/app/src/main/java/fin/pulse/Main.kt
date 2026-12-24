package fin.pulse
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import java.time.*
import java.time.format.DateTimeFormatter
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.navigation.compose.*
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.datastore.preferences.core.edit
import androidx.paging.compose.collectAsLazyPagingItems
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable
import kotlinx.coroutines.*

@Serializable object Home
@Serializable object Entries
@Serializable object Limits
@Serializable object Stats
@Serializable object Options

@AndroidEntryPoint class MainActivity:ComponentActivity(){
 private val vm:MainVM by viewModels()
 private val dashboard:DashboardViewModel by viewModels()

 private var external=false
 override fun onStop(){super.onStop();if(!external && !isChangingConfigurations) finish()}
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
  if(!PinActivity.granted){
   startActivity(android.content.Intent(this,PinActivity::class.java))
   finish()
   return
  }
  PinActivity.granted=false
  enableEdgeToEdge()
  setContent{
   val dark by vm.dark.collectAsState(false)
   FinPulseTheme(dark){
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
     val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){
      external=false
      if(it!=null)vm.export(it)
     }
     BottomBarNavHost(vm,dashboard){external=true;export.launch("FinPulse-"+LocalDate.now()+".csv")}
    }
   }
  }
 }
}
@Composable fun BottomBarNavHost(vm:MainVM,dashboard:DashboardViewModel,export:()->Unit){
 val l by vm.ledger.collectAsState()
 val dark by vm.dark.collectAsState(false)
 val connected by vm.connected.collectAsState()
 val host=rememberNavController()
 val entry by host.currentBackStackEntryAsState()
 val dest=entry?.destination
 val index=when{
  dest?.hasRoute<Entries>()==true->1
  dest?.hasRoute<Limits>()==true->2
  dest?.hasRoute<Stats>()==true->3
  dest?.hasRoute<Options>()==true->4
  else->0
 }
 val names=listOf("Главная","Операции","Бюджеты","Аналитика","Настройки")
 val icons=listOf(Icons.Default.Home,Icons.Default.List,Icons.Default.CheckCircle,Icons.Default.DateRange)
 var currency by remember{mutableStateOf(Currency.RUB)}
 var editing by remember{mutableStateOf<Transaction?>(null)}
 var sheet by remember{mutableStateOf(false)}
 val editRow:(Transaction)->Unit={editing=it;sheet=true}
 val snack=remember{SnackbarHostState()}
 LaunchedEffect(Unit){vm.message.collect{snack.showSnackbar(it)}}
 val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){vm.app.schedule(false)}
 if(l.accounts.isEmpty()||l.categories.isEmpty()){Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator()};return}
 Scaffold(snackbarHost={SnackbarHost(snack)},topBar={
  Column(Modifier.statusBarsPadding().padding(horizontal=16.dp)){
   Row(full,verticalAlignment=Alignment.CenterVertically){
    Text(if(index==0)"FinPulse" else names[index],Modifier.weight(1f),fontSize=26.sp,fontWeight=FontWeight.Bold)
    IconButton({if(index==4)host.popBackStack() else host.navigate(Options)}){
     Icon(if(index==4) Icons.Default.Close else Icons.Default.Settings,"Настройки")
    }
   }
   val currencies=l.accounts.map{it.currency}.distinct().sorted()
   if(index!=1&&index!=4&&currencies.size>1)Choices(currencies,currency,{it.name}){currency=it}
  }
 },bottomBar={
  NavigationBar{
   icons.forEachIndexed{i,icon->
    NavigationBarItem(index==i,{
     host.popBackStack<Home>(false)
     when(i){1->host.navigate(Entries);2->host.navigate(Limits);3->host.navigate(Stats)}
    },{Icon(icon,names[i])},label={Text(names[i],fontSize=11.sp,maxLines=1)})
   }
  }
 },floatingActionButton={
  if(index<2) FloatingActionButton({editing=null;sheet=true},containerColor=MaterialTheme.colorScheme.primary){Icon(Icons.Default.Add,"Добавить")}
 }){padding->
  NavHost(host,Home,Modifier.padding(padding)){
   composable<Home>{Bench.home{host.navigate(Entries)};DashboardScreen(l,currency,dashboard.summary,editRow)}
   composable<Entries>{
    val f by vm.filter.collectAsState()
    val rows=vm.entries.collectAsLazyPagingItems()
    val scroll=rememberLazyListState()
    TransactionsListScreen(l,rows,f,{vm.filter.value=it},editRow,scroll)
    Bench.list(scroll,rows)
   }
   composable<Limits>{BudgetsScreen(l,currency){b,d->
    vm.change{vm.dao.budget(b,d)}
    if(!d && android.os.Build.VERSION.SDK_INT>=33)permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
   }}
   composable<Stats>{AnalyticsScreen(l,currency)}
   composable<Options>{SettingsScreen(l,dark,{v->vm.change{vm.app.preferences.edit{it[night]=v}}},{a->vm.change{vm.dao.saveAccount(a)}},export,connected,
    {url,user,pass->vm.change{vm.cloud.connect(url,user,pass);vm.connected.value=true}},
    {vm.cloud.logout();vm.connected.value=false})}
  }
 }
 if(sheet)AddTransactionSheet(l,currency,editing,{sheet=false}){vm.save(it);sheet=false}
}
