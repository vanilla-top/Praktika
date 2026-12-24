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

class CheckBudgetLimitUseCase{
 operator fun invoke(l:Ledger,b:Budget)=l.month(b.currency,b.periodMonth).filter{it.categoryId==b.categoryId}.sumOf{it.amount}
}
@Composable fun BudgetsScreen(l:Ledger,c:Currency,save:(Budget,Boolean)->Unit){
 var month by remember{mutableStateOf(YearMonth.now())}
 var show by remember{mutableStateOf(false)}
 var edit by remember{mutableStateOf<Budget?>(null)}
 Page{
  Row(full,horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   TextButton({month=month.minusMonths(1)}){Text("◀")}
   Sub(month.toString())
   TextButton({month=month.plusMonths(1)}){Text("▶")}
  }
  Button({edit=null;show=true},full){Text("Установить лимит")}
  val limits=l.budgets.filter{it.currency==c && it.periodMonth==month.toString()}
  if(limits.isEmpty()) Hint("На этот месяц лимитов пока нет.")
  limits.forEach{b->
   val spent=CheckBudgetLimitUseCase()(l,b)
   Panel{
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=gap){
     CategoryIcon(l.category(b.categoryId));Text(l.category(b.categoryId).title,Modifier.weight(1f))
     TextButton({edit=b;show=true}){Text("Изменить")}
    }
    Sub(spent.money(c)+" из "+b.limitAmount.money(c))
    LinearProgressIndicator(progress={(spent.toFloat()/b.limitAmount).coerceIn(0f,1f)},modifier=full.height(8.dp),color=when(b.threshold(spent)){100->MaterialTheme.colorScheme.error;0->MaterialTheme.colorScheme.primary;else->Color(0xFFDE8620)})
    Hint(if(spent>b.limitAmount) "Перерасход "+(spent-b.limitAmount).money(c) else "Осталось "+(b.limitAmount-spent).money(c))
   }
  }
 }
 if(show) CreateBudgetDialog(l,c,month,edit,{show=false}){b,d->save(b,d);show=false}
}
@Composable fun CreateBudgetDialog(l:Ledger,c:Currency,m:YearMonth,b:Budget?,close:()->Unit,save:(Budget,Boolean)->Unit){
 val list=l.categories.filter{it.type==Kind.EXPENSE}
 var cat by remember{mutableStateOf(b?.let{l.category(it.categoryId)}?:list.first())}
 val existing=l.budgets.find{it.categoryId==cat.id && it.currency==c && it.periodMonth==m.toString()}
 var amount by remember(cat){mutableStateOf(existing?.limitAmount?.decimal().orEmpty())}
 AlertDialog(close,title={Text("Лимит на $m")},text={Column{
  if(b==null) Choices(list,cat,{it.title}){cat=it} else Sub(cat.title)
  OutlinedTextField(amount,{amount=it.take(13)},label={Text("Сумма, $c")})
  Hint("Предупреждения при 80% и 100%")
  if(existing!=null)TextButton({save(existing,true)}){Text("Убрать лимит")}
 }},confirmButton={TextButton({save(Budget(cat.id,amount.cents()!!,m.toString(),c),false)},enabled=(amount.cents()?:0)>0){Text("Сохранить")}},dismissButton={TextButton(close){Text("Отмена")}})
}
