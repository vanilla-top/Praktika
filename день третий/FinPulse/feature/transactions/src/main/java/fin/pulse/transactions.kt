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
import androidx.paging.compose.*
data class FilterUseCase(val account:String="",val category:String="",val query:String="")
class CreateTransactionUseCase(private val save:suspend (Transaction)->Unit){
 suspend operator fun invoke(t:Transaction){
  require(t.amount>0 && t.accountId!=t.destination)
  save(t)
 }
}
@Composable fun TransactionsListScreen(l:Ledger,items:LazyPagingItems<Transaction>,f:FilterUseCase,filter:(FilterUseCase)->Unit,edit:(Transaction)->Unit,scroll:LazyListState){
 Column(Modifier.padding(horizontal=16.dp)){
  OutlinedTextField(f.query,{filter(f.copy(query=it))},full,label={Text("Поиск по комментарию или категории")},singleLine=true)
  Choices(listOf("")+l.accounts.map{it.id},f.account,{if(it=="") "Все счета" else l.account(it).name}){filter(f.copy(account=it))}
  Choices(listOf("")+l.categories.map{it.id},f.category,{if(it=="") "Все категории" else l.category(it).title}){filter(f.copy(category=it))}
  LazyColumn(state=scroll,contentPadding=PaddingValues(bottom=100.dp)){
   if(items.itemCount==0)item{Hint("Нет подходящих операций")}
   items(items.itemCount,key=items.itemKey{it.id}){i->
    val t=items[i]
    if(t==null) Spacer(full.height(60.dp)) else {
     if(i==0 || items.peek(i-1)?.timestamp?.date()!=t.timestamp.date()){
      Spacer(Modifier.height(14.dp));Sub(t.timestamp.date().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")))
     }
     EntryRow(l,t){edit(t)}
    }
   }
  }
 }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AddTransactionSheet(l:Ledger,c:Currency,t:Transaction?,close:()->Unit,save:(Transaction)->Unit){
 var kind by remember{mutableStateOf(t?.type?:Kind.EXPENSE)}
 var account by remember{mutableStateOf(t?.accountId?:l.accounts.first{it.currency==c}.id)}
 val currency=l.account(account).currency
 val targets=l.accounts.filter{it.currency==currency && it.id!=account}
 var dest by remember(account){mutableStateOf(targets.find{it.id==t?.destination}?:targets.firstOrNull())}
 val cats=l.categories.filter{it.type==kind}
 var cat by remember(kind){mutableStateOf(cats.find{it.id==t?.categoryId}?:cats.first())}
 var amount by remember{mutableStateOf(t?.amount?.decimal()?.replace('.',',').orEmpty())}
 var note by remember{mutableStateOf(t?.note.orEmpty())}
 var date by remember{mutableStateOf((t?.timestamp?.date()?:LocalDate.now()).toString())}
 var confirm by remember{mutableStateOf(false)}
 ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
 Column(Modifier.padding(horizontal=18.dp).verticalScroll(rememberScrollState()).imePadding()){
  Choices(Kind.entries,kind,{it.label}){kind=it}
  Text(amount.ifBlank{"0"}+" "+currency.sign,fontSize=32.sp,fontWeight=FontWeight.Bold)
  Choices(l.accounts.map{it.id},account,{l.account(it).name+" "+l.account(it).currency.sign}){account=it}
  if(kind==Kind.TRANSFER){
   Hint(if(targets.isEmpty()) "Создайте второй счёт в той же валюте" else "Куда перевести")
   Choices(targets,dest,{it?.name.orEmpty()}){dest=it}
  }else Choices(cats,cat,{it.title}){cat=it}
  NumPadView(amount){amount=it}
  val day=runCatching{LocalDate.parse(date)}.getOrNull()?.takeUnless{it.isAfter(LocalDate.now())}
  val value=amount.cents()?:0
  Button({
   val time=when(day){
    t?.timestamp?.date()->t!!.timestamp
    LocalDate.now()->System.currentTimeMillis()
    else->day!!.millis()
   }
   save(Transaction(t?.id?:uid(),account,cat.id,value,kind,time,note,if(kind==Kind.TRANSFER)dest?.id else null))
  },full,enabled=value>0 && day!=null && (kind!=Kind.TRANSFER || dest!=null)){Text("Сохранить")}
  OutlinedTextField(note,{note=it.take(300)},full,label={Text("Комментарий")})
  OutlinedTextField(date,{date=it},full,label={Text("Дата · ГГГГ-ММ-ДД")},isError=day==null)
  if(t!=null) TextButton({confirm=true}){Text("Удалить операцию",color=MaterialTheme.colorScheme.error)}
  Spacer(Modifier.height(30.dp))
 }
 }
 if(confirm && t!=null) AlertDialog({confirm=false},title={Text("Удалить операцию?")},confirmButton={TextButton({save(t.copy(syncStatus=Status.DELETED))}){Text("Удалить")}},dismissButton={TextButton({confirm=false}){Text("Отмена")}})
}
