package fin.pulse

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Base64
import android.view.*
import android.widget.*
import android.text.InputType
import android.text.InputFilter
import android.view.inputmethod.EditorInfo
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal fun pinHash(pin:String,salt:String):String {
 val key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
     .generateSecret(PBEKeySpec(pin.toCharArray(),salt.toByteArray(),120000,256))
 return Base64.encodeToString(key.encoded,Base64.NO_WRAP)
}

class PinActivity:Activity() {
 companion object { internal var granted=false }
 private var first=""
 private var active=false
 private var generation=0
 override fun onStart(){super.onStart();active=true}
 override fun onStop(){active=false;generation++;super.onStop()}
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  val prefs=getSharedPreferences("lock",0)
  val create=!prefs.contains("hash")
  val pad=(resources.displayMetrics.density*28).toInt()
  val page=LinearLayout(this).apply{
   orientation=LinearLayout.VERTICAL
   gravity=Gravity.CENTER
   setPadding(pad,pad,pad,pad)
   setBackgroundColor(0xfff2f6f5.toInt())
   fitsSystemWindows=true
  }
  fun label(value:String,size:Float)=TextView(this).apply{
   text=value;textSize=size;gravity=Gravity.CENTER
   setTextColor(0xff073f3d.toInt());setPadding(0,pad/2,0,pad/2)
   page.addView(this)
  }
  label("FinPulse",34f).setTypeface(null,1)
  val prompt=label(if(create)"Придумайте PIN из 6 цифр" else "Введите PIN",19f)
  val field=EditText(this).apply{
   inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
   filters=arrayOf(InputFilter.LengthFilter(6))
   gravity=Gravity.CENTER
   imeOptions=EditorInfo.IME_ACTION_DONE
   isSaveEnabled=false
   textSize=26f
   contentDescription="PIN"
   page.addView(this,-1,-2)
  }
  val error=label("",15f).apply{setTextColor(0xffaa3020.toInt())}
  val submit=Button(this).apply{
   text=if(create)"Продолжить" else "Войти"
   setTextColor(android.graphics.Color.WHITE)
   backgroundTintList=android.content.res.ColorStateList.valueOf(0xff006d60.toInt())
   page.addView(this,-1,-2)
  }
  submit.setOnClickListener {
   if(!submit.isEnabled || !active)return@setOnClickListener
   val p=field.text.toString()
   field.text.clear()
   error.text=""
   when{
    prefs.getLong("until",0)>System.currentTimeMillis()->error.text="Повторите через минуту"
    !p.matches(Regex("[0-9]{6}"))->error.text="Введите 6 цифр"
    create && first.isEmpty()->{first=p;prompt.text="Повторите PIN"}
    create && p!=first->{first="";prompt.text="Придумайте PIN из 6 цифр";error.text="Коды различаются"}
    else->{
     submit.isEnabled=false
     val attempt=generation
     val salt=prefs.getString("salt",null)?:uid()
     Thread {
      val hash=pinHash(p,salt)
      runOnUiThread {
       submit.isEnabled=true
       if(!active || generation!=attempt || isFinishing || isDestroyed)return@runOnUiThread
       if(create || hash==prefs.getString("hash",null)){
        prefs.edit().putString("hash",hash).putString("salt",salt).putInt("errors",0).apply()
        granted=true
        startActivity(Intent(this,MainActivity::class.java).also{Bench.forward(intent,it)})
        finish()
       }else{
        val n=prefs.getInt("errors",0)+1
        prefs.edit().putInt("errors",n).putLong("until",if(n%5==0)System.currentTimeMillis()+60000 else 0L).apply()
        error.text="Неверный PIN"
       }
      }
     }.start()
    }
   }
  }
  field.setOnEditorActionListener{_,id,_->if(id==EditorInfo.IME_ACTION_DONE){submit.performClick();true}else false}
  setContentView(page)
  Bench.ready(this,field,submit)
 }
}
