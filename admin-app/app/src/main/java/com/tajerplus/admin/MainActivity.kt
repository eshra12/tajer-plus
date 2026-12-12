package com.tajerplus.admin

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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AdminApp() } }
    }
}

private object Api {
    suspend fun login(email: String, password: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("email", email).put("password", password).toString().toRequestBody(JSON)
        val req = Request.Builder().url("${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=password")
            .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY).post(body).build()
        val response = http.newCall(req).execute()
        val text = response.body?.string().orEmpty()
        if (!response.isSuccessful) throw Exception(errorText(text, "تعذر تسجيل الدخول"))
        val obj = JSONObject(text)
        obj.optString("access_token").takeIf { it.isNotBlank() } ?: throw Exception("لم يصل رمز الدخول")
    }

    suspend fun action(token: String, data: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("${BuildConfig.SUPABASE_URL}/functions/v1/admin-subscriptions")
            .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .addHeader("Authorization", "Bearer $token")
            .post(data.toString().toRequestBody(JSON)).build()
        val response = http.newCall(req).execute()
        val text = response.body?.string().orEmpty()
        if (!response.isSuccessful) throw Exception(errorText(text, "فشل تنفيذ العملية"))
        JSONObject(text)
    }

    private fun errorText(raw: String, fallback: String): String = try {
        JSONObject(raw).optString("error_description").ifBlank { JSONObject(raw).optString("msg").ifBlank { JSONObject(raw).optString("error").ifBlank { fallback } } }
    } catch (_: Exception) { fallback }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminApp() {
    var token by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("لوحة الإدارة مخصصة لحساب super_admin فقط") }
    var tab by remember { mutableStateOf("users") }
    var users by remember { mutableStateOf(listOf<JSONObject>()) }
    var plans by remember { mutableStateOf(listOf<JSONObject>()) }
    var selectedUser by remember { mutableStateOf("") }
    var selectedPlan by remember { mutableStateOf("monthly") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var versionCode by remember { mutableStateOf("1") }
    var versionName by remember { mutableStateOf("1.0.0") }
    var apkUrl by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun runTask(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            try { block(); message = "تمت العملية بنجاح" }
            catch (e: Exception) { message = e.message ?: "حدث خطأ" }
            finally { busy = false }
        }
    }
    fun refreshUsers() = runTask {
        val result = Api.action(token, JSONObject().put("action", "list_users"))
        val arr = result.optJSONArray("users") ?: JSONArray()
        users = (0 until arr.length()).map { arr.getJSONObject(it) }
        if (selectedUser.isBlank() && users.isNotEmpty()) selectedUser = users.first().optString("id")
    }
    fun refreshPlans() = runTask {
        val result = Api.action(token, JSONObject().put("action", "list_plans"))
        val arr = result.optJSONArray("plans") ?: JSONArray()
        plans = (0 until arr.length()).map { arr.getJSONObject(it) }
        if (plans.isNotEmpty() && plans.none { it.optString("code") == selectedPlan }) selectedPlan = plans.first().optString("code")
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("تاجر بلس إدارة", style = MaterialTheme.typography.headlineMedium)
            Text("إدارة المستخدمين والاشتراكات والرسائل والتحديثات", style = MaterialTheme.typography.bodyMedium)
            if (token.isBlank()) {
                OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("البريد الإلكتروني") }, singleLine = true)
                OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("كلمة المرور") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                Button(onClick = { runTask { token = Api.login(email.trim(), password); Api.action(token, JSONObject().put("action", "list_users")); val p = Api.action(token, JSONObject().put("action", "list_plans")); val a = p.optJSONArray("plans") ?: JSONArray(); plans = (0 until a.length()).map { a.getJSONObject(it) }; val u = Api.action(token, JSONObject().put("action", "list_users")).optJSONArray("users") ?: JSONArray(); users = (0 until u.length()).map { u.getJSONObject(it) }; if (users.isNotEmpty()) selectedUser = users.first().optString("id") } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "جارٍ التحقق..." else "تسجيل الدخول") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("users" to "المستخدمون", "plans" to "الباقات", "messages" to "الرسائل", "releases" to "التحديثات").forEach { (key, label) ->
                        FilterChip(selected = tab == key, onClick = { tab = key }, label = { Text(label) })
                    }
                }
                when (tab) {
                    "users" -> {
                        Button(onClick = { refreshUsers() }, enabled = !busy) { Text("تحديث المستخدمين") }
                        Text("عدد المستخدمين المعروضين: ${users.size}")
                        LazyColumn(Modifier.weight(1f)) {
                            items(users) { u ->
                                val id = u.optString("id")
                                Card(onClick = { selectedUser = id }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                    Column(Modifier.padding(10.dp)) { Text(u.optString("email", "بدون بريد")); Text(if (selectedUser == id) "محدد" else "اضغط للاختيار", style = MaterialTheme.typography.bodySmall) }
                                }
                            }
                        }
                        Text("تفعيل اشتراك للمستخدم المحدد")
                        if (plans.isNotEmpty()) {
                            var expanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                                OutlinedTextField(selectedPlan, {}, Modifier.menuAnchor().fillMaxWidth(), readOnly = true, label = { Text("الباقة") })
                                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    plans.forEach { p -> DropdownMenuItem(text = { Text("${p.optString("name_ar")} (${p.optString("code")})") }, onClick = { selectedPlan = p.optString("code"); expanded = false }) }
                                }
                            }
                        }
                        Button(onClick = { runTask { if (selectedUser.isBlank()) throw Exception("اختر مستخدمًا"); Api.action(token, JSONObject().put("action", "activate").put("user_id", selectedUser).put("plan_code", selectedPlan).put("note", "من تطبيق الإدارة")) } }, enabled = !busy && selectedUser.isNotBlank()) { Text("تفعيل الاشتراك") }
                    }
                    "plans" -> {
                        Text("الباقات الحالية")
                        LazyColumn(Modifier.weight(1f)) { items(plans) { p -> Text("${p.optString("name_ar")} • ${p.optString("duration_days")} يوم • ${p.optString("price")} جنيه") } }
                        Button(onClick = { refreshPlans() }, enabled = !busy) { Text("تحديث الباقات") }
                        Text("إضافة/تعديل باقة من لوحة الإدارة تتطلب بيانات الاسم والكود والسعر والمدة؛ هذه النسخة تعرض الباقات وتتيح التفعيل بها.", style = MaterialTheme.typography.bodySmall)
                    }
                    "messages" -> {
                        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("عنوان الرسالة") })
                        OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth().heightIn(min = 110.dp), label = { Text("نص الرسالة") })
                        Button(onClick = { runTask { Api.action(token, JSONObject().put("action", "send_message").put("title", title).put("body", body)); title = ""; body = "" } }, enabled = !busy && title.isNotBlank() && body.isNotBlank()) { Text("إرسال رسالة عامة") }
                    }
                    "releases" -> {
                        OutlinedTextField(versionCode, { versionCode = it }, Modifier.fillMaxWidth(), label = { Text("رقم الإصدار") })
                        OutlinedTextField(versionName, { versionName = it }, Modifier.fillMaxWidth(), label = { Text("اسم الإصدار") })
                        OutlinedTextField(apkUrl, { apkUrl = it }, Modifier.fillMaxWidth(), label = { Text("رابط APK مباشر يبدأ بـ https://") })
                        Button(onClick = { runTask { Api.action(token, JSONObject().put("action", "publish_release").put("version_code", versionCode.toInt()).put("version_name", versionName).put("apk_url", apkUrl).put("release_notes", "تم النشر من تطبيق الإدارة").put("active", true)) } }, enabled = !busy && apkUrl.startsWith("https://")) { Text("نشر إصدار") }
                        Text("ارفع APK إلى مكان موثوق أولًا، ثم ضع رابط التنزيل المباشر هنا.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedButton(onClick = { token = ""; password = ""; users = emptyList(); plans = emptyList() }, modifier = Modifier.fillMaxWidth()) { Text("تسجيل الخروج") }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(message, color = MaterialTheme.colorScheme.primary)
        }
    }
}
