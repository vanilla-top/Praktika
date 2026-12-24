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
import androidx.lifecycle.ViewModel
class GetBalanceSummaryUseCase {
 operator fun invoke(l:Ledger,c:Currency)=l.accounts.filter{it.currency==c}.sumOf{it.balance}
}
class DashboardViewModel:ViewModel(){ val summary=GetBalanceSummaryUseCase() }
@Composable fun DashboardScreen(l:Ledger,c:Currency,summary:GetBalanceSummaryUseCase,edit:(Transaction)->Unit){
 Page{
  Surface(full,shape=RoundedCornerShape(26.dp),color=ink,contentColor=Color.White){
   Column(Modifier.padding(22.dp),verticalArrangement=gap){
    Text("ОБЩИЙ БАЛАНС   /   $c",color=mint,letterSpacing=1.sp,fontSize=12.sp)
    Text(summary(l,c).money(c),fontWeight=FontWeight.Bold,fontSize=32.sp)
    HorizontalDivider(color=Color.White.copy(alpha=.18f))
    Text(YearMonth.now().format(DateTimeFormatter.ofPattern("LLLL yyyy",java.util.Locale("ru"))).replaceFirstChar{it.uppercase()})
    Row(full,horizontalArrangement=Arrangement.SpaceBetween){
     listOf(Kind.INCOME,Kind.EXPENSE).forEach{k->
      Column{Text(if(k==Kind.INCOME) "↗ Доходы" else "↘ Расходы",color=mint)
       AmountText(l.month(c).filter{it.type==k}.sumOf{it.amount},c)}
     }
    }
   }
  }
  Panel{
   Sub("Мои счета")
   l.accounts.filter{it.currency==c}.forEach{a->
    Row(full,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=gap){
     Box(Modifier.size(12.dp).background(a.colorHex.tint(),RoundedCornerShape(4.dp)))
     Text(a.name,Modifier.weight(1f));AmountText(a.balance,c)
    }
   }
  }
  Panel{
   Sub("Последние операции")
   if(l.latest.isEmpty()) Hint("Нажмите «+», чтобы записать первый расход или доход.")
   l.latest.forEach{t->EntryRow(l,t){edit(t)}}
  }
 }
}
