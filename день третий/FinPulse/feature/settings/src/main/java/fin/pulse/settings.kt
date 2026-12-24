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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.io.OutputStream
class ExportCsvUseCase{
 operator fun invoke(out:OutputStream,l:Ledger,rows:List<Transaction>){
  out.bufferedWriter().use{w->
   w.write("\uFEFFДата;Тип;Счёт;Получатель;Категория;Сумма;Валюта;Комментарий\r\n")
   for(t in rows){
    val a=l.account(t.accountId)
    val fields=listOf(Instant.ofEpochMilli(t.timestamp).toString(),t.type.label,a.name,t.destination?.let{l.account(it).name}.orEmpty(),l.category(t.categoryId).title,t.amount.decimal(),a.currency.name,t.note)
    w.write(fields.joinToString(";"){v->
     val safe=if(v.trimStart().firstOrNull() in listOf('=','+','-','@')) "'"+v else v
     "\""+safe.replace("\"","\"\"")+"\""
    }+"\r\n")
   }
  }
 }
}
@Composable fun AuthScreen(online:Boolean,login:(String,String,String)->Unit,logout:()->Unit){
 Panel{
  Sub("Облачная копия")
  if(online){
   Hint("Синхронизация включена")
   OutlinedButton(logout){Text("Выйти")}
  }else{
   var url by remember{mutableStateOf("")}
   var user by remember{mutableStateOf("")}
   var pass by remember{mutableStateOf("")}
   Hint("При входе данные будут отправлены на указанный сервер. Используйте только доверенный адрес FinPulse.")
   OutlinedTextField(url,{url=it.trim()},full,label={Text("HTTPS-адрес API")},singleLine=true)
   OutlinedTextField(user,{user=it},full,label={Text("Логин")},singleLine=true)
   OutlinedTextField(pass,{pass=it},full,label={Text("Пароль")},visualTransformation=PasswordVisualTransformation(),singleLine=true)
   Button({login(url,user,pass);pass=""},enabled=url.startsWith("https://")&&user.isNotBlank()&&pass.isNotEmpty()){Text("Войти и синхронизировать")}
  }
 }
}
@Composable fun SettingsScreen(l:Ledger,dark:Boolean,theme:(Boolean)->Unit,save:(Account)->Unit,export:()->Unit,online:Boolean,login:(String,String,String)->Unit,logout:()->Unit){
 var show by remember{mutableStateOf(false)}
 var edit by remember{mutableStateOf<Account?>(null)}
 Page{
  Panel{
   Row(full,verticalAlignment=Alignment.CenterVertically){Text("Тёмная тема",Modifier.weight(1f));Switch(dark,theme)}
   OutlinedButton(export,full){Text("Сохранить выписку CSV")}
  }
  Panel{
   Sub("Счета и валюты")
   l.accounts.forEach{a->
    Row(full.clickable{edit=a;show=true}.padding(vertical=9.dp)){
     Text(a.name,Modifier.weight(1f));AmountText(a.balance,a.currency)
    }
   }
   Button({edit=null;show=true},full){Text("Добавить счёт")}
  }
  AuthScreen(online,login,logout)
 }
 if(show){
  var name by remember{mutableStateOf(edit?.name.orEmpty())}
  var c by remember{mutableStateOf(edit?.currency?:Currency.RUB)}
  var amount by remember{mutableStateOf("0")}
  var color by remember{mutableStateOf(edit?.colorHex?:"#008875")}
  AlertDialog({show=false},title={Text("Счёт")},text={Column{
   OutlinedTextField(name,{name=it.take(32)},label={Text("Название")})
   if(edit==null){
    Choices(Currency.entries,c,{it.name}){c=it}
    OutlinedTextField(amount,{amount=it.take(13)},label={Text("Начальный баланс")})
   }
   Row(horizontalArrangement=gap){defaults.take(5).forEach{cat->
    Box(Modifier.padding(vertical=12.dp).size(32.dp).background(cat.colorHex.tint(),RoundedCornerShape(10.dp)).clickable{color=cat.colorHex},contentAlignment=Alignment.Center){if(color==cat.colorHex) Text("✓",color=Color.White)}
   }}
  }},confirmButton={TextButton({
   save(edit?.copy(name=name.trim(),colorHex=color)?:Account(name=name.trim(),currency=c,balance=amount.cents()!!,colorHex=color));show=false
  },enabled=name.isNotBlank() && amount.cents()!=null){Text("Сохранить")}},dismissButton={TextButton({show=false}){Text("Отмена")}})
 }
}
