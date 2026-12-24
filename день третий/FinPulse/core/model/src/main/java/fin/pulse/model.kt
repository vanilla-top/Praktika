package fin.pulse
import kotlinx.serialization.Serializable
import java.time.*
import java.util.UUID
import java.math.BigDecimal

enum class Currency(val sign:String){ RUB("₽"), USD("$"), EUR("€") }
enum class Kind(val label:String){ EXPENSE("Расход"), INCOME("Доход"), TRANSFER("Перевод") }
enum class Status { SYNCED, PENDING, DELETED }
fun uid()=UUID.randomUUID().toString()
fun Long.date():LocalDate=Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
fun LocalDate.millis()=atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
fun String.cents()=runCatching { replace(',','.').toBigDecimal().movePointRight(2).longValueExact() }.getOrNull()
fun Long.decimal()=BigDecimal.valueOf(this,2).toPlainString()
@Serializable data class Account(val id:String=uid(),val name:String,val currency:Currency,val balance:Long=0,val colorHex:String="#008875",val opening:Long=balance)
@Serializable data class Category(val id:String,val title:String,val type:Kind,val iconName:String,val colorHex:String)
@Serializable data class Transaction(val id:String=uid(),val accountId:String,val categoryId:String,val amount:Long,val type:Kind,val timestamp:Long,val note:String="",val destination:String?=null,val syncStatus:Status=Status.PENDING){
 fun effect(id:String):Long=when(id){
 accountId->if(type==Kind.INCOME) amount else -amount
 destination->amount
 else->0L
 }
}
@Serializable data class Budget(val categoryId:String,val limitAmount:Long,val periodMonth:String,val currency:Currency,val notifyAtPercent:Int=80){
 val id get()="$periodMonth-$categoryId-$currency"
 fun threshold(spent:Long)=when{
 spent>=limitAmount->100
 spent.toBigDecimal()*100.toBigDecimal()>=limitAmount.toBigDecimal()*notifyAtPercent.toBigDecimal()->notifyAtPercent
 else->0
 }
}
data class Total(val categoryId:String,val currency:Currency,val day:String,val type:Kind,val amount:Long)
data class Ledger(val accounts:List<Account> = emptyList(),val categories:List<Category> = emptyList(),val budgets:List<Budget> = emptyList(),val latest:List<Transaction> = emptyList(),val totals:List<Total> = emptyList()){
 fun category(id:String)=categories.first{it.id==id}
 fun account(id:String)=accounts.first{it.id==id}
 fun month(c:Currency,m:String=YearMonth.now().toString())=totals.filter{it.currency==c && it.day.startsWith(m)}
}
@Serializable data class Change(val table:String,val id:String,val json:String,val revision:String=uid(),val syncStatus:Status=Status.PENDING)
val defaults=listOf(
 Category("food","Продукты",Kind.EXPENSE,"cart","#008875"),
 Category("bus","Транспорт",Kind.EXPENSE,"arrow","#5266CF"),
 Category("home","Дом",Kind.EXPENSE,"home","#CB713B"),
 Category("fun","Досуг",Kind.EXPENSE,"star","#AD589F"),
 Category("other","Прочее",Kind.EXPENSE,"more","#64778B"),
 Category("salary","Зарплата",Kind.INCOME,"work","#008875"),
 Category("bonus","Другой доход",Kind.INCOME,"plus","#317FB2"),
 Category("move","Перевод",Kind.TRANSFER,"arrow","#5266CF")
)
