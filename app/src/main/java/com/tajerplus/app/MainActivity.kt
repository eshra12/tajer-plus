package com.tajerplus.app

import android.app.Activity
import android.content.Context
import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
                    "الإعدادات"->SettingsScreen()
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
    val rows=remember(section.title,refresh){store.all(section.title)}
    var showForm by remember{mutableStateOf(false)}; var editing by remember{mutableIntStateOf(-1)}
    Column(Modifier.fillMaxSize()){
        Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(section.title,fontSize=25.sp,fontWeight=FontWeight.ExtraBold,color=Navy);Text("${rows.size} سجل",color=Muted,fontSize=12.sp)};Button(onClick={editing=-1;showForm=true},colors=ButtonDefaults.buttonColors(containerColor=Teal),shape=RoundedCornerShape(14.dp)){Icon(Icons.Default.Add,null);Spacer(Modifier.width(5.dp));Text("إضافة")}}
        if(rows.isEmpty()) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(section.icon,null,tint=Teal,modifier=Modifier.size(54.dp));Spacer(Modifier.height(10.dp));Text("لا توجد بيانات حتى الآن",color=Navy,fontWeight=FontWeight.Bold);Text("اضغط إضافة لتسجيل أول ${section.title}",color=Muted,fontSize=12.sp)}}
        else LazyColumn(contentPadding=PaddingValues(start=16.dp,end=16.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){items(rows.size){i->val row=rows[i];Surface(color=White,shape=RoundedCornerShape(17.dp)){Row(Modifier.fillMaxWidth().clickable{editing=i;showForm=true}.padding(15.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Teal.copy(.12f)),contentAlignment=Alignment.Center){Icon(section.icon,null,tint=Teal)};Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(row.optString(section.fields.firstOrNull().orEmpty(),section.title),fontWeight=FontWeight.Bold,color=Navy,maxLines=1,overflow=TextOverflow.Ellipsis);val detail=section.fields.drop(1).mapNotNull{f->row.optString(f).takeIf{it.isNotBlank()}?.let{"$f: $it"}}.take(2).joinToString(" • ");Text(detail.ifBlank{"اضغط للتعديل"},fontSize=11.sp,color=Muted,maxLines=1,overflow=TextOverflow.Ellipsis)};TextButton(onClick={store.delete(section.title,i);onChanged()}){Icon(Icons.Default.DeleteOutline,null,tint=Color(0xFFD65B62))}}}}}
    }
    if(showForm){val initial=if(editing>=0) rows[editing] else null;RecordDialog(section,initial,{data-> if(editing>=0)store.replace(section.title,editing,data) else {data.put("dateKey",SimpleDateFormat("yyyyMMdd",Locale.US).format(Date()));data.put("createdAt",System.currentTimeMillis());store.add(section.title,data);if(section.title=="المبيعات")updateStock(store,data)};onChanged();showForm=false},{showForm=false})}
}
private fun updateStock(store:LocalStore,sale:JSONObject){val product=sale.optString("اسم المنتج");val qty=sale.optString("الكمية").toDoubleOrNull()?:0.0;val rows=store.all("المنتجات");val i=rows.indexOfFirst{it.optString("اسم المنتج").equals(product,true)};if(i>=0){val p=rows[i];val stock=p.optString("الكمية").toDoubleOrNull()?:0.0;p.put("الكمية",(stock-qty).coerceAtLeast(0.0).toString());store.replace("المنتجات",i,p)}}

@Composable private fun RecordDialog(section:Section,initial:JSONObject?,onSave:(JSONObject)->Unit,onDismiss:()->Unit){val values=remember{mutableStateMapOf<String,String>().apply{section.fields.forEach{put(it,initial?.optString(it).orEmpty())}}};AlertDialog(onDismissRequest=onDismiss,title={Text(if(initial==null)"إضافة ${section.title}" else "تعديل ${section.title}",color=Navy,fontWeight=FontWeight.Bold)},text={Column(Modifier.heightIn(max=430.dp).widthIn(min=270.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){section.fields.forEach{field->OutlinedTextField(value=values[field].orEmpty(),onValueChange={values[field]=it},label={Text(field)},singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=if(field.contains("سعر")||field.contains("مبلغ")||field.contains("كمية")||field.contains("الإجمالي")||field.contains("المدفوع")||field.contains("الرصيد"))KeyboardType.Decimal else KeyboardType.Text))}}},confirmButton={Button(onClick={val obj=JSONObject();values.forEach{(k,v)->obj.put(k,v.trim())};onSave(obj)},enabled=values.values.any{it.isNotBlank()},colors=ButtonDefaults.buttonColors(containerColor=Teal)){Text("حفظ")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})}

@Composable private fun Reports(store:LocalStore,refresh:Int){val sales=store.all("المبيعات");val expenses=store.all("المصروفات");val revenue=sales.sumOf{it.optString("الإجمالي").toDoubleOrNull()?:0.0};val paid=sales.sumOf{it.optString("المدفوع").toDoubleOrNull()?:0.0};val cost=expenses.sumOf{it.optString("المبلغ").toDoubleOrNull()?:0.0};val debts=sales.sumOf{((it.optString("الإجمالي").toDoubleOrNull()?:0.0)-(it.optString("المدفوع").toDoubleOrNull()?:0.0)).coerceAtLeast(0.0)};LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){item{Text("التقارير",fontSize=26.sp,fontWeight=FontWeight.ExtraBold,color=Navy);Text("ملخص الأرقام المسجلة على هذا الجهاز",color=Muted)};item{ReportCard("إجمالي المبيعات",revenue);ReportCard("المبالغ المحصلة",paid);ReportCard("المبالغ المتبقية من الفواتير",debts);ReportCard("إجمالي المصروفات",cost);ReportCard("صافي نقدي تقريبي",paid-cost)};item{Text("تنبيه: صافي النقدي هنا = المحصل ناقص المصروفات، ولا يمثل صافي الربح المحاسبي دون احتساب تكلفة البضاعة.",fontSize=12.sp,color=Muted)}}}
@Composable private fun ReportCard(label:String,value:Double){Surface(color=White,shape=RoundedCornerShape(16.dp)){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f),color=Muted);Text("${money(value)} ج.م",color=Navy,fontWeight=FontWeight.Bold)}}}
@Composable private fun SettingsScreen(){Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("الإعدادات",fontSize=26.sp,fontWeight=FontWeight.ExtraBold,color=Navy);Surface(color=White,shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("تاجر بلس",fontWeight=FontWeight.Bold,color=Navy);Text("الإصدار 1.2.0",color=Muted);Text("يتم حفظ بيانات هذا الإصدار محليًا على الجهاز. خذ نسخة احتياطية من بياناتك قبل تغيير الجهاز أو حذف التطبيق.",color=Muted,fontSize=13.sp)}}}}
private fun money(v:Double)=String.format(Locale.US,"%,.2f",v)
