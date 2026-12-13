package com.tajerplus.admin

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private val JSON = "application/json; charset=utf-8".toMediaType()
private val http = OkHttpClient()
private const val PREFS = "tajer_admin_session"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AdminApp(this) } }
    }
}

private data class AuthSession(val access: String, val refresh: String)
private object Api {
    suspend fun login(email: String, password: String): AuthSession = withContext(Dispatchers.IO) {
        val body = JSONObject().put("email", email).put("password", password).toString().toRequestBody(JSON)
        val req = Request.Builder().url("${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=password").addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY).post(body).build()
        val res = http.newCall(req).execute(); val raw = res.body?.string().orEmpty()
        if (!res.isSuccessful) throw Exception(errorText(raw, "تعذر تسجيل الدخول"))
        val o = JSONObject(raw); AuthSession(o.optString("access_token"), o.optString("refresh_token"))
    }
    suspend fun refresh(refresh: String): AuthSession = withContext(Dispatchers.IO) {
        val body = JSONObject().put("refresh_token", refresh).toString().toRequestBody(JSON)
        val req = Request.Builder().url("${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token").addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY).post(body).build()
        val res = http.newCall(req).execute(); val raw = res.body?.string().orEmpty()
        if (!res.isSuccessful) throw Exception(errorText(raw, "انتهت الجلسة، سجل الدخول مجددًا"))
        val o = JSONObject(raw); AuthSession(o.optString("access_token"), o.optString("refresh_token", refresh))
    }
    suspend fun action(token: String, data: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("${BuildConfig.SUPABASE_URL}/functions/v1/admin-subscriptions").addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY).addHeader("Authorization", "Bearer $token").post(data.toString().toRequestBody(JSON)).build()
        val res = http.newCall(req).execute(); val raw = res.body?.string().orEmpty()
        if (!res.isSuccessful) throw Exception(errorText(raw, "فشل تنفيذ العملية"))
        JSONObject(raw)
    }
    private fun errorText(raw: String, fallback: String): String = try { val o=JSONObject(raw); o.optString("error_description").ifBlank { o.optString("msg").ifBlank { o.optString("error").ifBlank { fallback } } } } catch (_: Exception) { fallback }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminApp(context: Context) {
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var token by remember { mutableStateOf(prefs.getString("access", "") ?: "") }
    var refreshToken by remember { mutableStateOf(prefs.getString("refresh", "") ?: "") }
    var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }; var message by remember { mutableStateOf("حساب المدير الأعلى فقط") }
    var tab by remember { mutableStateOf("users") }
    var users by remember { mutableStateOf(listOf<JSONObject>()) }; var plans by remember { mutableStateOf(listOf<JSONObject>()) }
    var search by remember { mutableStateOf("") }; var targetEmail by remember { mutableStateOf("") }; var selectedPlan by remember { mutableStateOf("") }
    var editingPlanId by remember { mutableStateOf("") }; var planName by remember { mutableStateOf("") }; var planPrice by remember { mutableStateOf("0") }; var planDays by remember { mutableStateOf("30") }
    var title by remember { mutableStateOf("") }; var body by remember { mutableStateOf("") }; var recipient by remember { mutableStateOf("") }
    var versionCode by remember { mutableStateOf("1") }; var versionName by remember { mutableStateOf("1.0.0") }; var apkUrl by remember { mutableStateOf("") }; var forceUpdate by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun ensureSession() {
        if (token.isBlank()) throw Exception("سجل الدخول أولًا")
        try { Api.action(token, JSONObject().put("action", "list_plans")) }
        catch (e: Exception) {
            if (refreshToken.isBlank()) throw e
            val s = Api.refresh(refreshToken); token=s.access; refreshToken=s.refresh
            prefs.edit().putString("access", token).putString("refresh", refreshToken).apply()
            Api.action(token, JSONObject().put("action", "list_plans"))
        }
    }
    fun task(block: suspend () -> Unit) { scope.launch { busy=true; try { block(); message="تمت العملية بنجاح" } catch(e:Exception) { message=e.message ?: "حدث خطأ" } finally { busy=false } } }
    fun loadUsers() = task { ensureSession(); val a=Api.action(token, JSONObject().put("action","list_users")).optJSONArray("users") ?: JSONArray(); users=(0 until a.length()).map{a.getJSONObject(it)} }
    fun loadPlans() = task { ensureSession(); val a=Api.action(token, JSONObject().put("action","list_plans")).optJSONArray("plans") ?: JSONArray(); plans=(0 until a.length()).map{a.getJSONObject(it)}; if(selectedPlan.isBlank() && plans.isNotEmpty()) selectedPlan=plans.first().optString("id") }

    LaunchedEffect(Unit) {
        if (token.isNotBlank()) task { ensureSession(); val u=Api.action(token, JSONObject().put("action","list_users")).optJSONArray("users")?:JSONArray(); users=(0 until u.length()).map{u.getJSONObject(it)}; val p=Api.action(token, JSONObject().put("action","list_plans")).optJSONArray("plans")?:JSONArray(); plans=(0 until p.length()).map{p.getJSONObject(it)} }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Text("تاجر بلس إدارة", style=MaterialTheme.typography.headlineMedium)
            if (token.isBlank()) {
                OutlinedTextField(email,{email=it},Modifier.fillMaxWidth(),label={Text("بريد المدير")},singleLine=true)
                OutlinedTextField(password,{password=it},Modifier.fillMaxWidth(),label={Text("كلمة المرور")},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                Button(onClick={task { val s=Api.login(email.trim(),password); token=s.access; refreshToken=s.refresh; prefs.edit().putString("access",token).putString("refresh",refreshToken).apply(); ensureSession(); val u=Api.action(token,JSONObject().put("action","list_users")).optJSONArray("users")?:JSONArray(); users=(0 until u.length()).map{u.getJSONObject(it)}; val p=Api.action(token,JSONObject().put("action","list_plans")).optJSONArray("plans")?:JSONArray(); plans=(0 until p.length()).map{p.getJSONObject(it)} }},Modifier.fillMaxWidth(),enabled=!busy){Text("تسجيل الدخول")}
            } else {
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) { listOf("users" to "المستخدمون","plans" to "الباقات","messages" to "الرسائل","releases" to "التحديثات").forEach{(k,v)-> FilterChip(tab==k,{tab=k},label={Text(v)})} }
                when(tab){
                    "users" -> {
                        OutlinedTextField(search,{search=it},Modifier.fillMaxWidth(),label={Text("بحث بالبريد الإلكتروني")},singleLine=true)
                        Button(onClick={loadUsers()},enabled=!busy){Text("تحديث المستخدمين (${users.size})")}
                        LazyColumn(Modifier.weight(1f)) { items(users.filter{it.optString("email").contains(search,true)}) { u -> Text("${u.optString("email")}\n${u.optString("id")}",Modifier.fillMaxWidth().padding(8.dp)); HorizontalDivider() } }
                        OutlinedTextField(targetEmail,{targetEmail=it},Modifier.fillMaxWidth(),label={Text("بريد المستخدم المراد تفعيل اشتراكه")},singleLine=true)
                        PlanPicker(plans,selectedPlan){selectedPlan=it}
                        Button(onClick={task { ensureSession(); if(targetEmail.isBlank()) throw Exception("اكتب بريد المستخدم"); Api.action(token,JSONObject().put("action","activate").put("email",targetEmail.trim()).put("plan_id",selectedPlan).put("note","من تطبيق الإدارة")) }},modifier=Modifier.fillMaxWidth(),enabled=!busy&&targetEmail.contains("@")&&selectedPlan.isNotBlank()){Text("تفعيل الباقة بالبريد الإلكتروني")}
                    }
                    "plans" -> {
                        Text(if(editingPlanId.isBlank()) "إضافة باقة جديدة" else "تعديل الباقة المحددة")
                        OutlinedTextField(planName,{planName=it},Modifier.fillMaxWidth(),label={Text("اسم الباقة")},singleLine=true)
                        OutlinedTextField(planPrice,{planPrice=it},Modifier.fillMaxWidth(),label={Text("السعر بالجنيه")},singleLine=true)
                        OutlinedTextField(planDays,{planDays=it},Modifier.fillMaxWidth(),label={Text("المدة بالأيام")},singleLine=true)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(onClick={task { ensureSession(); val d=JSONObject().put("action","save_plan").put("name",planName.trim()).put("price",planPrice.toDouble()).put("duration_days",planDays.toInt()).put("active",true); if(editingPlanId.isNotBlank())d.put("id",editingPlanId); Api.action(token,d); editingPlanId="";planName="";planPrice="0";planDays="30";val a=Api.action(token,JSONObject().put("action","list_plans")).optJSONArray("plans")?:JSONArray();plans=(0 until a.length()).map{a.getJSONObject(it)} },enabled=!busy&&planName.isNotBlank()){Text("حفظ الباقة")}
                            OutlinedButton(onClick={editingPlanId="";planName="";planPrice="0";planDays="30"}){Text("جديد")}
                        }
                        LazyColumn(Modifier.weight(1f)){items(plans){p->
                            Column(Modifier.fillMaxWidth().padding(vertical=8.dp)) {
                                Text("${p.optString("name")} • ${p.optString("price")} ج • ${p.optString("duration_days")} يوم",Modifier.fillMaxWidth())
                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick={editingPlanId=p.optString("id");planName=p.optString("name");planPrice=p.optString("price","0");planDays=p.optString("duration_days","30")}){Text("تعديل")}
                                    TextButton(onClick={task { ensureSession();Api.action(token,JSONObject().put("action","delete_plan").put("id",p.optString("id")));val a=Api.action(token,JSONObject().put("action","list_plans")).optJSONArray("plans")?:JSONArray();plans=(0 until a.length()).map{a.getJSONObject(it)} }}){Text("حذف")}
                                    TextButton(onClick={task { ensureSession();Api.action(token,JSONObject().put("action","save_plan").put("id",p.optString("id")).put("name",p.optString("name")).put("price",p.optDouble("price")).put("duration_days",p.optInt("duration_days")).put("active",!p.optBoolean("active",true)));val a=Api.action(token,JSONObject().put("action","list_plans")).optJSONArray("plans")?:JSONArray();plans=(0 until a.length()).map{a.getJSONObject(it)} }}){Text(if(p.optBoolean("active",true))"تعطيل" else "تفعيل")}
                                }
                            };HorizontalDivider()
                        }}
                        Button(onClick={loadPlans()},enabled=!busy){Text("تحديث الباقات")}
                    }
                    "messages" -> {
                        OutlinedTextField(title,{title=it},Modifier.fillMaxWidth(),label={Text("عنوان الرسالة")})
                        OutlinedTextField(body,{body=it},Modifier.fillMaxWidth().heightIn(min=100.dp),label={Text("نص الرسالة")})
                        OutlinedTextField(recipient,{recipient=it},Modifier.fillMaxWidth(),label={Text("بريد المستلم (اتركه فارغًا للإرسال للجميع)")})
                        Button(onClick={task { ensureSession(); val data=JSONObject().put("action","send_message").put("title",title).put("body",body); if(recipient.isNotBlank()) data.put("recipient_email",recipient.trim()); Api.action(token,data); title="";body="";recipient="" }},enabled=!busy&&title.isNotBlank()&&body.isNotBlank()){Text("إرسال الرسالة")}
                    }
                    "releases" -> {
                        OutlinedTextField(versionCode,{versionCode=it},Modifier.fillMaxWidth(),label={Text("رقم الإصدار")})
                        OutlinedTextField(versionName,{versionName=it},Modifier.fillMaxWidth(),label={Text("اسم الإصدار")})
                        OutlinedTextField(apkUrl,{apkUrl=it},Modifier.fillMaxWidth(),label={Text("رابط APK مباشر https://")})
                        Row { Checkbox(forceUpdate,{forceUpdate=it}); Text("تحديث إجباري",Modifier.padding(top=12.dp)) }
                        Button(onClick={task { ensureSession(); Api.action(token,JSONObject().put("action","publish_release").put("version_code",versionCode.toInt()).put("version_name",versionName).put("apk_url",apkUrl).put("force_update",forceUpdate).put("active",true)) }},enabled=!busy&&apkUrl.startsWith("https://")){Text("نشر التحديث")}
                    }
                }
                OutlinedButton(onClick={token="";refreshToken="";prefs.edit().clear().apply();users=emptyList();plans=emptyList()},Modifier.fillMaxWidth()){Text("تسجيل الخروج")}
            }
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(message,color=MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun PlanPicker(plans: List<JSONObject>, selected: String, onSelect:(String)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=!expanded}) {
        OutlinedTextField(value=plans.firstOrNull{it.optString("id")==selected}?.optString("name") ?: "",onValueChange={},readOnly=true,modifier=Modifier.menuAnchor().fillMaxWidth(),label={Text("اختر الباقة")})
        ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) { plans.filter{it.optBoolean("active",true)}.forEach{p->DropdownMenuItem(text={Text("${p.optString("name")} • ${p.optString("duration_days")} يوم • ${p.optString("price")} ج")},onClick={onSelect(p.optString("id"));expanded=false})} }
    }
}
