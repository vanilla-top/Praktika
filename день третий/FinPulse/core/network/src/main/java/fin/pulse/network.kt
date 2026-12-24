package fin.pulse
import android.content.Context
import android.net.*
import android.security.keystore.*
import android.util.Base64
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.http.*
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.Serializable

@Serializable data class Packet(val changes:List<Change>)
@Serializable data class Login(val username:String,val password:String)
@Serializable data class Session(val token:String)
interface SyncApiService {
 @POST("login") suspend fun login(@Body credentials:Login):Session
 @POST("sync") suspend fun sync(@Body packet:Packet):Packet
}
class AuthInterceptor(private val token:String):Interceptor{
 override fun intercept(chain:Interceptor.Chain):Response {
  val request=chain.request()
  return chain.proceed(if(token.isBlank()) request else request.newBuilder().header("Authorization","Bearer $token").build())
 }
}
class NetworkMonitor(context:Context){
 private val cm=context.getSystemService(ConnectivityManager::class.java)
 fun online()=cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true
}
class Cloud(context:Context){
 private val prefs=context.getSharedPreferences("cloud",0)
 val enabled get()=prefs.contains("secret")
 private fun cipher()=Cipher.getInstance("AES/GCM/NoPadding")
 private fun key():SecretKey{
  val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  return store.getKey("fin",null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run{
   init(KeyGenParameterSpec.Builder("fin",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
   generateKey()
  }
 }
 private fun api(url:String,token:String=""):SyncApiService{
  require(url.startsWith("https://"))
  return Retrofit.Builder().baseUrl(url.trimEnd('/')+"/")
   .client(OkHttpClient.Builder().followRedirects(false).addInterceptor(AuthInterceptor(token)).build())
   .addConverterFactory(Json.asConverterFactory("application/json".toMediaType()))
   .build().create(SyncApiService::class.java)
 }
 suspend fun connect(url:String,user:String,password:String){
  val owner=url.trimEnd('/')+"|"+user
  require(prefs.getString("owner",owner)==owner)
  val token=api(url).login(Login(user,password)).token
  require(token.isNotBlank())
  val c=cipher().apply{init(Cipher.ENCRYPT_MODE,key())}
  val data=c.iv+c.doFinal(token.toByteArray())
  prefs.edit().putString("owner",owner).putString("url",url).putString("secret",Base64.encodeToString(data,Base64.NO_WRAP)).apply()
 }
 fun logout(){ prefs.edit().remove("secret").apply() }
 suspend fun exchange(changes:List<Change>):List<Change>{
  val data=Base64.decode(prefs.getString("secret",null)!!,Base64.NO_WRAP)
  val c=cipher().apply{init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data,0,12))}
  return api(prefs.getString("url",null)!!,String(c.doFinal(data,12,data.size-12))).sync(Packet(changes)).changes
 }
}
