package fin.pulse
import androidx.room.*
import androidx.paging.PagingSource
import kotlinx.coroutines.flow.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName="accounts",primaryKeys=["id"]) data class A(@Embedded val value:Account,val syncStatus:Status)
@Entity(tableName="categories",primaryKeys=["id"]) data class C(@Embedded val value:Category)
@Entity(tableName="transactions",primaryKeys=["id"],indices=[Index("timestamp"),Index("accountId")]) data class T(@Embedded val value:Transaction)
@Entity(tableName="budgets") data class B(@PrimaryKey val key:String,@Embedded val value:Budget,val syncStatus:Status)
@Entity(primaryKeys=["table","id"]) data class Outbox(@Embedded val change:Change)
@Entity data class Alert(@PrimaryKey val key:String,val level:Int)

@Dao interface AccountDao {
 @Query("SELECT * FROM accounts ORDER BY rowid") fun watchAccounts():Flow<List<A>>
 @Query("SELECT * FROM accounts WHERE id=:id") suspend fun find(id:String):A?
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun put(row:A)
}
@Dao interface BudgetDao {
 @Query("SELECT * FROM budgets") fun watchBudgets():Flow<List<B>>
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun put(row:B)
 @Query("DELETE FROM budgets WHERE key=:key") suspend fun remove(key:String)
 @Query("SELECT level FROM Alert WHERE key=:key") suspend fun level(key:String):Int?
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun alert(row:Alert)
}
const val visible=" FROM transactions WHERE syncStatus!='DELETED' "
@Dao abstract class TransactionDao:AccountDao,BudgetDao {
 @Insert(onConflict=OnConflictStrategy.REPLACE) abstract suspend fun put(row:T)
 @Insert(onConflict=OnConflictStrategy.IGNORE) abstract suspend fun seed(rows:List<C>)
 @Query("SELECT * FROM categories") abstract fun categories():Flow<List<C>>
 @Query("SELECT * "+visible+"ORDER BY timestamp DESC,rowid DESC LIMIT 5") abstract fun latest():Flow<List<T>>
 @Query("SELECT * "+visible+"AND id=:id") abstract suspend fun old(id:String):T?
 @Query("SELECT * "+visible+"ORDER BY timestamp DESC") abstract suspend fun all():List<T>
 @Query("SELECT * "+visible+"AND (:account='' OR accountId=:account OR destination=:account) AND (:cat='' OR categoryId=:cat) AND (instr(lower(note),lower(:q))>0 OR categoryId IN (SELECT id FROM categories WHERE instr(lower(title),lower(:q))>0)) ORDER BY timestamp DESC,rowid DESC")
 abstract fun page(account:String,cat:String,q:String):PagingSource<Int,T>
 @Query("""SELECT t.categoryId,a.currency,date(t.timestamp/1000,'unixepoch','localtime') AS day,t.type,SUM(t.amount) AS amount
 FROM transactions t JOIN accounts a ON t.accountId=a.id WHERE t.syncStatus!='DELETED' AND t.type!='TRANSFER'
 GROUP BY day,a.currency,t.categoryId,t.type ORDER BY day""")
 abstract fun totals():Flow<List<Total>>
 @Insert(onConflict=OnConflictStrategy.REPLACE) abstract suspend fun queue(row:Outbox)
 @Query("SELECT * FROM Outbox") abstract suspend fun pending():List<Outbox>
 @Query("DELETE FROM Outbox WHERE revision=:revision") abstract suspend fun ack(revision:String)
 @Query("UPDATE transactions SET syncStatus='SYNCED' WHERE id=:id AND syncStatus='PENDING'") abstract suspend fun synced(id:String)
 @Query("UPDATE accounts SET syncStatus='SYNCED' WHERE id=:id") abstract suspend fun syncedAccount(id:String)
 @Query("UPDATE budgets SET syncStatus='SYNCED' WHERE key=:id") abstract suspend fun syncedBudget(id:String)
 @Query("SELECT count(*) FROM accounts") abstract suspend fun countAccounts():Int
 @androidx.room.Transaction open suspend fun initialize(){
  seed(defaults.map(::C))
  if(countAccounts()==0) saveAccount(Account("card","Карта",Currency.RUB))
 }
 @androidx.room.Transaction open suspend fun saveAccount(a:Account){
  val previous=find(a.id)?.value
  if(previous!=null) require(previous.currency==a.currency)
  val fresh=a.copy(balance=previous?.balance?:a.opening)
  put(A(fresh,Status.PENDING))
  queue(Outbox(Change("accounts",a.id,Json.encodeToString(fresh))))
 }
 @androidx.room.Transaction open suspend fun budget(b:Budget,delete:Boolean){
  if(delete){ remove(b.id); alert(Alert(b.id,0)) } else put(B(b.id,b,Status.PENDING))
  queue(Outbox(Change("budgets",b.id,Json.encodeToString(b),syncStatus=if(delete) Status.DELETED else Status.PENDING)))
 }
 private suspend fun adjust(t:Transaction,sign:Int){
  require(t.amount>0)
  require((t.type==Kind.TRANSFER)==(t.destination!=null))
  require(t.destination!=t.accountId)
  val currency=find(t.accountId)!!.value.currency
  for(id in listOfNotNull(t.accountId,t.destination)){
   val row=find(id)!!
   require(row.value.currency==currency)
   put(row.copy(value=row.value.copy(balance=Math.addExact(row.value.balance,sign*t.effect(id)))))
  }
 }
 @androidx.room.Transaction open suspend fun record(t:Transaction,remote:Boolean=false){
  old(t.id)?.let{ adjust(it.value,-1) }
  val deleted=t.syncStatus==Status.DELETED
  if(!deleted) adjust(t,1)
  val row=t.copy(syncStatus=if(deleted) Status.DELETED else if(remote) Status.SYNCED else Status.PENDING)
  put(T(row))
  if(!remote) queue(Outbox(Change("transactions",row.id,Json.encodeToString(row),syncStatus=row.syncStatus)))
 }
 @androidx.room.Transaction open suspend fun merge(sent:List<Change>,incoming:List<Change>){
  val current=pending().map{it.change}
  for(s in sent.filter{it in current}){
   ack(s.revision)
   when(s.table){
    "transactions"->synced(s.id)
    "accounts"->syncedAccount(s.id)
    "budgets"->syncedBudget(s.id)
   }
  }
  val dirty=pending().map{it.change.table to it.change.id}.toSet()
  for(s in incoming.sortedBy{it.table}){
   if((s.table to s.id) in dirty) continue
   when(s.table){
    "accounts"->{
     val a=Json.decodeFromString<Account>(s.json)
     require(a.id==s.id)
     val prev=find(a.id)?.value
     if(prev!=null) require(prev.currency==a.currency)
     put(A(a.copy(balance=(prev?.balance?:0)-(prev?.opening?:0)+a.opening),Status.SYNCED))
    }
    "budgets"->if(s.syncStatus==Status.DELETED) remove(s.id) else put(B(s.id,Json.decodeFromString(s.json),Status.SYNCED))
    "transactions"->{
     val t=Json.decodeFromString<Transaction>(s.json)
     require(t.id==s.id)
     record(t.copy(syncStatus=s.syncStatus),true)
    }
   }
  }
 }
 fun ledger()=combine(watchAccounts(),categories(),watchBudgets(),latest(),totals()){a,c,b,t,s->
  Ledger(a.map{it.value},c.map{it.value},b.map{it.value},t.map{it.value},s)
 }
}
@Database(entities=[A::class,B::class,C::class,T::class,Outbox::class,Alert::class],version=1,exportSchema=false)
abstract class FinPulseDatabase:RoomDatabase(){ abstract fun dao():TransactionDao }
