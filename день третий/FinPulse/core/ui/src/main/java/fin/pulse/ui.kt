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

val full=Modifier.fillMaxWidth()
val gap=Arrangement.spacedBy(12.dp)
val mint=Color(0xFF85F0CC)
val ink=Color(0xFF073F3D)
@Composable fun FinPulseTheme(dark:Boolean,content:@Composable ()->Unit){
 val colors=if(dark) darkColorScheme(primary=mint,onPrimary=ink,background=Color(0xFF101A1B),surface=Color(0xFF172527),secondaryContainer=ink,onSecondaryContainer=mint)
 else lightColorScheme(primary=Color(0xFF006D60),background=Color(0xFFF2F6F5),surface=Color.White,secondaryContainer=Color(0xFFCEF3E7),onSecondaryContainer=ink)
 MaterialTheme(colorScheme=colors,content=content)
}
@Composable fun Panel(body:@Composable ColumnScope.()->Unit){
 Surface(full,shape=RoundedCornerShape(22.dp)){
  Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp),content=body)
 }
}
@Composable fun Page(body:@Composable ColumnScope.()->Unit){
 Column(full.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=gap){
  body()
  Spacer(Modifier.height(76.dp))
 }
}
@Composable fun Sub(title:String)=Text(title,fontSize=18.sp,fontWeight=FontWeight.Bold)
@Composable fun Hint(title:String)=Text(title,color=LocalContentColor.current.copy(alpha=.68f),fontSize=14.sp)
@Composable fun <V> Choices(list:List<V>,current:V,label:(V)->String,onPick:(V)->Unit){
 Row(full.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){
  list.forEach{v->FilterChip(current==v,{onPick(v)},{Text(label(v))})}
 }
}
fun Long.money(c:Currency)=String.format(java.util.Locale.forLanguageTag("ru-RU"),"%,.2f",java.math.BigDecimal.valueOf(this,2))+" "+c.sign
@Composable fun AmountText(value:Long,c:Currency)=Text(value.money(c),fontWeight=FontWeight.SemiBold)
fun String.tint()=Color(android.graphics.Color.parseColor(this))
@Composable fun CategoryIcon(c:Category){
 val icon=when(c.iconName){
 "cart"->Icons.Default.ShoppingCart
 "home"->Icons.Default.Home
 "star"->Icons.Default.Star
 "plus"->Icons.Default.Add
 "work"->Icons.Default.AccountBox
 "more"->Icons.Default.MoreVert
 else->Icons.Default.ArrowForward
 }
 Surface(shape=RoundedCornerShape(14.dp),color=c.colorHex.tint().copy(alpha=.14f)){
  Icon(icon,null,Modifier.padding(10.dp),tint=c.colorHex.tint())
 }
}
@Composable fun EntryRow(l:Ledger,t:Transaction,click:()->Unit){
 val a=l.accounts.find{it.id==t.accountId}?:return
 val c=l.categories.find{it.id==t.categoryId}?:return
 Row(full.clickable(onClick=click).padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=gap){
  CategoryIcon(c)
  Column(Modifier.weight(1f)){
   Text(c.title,fontWeight=FontWeight.Medium)
   Hint(a.name+(t.destination?.let{" → "+l.accounts.find{a->a.id==it}?.name}.orEmpty())+if(t.note.isBlank()) "" else " · "+t.note)
  }
  AmountText(if(t.type==Kind.EXPENSE) -t.amount else t.amount,a.currency)
 }
}
@Composable fun NumPadView(value:String,set:(String)->Unit){
 listOf("123","456","789",",0⌫").forEach{line->
 Row(full,horizontalArrangement=gap){
  line.forEach{ch->FilledTonalButton({
   val next=if(ch=='⌫') value.dropLast(1) else value+ch
   if(next.matches(Regex("[0-9]{0,10}(,[0-9]{0,2})?"))) set(next)
  },Modifier.weight(1f)){Text("$ch",fontSize=20.sp)}}
 }
 }
}
