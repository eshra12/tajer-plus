package com.tajerplus.app

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF142B4A)
private val Teal = Color(0xFF0AA694)
private val Bg = Color(0xFFF3F6FA)
private val Muted = Color(0xFF778397)
private val White = Color.White

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { TajerApp() } }
}

private enum class AuthMode { LOGIN, SIGNUP, FORGOT }

private object SupabaseAuth {
    private fun request(path: String, body: JSONObject, bearer: String? = null): JSONObject {
        val url = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + "/auth/v1/" + path)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
            if (bearer != null) setRequestProperty("Authorization", "Bearer $bearer")
        }
        OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
        val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (connection.responseCode !in 200..299) {
            val message = try { JSONObject(text).optString("msg").ifBlank { JSONObject(text).optString("message") }.ifBlank { JSONObject(text).optString("error_description") } } catch (_: Exception) { "تعذر تنفيذ الطلب (${connection.responseCode})" }
            throw IllegalStateException(message.ifBlank { "تعذر تنفيذ الطلب (${connection.responseCode})" })
        }
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    fun login(email: String, password: String): JSONObject = request("token?grant_type=password", JSONObject().put("email", email).put("password", password))
    fun signup(email: String, password: String): JSONObject = request("signup", JSONObject().put("email", email).put("password", password))
    fun recover(email: String) { request("recover?redirect_to=" + java.net.URLEncoder.encode(BuildConfig.RECOVERY_URL, "UTF-8"), JSONObject().put("email", email)) }
}

@Composable private fun AuthScreen(onSignedIn: () -> Unit) {
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Teal, background = Bg, surface = White)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy, Color(0xFF176B78), Bg))), contentAlignment = Alignment.Center) {
            Surface(Modifier.fillMaxWidth().padding(22.dp), shape = RoundedCornerShape(28.dp), color = White, shadowElevation = 12.dp) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(66.dp).clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Navy, Teal))), contentAlignment = Alignment.Center) { Icon(Icons.Default.Storefront, null, tint = White, modifier = Modifier.size(36.dp)) }
                    Text("تاجر بلس", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = Navy)
                    Text(when(mode) { AuthMode.LOGIN -> "سجّل دخولك لإدارة نشاطك"; AuthMode.SIGNUP -> "أنشئ حسابك وابدأ تجارتك"; AuthMode.FORGOT -> "استعادة كلمة المرور بالبريد" }, color = Muted)
                    OutlinedTextField(email, { email = it }, label = { Text("البريد الإلكتروني") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    if (mode != AuthMode.FORGOT) OutlinedTextField(password, { password = it }, label = { Text("كلمة المرور") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                    if (message.isNotBlank()) Text(message, color = if (message.startsWith("تم") || message.contains("افحص")) Teal else Color(0xFFB04444), fontSize = 13.sp)
                    Button(onClick = {
                        val e = email.trim()
                        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()) { message = "اكتب بريدًا إلكترونيًا صحيحًا"; return@Button }
                        if (mode != AuthMode.FORGOT && password.length < 6) { message = "كلمة المرور يجب ألا تقل عن 6 أحرف"; return@Button }
                        busy = true; message = ""
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    when(mode) {
                                        AuthMode.LOGIN -> SupabaseAuth.login(e, password)
                                        AuthMode.SIGNUP -> SupabaseAuth.signup(e, password)
                                        AuthMode.FORGOT -> { SupabaseAuth.recover(e); JSONObject().put("recovered", true) }
                                    }
                                }
                                when(mode) {
                                    AuthMode.LOGIN -> {
                                        val token = result.optString("access_token")
                                        if (token.isBlank()) message = "لم يتم تسجيل الدخول. افحص تأكيد البريد الإلكتروني." else {
                                            context.getSharedPreferences("tajer_auth", Context.MODE_PRIVATE).edit().putString("access_token", token).putString("refresh_token", result.optString("refresh_token")).putString("email", e).apply()
                                            onSignedIn()
                                        }
                                    }
                                    AuthMode.SIGNUP -> message = if (result.optString("access_token").isBlank()) "تم إنشاء الحساب. افحص بريدك لتأكيده ثم سجّل الدخول." else "تم إنشاء الحساب؛ يمكنك تسجيل الدخول الآن."
                                    AuthMode.FORGOT -> message = "تم إرسال رسالة الاستعادة إذا كان البريد مسجلًا. افتح الرسالة واتبع الرابط لإعادة تعيين كلمة المرور."
                                }
                            } catch (ex: Exception) { message = ex.message ?: "حدث خطأ في الاتصال" }
                            finally { busy = false }
                        }
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Teal)) {
                        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = White, strokeWidth = 2.dp) else Text(when(mode) { AuthMode.LOGIN -> "تسجيل الدخول"; AuthMode.SIGNUP -> "إنشاء حساب"; AuthMode.FORGOT -> "إرسال رابط الاستعادة" })
                    }
                    when(mode) {
                        AuthMode.LOGIN -> { TextButton(onClick = { mode = AuthMode.FORGOT; message = "" }) { Text("نسيت كلمة المرور؟") }; TextButton(onClick = { mode = AuthMode.SIGNUP; message = "" }) { Text("ليس لديك حساب؟ إنشاء حساب") } }
                        AuthMode.SIGNUP -> TextButton(onClick = { mode = AuthMode.LOGIN; message = "" }) { Text("لديك حساب بالفعل؟ تسجيل الدخول") }
                        AuthMode.FORGOT -> TextButton(onClick = { mode = AuthMode.LOGIN; message = "" }) { Text("العودة لتسجيل الدخول") }
                    }
                }
            }
        }
    }
}

private data class Section(val title:String,val icon:ImageVector,val fields:List<String>)
private val sections = listOf(
    Section("المنتجات",Icons.Default.Inventory2,listOf("اسم المنتج","الباركود","سعر البيع","سعر الشراء","الكمية","حد التنبيه")),
    Section("المبيعات",Icons.Default.PointOfSale,listOf("اسم المنتج","اسم العميل","الكمية","الإجمالي","المدفوع","طريقة الدفع")),
    Section("المصروفات",Icons.Default.ReceiptLong,listOf("بيان المصروف","التصنيف","المبلغ","ملاحظات")),
    Section("العملاء والديون",Icons.Default.People,listOf("اسم العميل","رقم الهاتف","الرصيد المستحق","ملاحظات")),
    Section("الموردون",Icons.Default.LocalShipping,listOf("اسم المورد","رقم الهاتف","الرصيد المستحق","العنوان")),
    Section("الموظفون",Icons.Default.Badge,listOf("اسم الموظف","رقم الهاتف","الوظيفة","الصلاحية")),
    Section("الفروع",Icons.Default.Store,listOf("اسم الفرع","العنوان","رقم الهاتف"))
)
private class LocalStore(context:Context) {
    private val prefs=context.getSharedPreferences("tajer_plus_data",Context.MODE_PRIVATE)
    fun get(section:String):MutableList<JSONObject>{ val a=JSONArray(prefs.getString(section,"[]")); return MutableList(a.length()){a.getJSONObject(it)} }
    fun save(section:String, rows:List<JSONObject>){ val a=JSONArray(); rows.forEach{a.put(it)}; prefs.edit().putString(section,a.toString()).apply() }
    fun all(section:String)=get(section)
    fun add(section:String,obj:JSONObject){ val rows=get(section); rows.add(0,obj); save(section,rows) }
    fun replace(section:String,index:Int,obj:JSONObject){val rows=get(section); if(index in rows.indices){rows[index]=obj;save(section,rows)}}
    fun delete(section:String,index:Int){val rows=get(section);if(index in rows.indices){rows.removeAt(index);save(section,rows)}}
}

@Composable fun TajerApp(){
    val context = LocalContext.current
    var signedIn by remember { mutableStateOf(context.getSharedPreferences("tajer_auth", Context.MODE_PRIVATE).getString("access_token", null) != null) }
    if (!signedIn) {
        AuthScreen(onSignedIn = { signedIn = true })
    } else {
        BusinessApp(onSignOut = {
            context.getSharedPreferences("tajer_auth", Context.MODE_PRIVATE).edit().clear().apply()
            signedIn = false
        })
    }
}

@Composable private fun BusinessApp(onSignOut: () -> Unit){
    val context= LocalContext.current
    val store= remember { LocalStore(context) }
    var page by remember { mutableStateOf("الرئيسية") }
    var showExit by remember { mutableStateOf(false) }
    val history= remember { mutableStateListOf<String>() }
    var refresh by remember { mutableIntStateOf(0) }
    fun open(p:String){if(page!=p){history.add(page);page=p}}
    BackHandler { if(history.isNotEmpty()) page=history.removeAt(history.lastIndex) else showExit=true }
    MaterialTheme(colorScheme=lightColorScheme(primary=Navy,secondary=Teal,background=Bg,surface=White)) {
        Scaffold(containerColor=Bg,bottomBar={ NavigationBar(containerColor=White) {
            listOf("الرئيسية" to Icons.Default.Home,"المبيعات" to Icons.Default.PointOfSale,"المنتجات" to Icons.Default.Inventory2,"المزيد" to Icons.Default.Menu).forEach{(label,icon)->
                NavigationBarItem(selected=page==label,onClick={open(label)},icon={Icon(icon,null)},label={Text(label,fontSize=10.sp)})
            }
        }}){ padding ->
            AnimatedContent(page,Modifier.padding(padding),transitionSpec={ (fadeIn()+slideInHorizontally{it/10}) togetherWith (fadeOut()+slideOutHorizontally{-it/10}) },label="pages"){ target ->
                when(target){
                    "الرئيسية"->Dashboard(store,refresh){open(it)}
                    "المزيد"->MoreScreen{open(it)}
                    "التقارير"->Reports(store,refresh)
                    "الإعدادات"->SettingsScreen(onSignOut)
                    else->{ val section=sections.firstOrNull{it.title==target} ?: sections.first(); RecordsScreen(section,store,refresh,{refresh++}) }
                }
            }
        }
        if(showExit) AlertDialog(onDismissRequest={showExit=false},title={Text("الخروج من تاجر بلس")},text={Text("هل تريد إغلاق التطبيق؟")},confirmButton={TextButton(onClick={(context as? Activity)?.finish()}){Text("خروج")}},dismissButton={TextButton(onClick={showExit=false}){Text("إلغاء")}})
    }
}

@Composable private fun Dashboard(store:LocalStore,refresh:Int,onOpen:(String)->Unit){
    val sales=store.all("المبيعات"); val expenses=store.all("المصروفات"); val products=store.all("المنتجات"); val customers=store.all("العملاء والديون")
    val today=SimpleDateFormat("yyyyMMdd",Locale.US).format(Date())
    val todaySales=sales.filter{it.optString("dateKey")==today}.sumOf{it.optString("الإجمالي").toDoubleOrNull()?:0.0}
    val todayExpenses=expenses.filter{it.optString("dateKey")==today}.sumOf{it.optString("المبلغ").toDoubleOrNull()?:0.0}
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        item { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("أهلاً بيك 👋",color=Muted);Text("تاجر بلس",fontSize=27.sp,fontWeight=FontWeight.ExtraBold,color=Navy)};Box(Modifier.size(48.dp).clip(CircleShape).background(White),contentAlignment=Alignment.Center){Icon(Icons.Default.Storefront,null,tint=Teal,modifier=Modifier.size(28.dp))}} }
        item { Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Navy,Color(0xFF176B78),Teal))).padding(20.dp)){Column(verticalArrangement=Arrangement.spacedBy(10.dp)){Text("ملخص نشاطك اليوم",color=White.copy(.8f));Text("${money(todaySales)} ج.م",fontSize=29.sp,fontWeight=FontWeight.ExtraBold,color=White);Text("إجمالي المبيعات المسجلة اليوم",color=White.copy(.8f));Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Pill("${sales.size} فاتورة");Pill("${products.size} منتج")}}} }
        item { Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("المصروفات",money(todayExpenses),Icons.Default.ReceiptLong,Color(0xFFE99A48),Modifier.weight(1f));Metric("المنتجات",products.size.toString(),Icons.Default.Inventory2,Teal,Modifier.weight(1f))} }
        item { Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("العملاء",customers.size.toString(),Icons.Default.People,Color(0xFF8069D8),Modifier.weight(1f));Metric("صافي اليوم",money(todaySales-todayExpenses),Icons.Default.TrendingUp,Color(0xFF299B70),Modifier.weight(1f))} }
        item { Text("اختصارات سريعة",fontSize=18.sp,fontWeight=FontWeight.Bold,color=Navy) }
        item { listOf("المبيعات","المنتجات","المصروفات","العملاء والديون").chunked(2).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){row.forEach{label->Surface(onClick={onOpen(label)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(18.dp),color=White){Column(Modifier.padding(15.dp)){Icon(sections.first{it.title==label}.icon,null,tint=Teal);Spacer(Modifier.height(8.dp));Text(label,fontWeight=FontWeight.SemiBold,color=Navy)}}}};Spacer(Modifier.height(8.dp))} }
        item { Surface(onClick={onOpen("التقارير")},shape=RoundedCornerShape(18.dp),color=White){Row(Modifier.fillMaxWidth().padding(17.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.QueryStats,null,tint=Teal);Spacer(Modifier.width(12.dp));Text("عرض التقارير",fontWeight=FontWeight.Bold,color=Navy);Spacer(Modifier.weight(1f));Icon(Icons.Default.ChevronLeft,null,tint=Muted)}} }
    }
}
@Composable private fun Pill(text:String){Surface(color=White.copy(.16f),shape=CircleShape){Text(text,color=White,modifier=Modifier.padding(horizontal=12.dp,vertical=7.dp),fontSize=12.sp)}}
@Composable private fun Metric(title:String,value:String,icon:ImageVector,color:Color,modifier:Modifier){Surface(modifier,color=White,shape=RoundedCornerShape(20.dp),shadowElevation=1.dp){Column(Modifier.padding(15.dp)){Icon(icon,null,tint=color);Spacer(Modifier.height(10.dp));Text(title,color=Muted,fontSize=12.sp);Text(value,color=Navy,fontSize=19.sp,fontWeight=FontWeight.Bold)}}}

@Composable private fun MoreScreen(onOpen:(String)->Unit){LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){item{Text("إدارة النشاط",fontSize=26.sp,fontWeight=FontWeight.ExtraBold,color=Navy);Text("كل أدوات محلك في مكان واحد",color=Muted)};items(sections.filter{it.title!="المبيعات"&&it.title!="المنتجات"}){s->MenuRow(s.title,s.icon){onOpen(s.title)}};item{MenuRow("التقارير",Icons.Default.QueryStats){onOpen("التقارير")}};item{MenuRow("الإعدادات",Icons.Default.Settings){onOpen("الإعدادات")}}}}
@Composable private fun MenuRow(title:String,icon:ImageVector,onClick:()->Unit){Surface(onClick=onClick,color=White,shape=RoundedCornerShape(17.dp)){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Teal.copy(.12f)),contentAlignment=Alignment.Center){Icon(icon,null,tint=Teal)};Spacer(Modifier.width(13.dp));Text(title,Modifier.weight(1f),fontWeight=FontWeight.SemiBold,color=Navy);Icon(Icons.Default.ChevronLeft,null,tint=Muted)}}}

@Composable private fun RecordsScreen(section:Section,store:LocalStore,refresh:Int,onChanged:()->Unit){
    val context = LocalContext.current
    val rows=remember(section.title,refresh){store.all(section.title)}
    var showForm by remember{mutableStateOf(false)}; var editing by remember{mutableIntStateOf(-1)}
    Column(Modifier.fillMaxSize()){
        Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(section.title,fontSize=25.sp,fontWeight=FontWeight.ExtraBold,color=Navy);Text("${rows.size} سجل",color=Muted,fontSize=12.sp)};Button(onClick={editing=-1;showForm=true},colors=ButtonDefaults.buttonColors(containerColor=Teal),shape=RoundedCornerShape(14.dp)){Icon(Icons.Default.Add,null);Spacer(Modifier.width(5.dp));Text("إضافة")}}
        if(rows.isEmpty()) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(section.icon,null,tint=Teal,modifier=Modifier.size(54.dp));Spacer(Modifier.height(10.dp));Text("لا توجد بيانات حتى الآن",color=Navy,fontWeight=FontWeight.Bold);Text("اضغط إضافة لتسجيل أول ${section.title}",color=Muted,fontSize=12.sp)}}
        else LazyColumn(contentPadding=PaddingValues(start=16.dp,end=16.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){items(rows.size){i->val row=rows[i];Surface(color=White,shape=RoundedCornerShape(17.dp)){Row(Modifier.fillMaxWidth().clickable{editing=i;showForm=true}.padding(15.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Teal.copy(.12f)),contentAlignment=Alignment.Center){Icon(section.icon,null,tint=Teal)};Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(row.optString(section.fields.firstOrNull().orEmpty(),section.title),fontWeight=FontWeight.Bold,color=Navy,maxLines=1,overflow=TextOverflow.Ellipsis);val detail=section.fields.drop(1).mapNotNull{f->row.optString(f).takeIf{it.isNotBlank()}?.let{"$f: $it"}}.take(2).joinToString(" • ");Text(detail.ifBlank{"اضغط للتعديل"},fontSize=11.sp,color=Muted,maxLines=1,overflow=TextOverflow.Ellipsis)};TextButton(onClick={if(section.title=="المبيعات") adjustStock(store,row,+1);store.delete(section.title,i);onChanged()}){Icon(Icons.Default.DeleteOutline,null,tint=Color(0xFFD65B62))}}}}}
    }
    if(showForm){val initial=if(editing>=0) rows[editing] else null;RecordDialog(section,initial,{data->
        var accepted=true
        if(section.title=="المبيعات"){
            if(editing>=0){ val old=rows[editing]; adjustStock(store,old,+1); accepted=adjustStock(store,data,-1); if(!accepted) adjustStock(store,old,-1) }
            else accepted=adjustStock(store,data,-1)
        }
        if(accepted){
            if(editing>=0) store.replace(section.title,editing,data)
            else {data.put("dateKey",SimpleDateFormat("yyyyMMdd",Locale.US).format(Date()));data.put("createdAt",System.currentTimeMillis());store.add(section.title,data)}
            onChanged();showForm=false
        } else Toast.makeText(context,"تعذر تسجيل البيع: تأكد من وجود المنتج وتوفر الكمية في المخزون",Toast.LENGTH_LONG).show()
    },{showForm=false})}
}
private fun adjustStock(store:LocalStore,sale:JSONObject,direction:Int):Boolean{
    val product=sale.optString("اسم المنتج").trim()
    val qty=sale.optString("الكمية").toDoubleOrNull() ?: return false
    if(product.isBlank() || qty<=0.0) return false
    val rows=store.all("المنتجات")
    val i=rows.indexOfFirst{it.optString("اسم المنتج").trim().equals(product,true)}
    if(i<0) return false
    val p=rows[i]
    val stock=p.optString("الكمية").toDoubleOrNull() ?: return false
    val updated=stock+(direction*qty)
    if(updated < -0.000001) return false
    p.put("الكمية",updated.coerceAtLeast(0.0).toString())
    store.replace("المنتجات",i,p)
    return true
}

@Composable private fun RecordDialog(section:Section,initial:JSONObject?,onSave:(JSONObject)->Unit,onDismiss:()->Unit){
    val values= remember { mutableStateMapOf<String,String>().apply { section.fields.forEach { put(it, initial?.optString(it).orEmpty()) } } }
    val context = LocalContext.current
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        if (result.contents != null) values["الباركود"] = result.contents
    }
    AlertDialog(
        onDismissRequest=onDismiss,
        title={Text(if(initial==null)"إضافة ${section.title}" else "تعديل ${section.title}",color=Navy,fontWeight=FontWeight.Bold)},
        text={Column(Modifier.heightIn(max=430.dp).widthIn(min=270.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            section.fields.forEach { field ->
                if (field == "الباركود" && section.title == "المنتجات") {
                    OutlinedTextField(value=values[field].orEmpty(),onValueChange={values[field]=it},label={Text(field)},singleLine=true,modifier=Modifier.fillMaxWidth(),trailingIcon={
                        IconButton(onClick={ scanner.launch(ScanOptions().setPrompt("وجّه الكاميرا نحو باركود المنتج").setBeepEnabled(false).setOrientationLocked(false)) }) { Icon(Icons.Default.QrCodeScanner,"مسح الباركود",tint=Teal) }
                    })
                    TextButton(onClick={scanner.launch(ScanOptions().setPrompt("امسح باركود المنتج").setBeepEnabled(false).setOrientationLocked(false))}) { Icon(Icons.Default.PhotoCamera,null); Spacer(Modifier.width(6.dp)); Text("تصوير الباركود بالكاميرا") }
                } else {
                    OutlinedTextField(value=values[field].orEmpty(),onValueChange={values[field]=it},label={Text(field)},singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=if(field.contains("سعر")||field.contains("مبلغ")||field.contains("كمية")||field.contains("الإجمالي")||field.contains("المدفوع")||field.contains("الرصيد"))KeyboardType.Decimal else KeyboardType.Text))
                }
            }
        }},
        confirmButton={Button(onClick={val obj=JSONObject();values.forEach{(k,v)->obj.put(k,v.trim())};onSave(obj)},enabled=values.values.any{it.isNotBlank()},colors=ButtonDefaults.buttonColors(containerColor=Teal)){Text("حفظ")}},
        dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}}
    )
}

@Composable private fun Reports(store:LocalStore,refresh:Int){val sales=store.all("المبيعات");val expenses=store.all("المصروفات");val revenue=sales.sumOf{it.optString("الإجمالي").toDoubleOrNull()?:0.0};val paid=sales.sumOf{it.optString("المدفوع").toDoubleOrNull()?:0.0};val cost=expenses.sumOf{it.optString("المبلغ").toDoubleOrNull()?:0.0};val debts=sales.sumOf{((it.optString("الإجمالي").toDoubleOrNull()?:0.0)-(it.optString("المدفوع").toDoubleOrNull()?:0.0)).coerceAtLeast(0.0)};LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){item{Text("التقارير",fontSize=26.sp,fontWeight=FontWeight.ExtraBold,color=Navy);Text("ملخص الأرقام المسجلة على هذا الجهاز",color=Muted)};item{ReportCard("إجمالي المبيعات",revenue);ReportCard("المبالغ المحصلة",paid);ReportCard("المبالغ المتبقية من الفواتير",debts);ReportCard("إجمالي المصروفات",cost);ReportCard("صافي نقدي تقريبي",paid-cost)};item{Text("تنبيه: صافي النقدي هنا = المحصل ناقص المصروفات، ولا يمثل صافي الربح المحاسبي دون احتساب تكلفة البضاعة.",fontSize=12.sp,color=Muted)}}}
@Composable private fun ReportCard(label:String,value:Double){Surface(color=White,shape=RoundedCornerShape(16.dp)){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f),color=Muted);Text("${money(value)} ج.م",color=Navy,fontWeight=FontWeight.Bold)}}}
@Composable private fun SettingsScreen(onSignOut: () -> Unit){Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("الإعدادات",fontSize=26.sp,fontWeight=FontWeight.ExtraBold,color=Navy);Surface(color=White,shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("تاجر بلس",fontWeight=FontWeight.Bold,color=Navy);Text("الإصدار 1.5.0",color=Muted);Text("تم ربط تسجيل الدخول بخدمة Supabase. بيانات التشغيل المحلية لم تتم مزامنتها سحابيًا بعد.",color=Muted,fontSize=13.sp); Button(onClick=onSignOut, colors=ButtonDefaults.buttonColors(containerColor=Teal)){Text("تسجيل الخروج")}}}}}
private fun money(v:Double)=String.format(Locale.US,"%,.2f",v)
