package fin.pulse

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.paging.compose.LazyPagingItems
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

private const val TAG="FinPulseTest"
private const val PIN="582406"
private fun log(s:String){Log.i(TAG,s)}
private fun now()=SystemClock.elapsedRealtime()

class SeedActivity:Activity(){
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  check(packageName=="fin.pulse.app.perf")
  setContentView(TextView(this).apply{text="FinPulse · 10 000";textSize=26f})
  Thread {
   try {
    val start=now()
    val db=Room.databaseBuilder(applicationContext,FinPulseDatabase::class.java,"fin.db").build()
    runBlocking{db.dao().initialize()}
    val sql=db.openHelper.writableDatabase
    sql.beginTransaction()
    try {
     val statement=sql.compileStatement("INSERT OR REPLACE INTO transactions(id,accountId,categoryId,amount,type,timestamp,note,syncStatus) VALUES (?, 'card', ?, ?, ?, ?, ?, 'SYNCED')")
     val timestamp=System.currentTimeMillis()
     val cats=listOf("food","bus","home","fun","other","salary")
     for (i in 0 until 10000){
      val cat=cats[i%cats.size]
      statement.bindString(1,"sample-$i")
      statement.bindString(2,cat)
      statement.bindLong(3,100L+(i*7919L)%50000)
      statement.bindString(4,if(cat=="salary")"INCOME" else "EXPENSE")
      statement.bindLong(5,timestamp-i*900000L)
      statement.bindString(6,"Тестовая операция "+(i+1))
      statement.executeInsert()
     }
     statement.close()
     sql.execSQL("UPDATE accounts SET balance=opening+(SELECT SUM(CASE WHEN type='INCOME' THEN amount ELSE -amount END) FROM transactions WHERE accountId='card') WHERE id='card'")
     sql.setTransactionSuccessful()
    }finally{sql.endTransaction()}
    val count=sql.query("SELECT COUNT(*) FROM transactions WHERE syncStatus!='DELETED'").use{it.moveToFirst();it.getInt(0)}
    db.close()
    check(count==10000)
    val salt=uid()
    check(getSharedPreferences("lock",0).edit().putString("salt",salt).putString("hash",pinHash(PIN,salt)).commit())
    log("SEEDED count=$count elapsedMs="+(now()-start))
   } catch(e:Throwable){Log.e(TAG,"ERROR seed",e)}
   runOnUiThread{finish()}
  }.start()
 }
}

internal object Bench{
 private var loginAt=0L
 private var started=false
 fun ready(activity:Activity,field:EditText,button:Button){
  field.post{
   log("PIN_READY")
   if(activity.intent.getBooleanExtra("scrollTest",false)){
    field.postDelayed({
     loginAt=now()
     field.setText(PIN)
     button.performClick()
     log("LOGIN_SUBMITTED")
    },1200)
   }
  }
 }
 fun forward(from:Intent,to:Intent){to.putExtra("scrollTest",from.getBooleanExtra("scrollTest",false))}
 @Composable fun home(open:()->Unit){
  val activity=LocalContext.current as Activity
  if(activity.intent.getBooleanExtra("scrollTest",false) && !started) LaunchedEffect(Unit){
   withFrameNanos{}
   withFrameNanos{}
   log("DASHBOARD afterLoginMs="+(now()-loginAt))
   delay(1000)
   started=true
   open()
  }
 }
 @Composable fun list(state:LazyListState,items:LazyPagingItems<Transaction>){
  if(!started)return
  LaunchedEffect(state){
   try{
    withTimeout(120000){snapshotFlow{items.itemCount}.first{it==10000}}
    log("LIST count="+items.itemCount)
    for (pos in listOf(0,5000,9900)){
     val before=now()
     state.scrollToItem(pos)
     withTimeout(90000){
      while(items[pos]==null || items[pos+5]==null)delay(40)
     }
     check(items[pos]?.id=="sample-$pos")
     log("PAGE index=$pos loadedMs="+(now()-before))
     delay(1200)
     val height=state.layoutInfo.viewportSize.height
     check(height>0)
     val samples=mutableListOf<Long>()
     var blanks=0
     log("BEGIN index=$pos")
     val start=now()
     coroutineScope{
      val monitor=launch(start=CoroutineStart.UNDISPATCHED){
       var last=withFrameNanos{it}
       while(isActive){
        val next=withFrameNanos{it}
        samples.add((next-last)/1000)
        if(items.peek(state.firstVisibleItemIndex)==null)blanks++
        last=next
       }
      }
      state.animateScrollBy(height*4f,tween(5000,easing=LinearEasing))
      monitor.cancelAndJoin()
     }
     val elapsed=now()-start
     val end=state.firstVisibleItemIndex
     check(end>pos && samples.isNotEmpty())
     log("END index=$pos reached=$end elapsedMs=$elapsed blankFrames=$blanks samples="+samples.size)
     samples.chunked(150).forEach{log("FRAME_US index=$pos values="+it.joinToString(","))}
    }
    log("COMPLETE")
   }catch(e:Exception){Log.e(TAG,"ERROR scroll",e)}
  }
 }
}
