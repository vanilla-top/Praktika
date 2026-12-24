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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures

data class Slice(val cat:Category,val amount:Long,val ratio:Float)
data class AnalyticsUiState(val slices:List<Slice>,val spent:Long,val income:Long,val trend:List<Long>)
class CalculateStatsUseCase{
 operator fun invoke(l:Ledger,c:Currency,start:LocalDate,end:LocalDate):AnalyticsUiState{
  val all=l.totals.filter{it.currency==c}
  val rows=all.filter{it.day in start.toString()..end.toString()}
  val expenses=rows.filter{it.type==Kind.EXPENSE}
  val sum=expenses.sumOf{it.amount}
  val slices=expenses.groupBy{it.categoryId}.map{(id,r)->
   val amount=r.sumOf{it.amount}
   Slice(l.category(id),amount,amount.toFloat()/sum)
  }.sortedByDescending{it.amount}
  fun List<Total>.net()=sumOf{if(it.type==Kind.INCOME) it.amount else -it.amount}
  val initial=l.accounts.filter{it.currency==c}.sumOf{it.balance}-all.filter{it.day>=start.toString()}.net()
  val trend=rows.groupBy{it.day}.toSortedMap().values.runningFold(initial){v,r->v+r.net()}
  return AnalyticsUiState(slices,sum,rows.filter{it.type==Kind.INCOME}.sumOf{it.amount},trend)
 }
}
@Composable fun PieChartCanvas(s:AnalyticsUiState,c:Currency){
 var selected by remember(s){mutableIntStateOf(0)}
 val item=s.slices[selected]
 Box(full,contentAlignment=Alignment.Center){
  Canvas(Modifier.size(176.dp).padding(14.dp).pointerInput(s){
   detectTapGestures{p->
    var angle=(Math.toDegrees(kotlin.math.atan2((p.y-size.height/2).toDouble(),(p.x-size.width/2).toDouble()))+450)%360
    for((i,part) in s.slices.withIndex()){
     angle-=part.ratio*360
     if(angle<=0){selected=i;break}
    }
   }
  }){
   var start=-90f
   s.slices.forEachIndexed{i,part->
    val span=360*part.ratio
    drawArc(part.cat.colorHex.tint(),start,span,false,style=Stroke((if(i==selected)22.dp else 14.dp).toPx()))
    start+=span
   }
  }
  Column(horizontalAlignment=Alignment.CenterHorizontally){Sub("%.1f%%".format(item.ratio*100));Hint(item.cat.title)}
 }
 s.slices.forEachIndexed{i,r->
  Row(full.clickable{selected=i},horizontalArrangement=gap,verticalAlignment=Alignment.CenterVertically){
   CategoryIcon(r.cat);Text(r.cat.title,Modifier.weight(1f),fontWeight=if(i==selected)FontWeight.Bold else FontWeight.Normal)
   AmountText(r.amount,c)
  }
 }
}
@Composable fun AnalyticsScreen(l:Ledger,c:Currency){
 val today=LocalDate.now()
 var period by remember{mutableStateOf("Месяц")}
 var from by remember{mutableStateOf(today.withDayOfMonth(1).toString())}
 var to by remember{mutableStateOf(today.toString())}
 Page{
  Choices(listOf("7 дней","Месяц","Период"),period,{it}){period=it}
  if(period=="Период"){
   Row(full,horizontalArrangement=gap){
    OutlinedTextField(from,{from=it},Modifier.weight(1f),label={Text("С")})
    OutlinedTextField(to,{to=it},Modifier.weight(1f),label={Text("По")})
   }
  }
  val start=when(period){"7 дней"->today.minusDays(6);"Месяц"->today.withDayOfMonth(1);else->runCatching{LocalDate.parse(from)}.getOrNull()}
  val end=if(period=="Период") runCatching{LocalDate.parse(to)}.getOrNull() else today
  if(start==null||end==null||start>end||end>today){Hint("Проверьте даты · ГГГГ-ММ-ДД");return@Page}
  val s=remember(l,c,start,end){CalculateStatsUseCase()(l,c,start,end)}
  Panel{
   Hint("Расходы · $start — $end")
   Sub(s.spent.money(c))
   if(s.spent>0) PieChartCanvas(s,c) else Hint("За этот период расходов нет")
   Hint("Доходы за период · "+s.income.money(c))
  }
  Panel{
   Sub("Динамика баланса")
   val points=s.trend
   Hint(points.first().money(c)+" → "+points.last().money(c))
   val color=MaterialTheme.colorScheme.primary
   Canvas(full.height(96.dp).padding(6.dp)){
    val lo=points.min();val hi=points.max()
    fun point(i:Int)=Offset(size.width*i/(points.size-1).coerceAtLeast(1),if(lo==hi)size.height/2 else size.height*(1-(points[i]-lo).toFloat()/(hi-lo)))
    for(i in 1 until points.size) drawLine(color,point(i-1),point(i),3.dp.toPx())
    drawCircle(color,5.dp.toPx(),point(points.lastIndex))
   }
   Hint("По дням с операциями")
  }
  Panel{
   Sub("Доходы и расходы")
   repeat(3){i->
    val m=YearMonth.from(end).minusMonths(i.toLong())
    val r=l.month(c,m.toString())
    Hint(m.toString())
    Text("+ "+r.filter{it.type==Kind.INCOME}.sumOf{it.amount}.money(c)+"    − "+r.filter{it.type==Kind.EXPENSE}.sumOf{it.amount}.money(c))
   }
  }
 }
}
