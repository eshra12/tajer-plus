package com.tajerplus.app

import android.os.Bundle
import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Navy = Color(0xFF17324D)
private val Teal = Color(0xFF087E8B)
private val Bg = Color(0xFFF3F7FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TajerPlusApp() }
    }
}

private data class Product(val name: String, val barcode: String, val buy: Double, val sell: Double, val qty: Int)
private data class Expense(val title: String, val amount: Double, val date: String)
private data class Customer(val name: String, val phone: String, val balance: Double)
private data class Employee(val name: String, val role: String)
private data class Page(val key: String, val title: String, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TajerPlusApp() {
    val context = LocalContext.current
    val pages = listOf(
        Page("home", "الرئيسية", Icons.Default.Home),
        Page("sales", "المبيعات", Icons.Default.PointOfSale),
        Page("products", "المنتجات والمخزون", Icons.Default.Inventory2),
        Page("expenses", "المصروفات", Icons.Default.ReceiptLong),
        Page("customers", "العملاء والديون", Icons.Default.People),
        Page("suppliers", "الموردون", Icons.Default.LocalShipping),
        Page("employees", "الموظفون والصلاحيات", Icons.Default.Badge),
        Page("reports", "التقارير والأرباح", Icons.Default.BarChart),
        Page("settings", "إعدادات المحل", Icons.Default.Settings)
    )
    var current by remember { mutableStateOf("home") }
    val history = remember { mutableStateListOf<String>() }
    var showExit by remember { mutableStateOf(false) }
    var shopName by remember { mutableStateOf("محلي التجاري") }
    var products by remember { mutableStateOf(listOf(
        Product("منتج تجريبي", "10001", 10.0, 15.0, 20)
    )) }
    var expenses by remember { mutableStateOf(listOf<Expense>()) }
    var customers by remember { mutableStateOf(listOf<Customer>()) }
    var employees by remember { mutableStateOf(listOf(Employee("صاحب المحل", "مالك"))) }
    var salesTotal by remember { mutableDoubleStateOf(0.0) }
    var expenseTotal = expenses.sumOf { it.amount }

    fun navigate(key: String) {
        if (key != current) {
            history.add(current)
            current = key
        }
    }
    fun goBack() {
        if (history.isNotEmpty()) current = history.removeAt(history.lastIndex)
        else showExit = true
    }

    // Back gesture / system back returns to the previous in-app screen.
    BackHandler(enabled = true) { goBack() }

    MaterialTheme(colorScheme = lightColorScheme(
        primary = Navy, secondary = Teal, background = Bg, surface = Color.White
    )) {
        Scaffold(
            containerColor = Bg,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("تاجر بلس", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text(shopName, fontSize = 11.sp, color = Color.White.copy(alpha = .8f))
                        }
                    },
                    navigationIcon = {
                        if (current != "home") {
                            IconButton(onClick = { goBack() }) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { navigate("settings") }) {
                            Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Navy, titleContentColor = Color.White
                    )
                )
            }
        ) { padding ->
            when (current) {
                "home" -> HomeScreen(
                    Modifier.padding(padding), shopName, salesTotal, expenseTotal, products.size,
                    pages.filter { it.key != "home" }, ::navigate
                )
                "sales" -> SalesScreen(Modifier.padding(padding), products, onSale = { amount -> salesTotal += amount })
                "products" -> ProductsScreen(Modifier.padding(padding), products) { products = it }
                "expenses" -> ExpensesScreen(Modifier.padding(padding), expenses) { expenses = it }
                "customers" -> CustomersScreen(Modifier.padding(padding), customers) { customers = it }
                "suppliers" -> SimpleInfoScreen(Modifier.padding(padding), "الموردون", "إدارة بيانات الموردين وكشوف الحساب ستُربط في مرحلة الحسابات.")
                "employees" -> EmployeesScreen(Modifier.padding(padding), employees) { employees = it }
                "reports" -> ReportsScreen(Modifier.padding(padding), salesTotal, expenseTotal, salesTotal - expenseTotal)
                "settings" -> SettingsScreen(Modifier.padding(padding), shopName) { shopName = it }
                else -> HomeScreen(Modifier.padding(padding), shopName, salesTotal, expenseTotal, products.size,
                    pages.filter { it.key != "home" }, ::navigate)
            }
        }
        if (showExit) {
            AlertDialog(
                onDismissRequest = { showExit = false },
                title = { Text("الخروج من تاجر بلس") },
                text = { Text("هل تريد إغلاق التطبيق؟") },
                confirmButton = { TextButton(onClick = { showExit = false; (context as? Activity)?.finish() }) { Text("إغلاق") } },
                dismissButton = { TextButton(onClick = { showExit = false }) { Text("إلغاء") } }
            )
        }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier, shop: String, sales: Double, expenses: Double, productCount: Int,
    pages: List<Page>, navigate: (String) -> Unit
) {
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("أهلاً بك 👋", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
            Text("ملخص سريع لنشاط $shop", color = Color.Gray)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("مبيعات مسجلة", money(sales), Modifier.weight(1f), Icons.Default.TrendingUp)
                StatCard("المصروفات", money(expenses), Modifier.weight(1f), Icons.Default.Payments)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("صافي مبدئي", money(sales-expenses), Modifier.weight(1f), Icons.Default.AccountBalanceWallet)
                StatCard("عدد الأصناف", productCount.toString(), Modifier.weight(1f), Icons.Default.Inventory)
            }
        }
        item { Text("أقسام البرنامج", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Navy) }
        items(pages) { page ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { navigate(page.key) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(page.icon, null, tint = Teal, modifier = Modifier.size(27.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(page.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ChevronLeft, null, tint = Color.Gray)
                }
            }
        }
        item { Text("الإصدار 1.0.0 • نسخة تأسيسية", color = Color.Gray, fontSize = 11.sp) }
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier, icon: ImageVector) {
    ElevatedCard(modifier, shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, null, tint = Teal)
            Text(title, fontSize = 12.sp, color = Color.Gray)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Navy)
        }
    }
}

@Composable
private fun SalesScreen(modifier: Modifier, products: List<Product>, onSale: (Double) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("تسجيل عملية بيع", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
        OutlinedTextField(amount, { amount = it; done = false }, label = { Text("إجمالي الفاتورة بالجنيه") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(note, { note = it }, label = { Text("ملاحظات (اختياري)") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            val value = amount.toDoubleOrNull()
            if (value != null && value > 0) { onSale(value); amount = ""; note = ""; done = true }
        }, modifier = Modifier.fillMaxWidth()) { Text("حفظ البيع") }
        if (done) Text("تم تسجيل قيمة البيع في ملخص الجلسة.", color = Teal)
        Text("الأصناف المتاحة: ${products.size}", color = Color.Gray)
        Text("تنبيه: هذه النسخة التجريبية تسجل إجمالي البيع فقط؛ ربط الفواتير وحركة المخزون قيد استكمال قاعدة البيانات.", fontSize = 12.sp, color = Color.Gray)
    }
}

@Composable
private fun ProductsScreen(modifier: Modifier, products: List<Product>, onChange: (List<Product>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var buy by remember { mutableStateOf("") }
    var sell by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("المنتجات والمخزون", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
        OutlinedTextField(name, { name = it }, label = { Text("اسم المنتج") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(barcode, { barcode = it }, label = { Text("الباركود") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(buy, { buy = it }, label = { Text("سعر الشراء") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(sell, { sell = it }, label = { Text("سعر البيع") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        OutlinedTextField(qty, { qty = it }, label = { Text("الكمية") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Button(onClick = {
            val b = buy.toDoubleOrNull(); val s = sell.toDoubleOrNull(); val q = qty.toIntOrNull()
            if (name.isNotBlank() && b != null && s != null && q != null) {
                onChange(products + Product(name, barcode, b, s, q)); name=""; barcode=""; buy=""; sell=""; qty=""
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("إضافة المنتج") }
        HorizontalDivider(Modifier.padding(vertical = 10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(products) { p ->
                ListItem(
                    headlineContent = { Text(p.name, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("باركود: ${p.barcode.ifBlank { "—" }} • شراء ${money(p.buy)} • بيع ${money(p.sell)}") },
                    trailingContent = { Text("الكمية ${p.qty}", color = Teal) }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun ExpensesScreen(modifier: Modifier, expenses: List<Expense>, onChange: (List<Expense>) -> Unit) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("إدارة المصروفات", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
        OutlinedTextField(title, { title = it }, label = { Text("نوع المصروف (إيجار، كهرباء...)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(amount, { amount = it }, label = { Text("المبلغ بالجنيه") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        Button(onClick = {
            val v = amount.toDoubleOrNull()
            if (title.isNotBlank() && v != null && v > 0) {
                onChange(expenses + Expense(title, v, "اليوم")); title=""; amount=""
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("تسجيل المصروف") }
        Text("إجمالي المصروفات: ${money(expenses.sumOf { it.amount })}", fontWeight = FontWeight.Bold, color = Teal)
        LazyColumn {
            items(expenses.reversed()) { e ->
                ListItem(headlineContent = { Text(e.title) }, supportingContent = { Text(e.date) },
                    trailingContent = { Text(money(e.amount), color = Navy, fontWeight = FontWeight.Bold) })
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun CustomersScreen(modifier: Modifier, customers: List<Customer>, onChange: (List<Customer>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var balance by remember { mutableStateOf("0") }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("العملاء والديون", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
        OutlinedTextField(name, { name=it }, label={ Text("اسم العميل") }, modifier=Modifier.fillMaxWidth())
        OutlinedTextField(phone, { phone=it }, label={ Text("رقم الهاتف") }, modifier=Modifier.fillMaxWidth())
        OutlinedTextField(balance, { balance=it }, label={ Text("الرصيد المستحق عليه") }, modifier=Modifier.fillMaxWidth(), keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
        Button(onClick = {
            val b=balance.toDoubleOrNull()
            if(name.isNotBlank() && b!=null) { onChange(customers+Customer(name,phone,b)); name=""; phone=""; balance="0" }
        }, modifier=Modifier.fillMaxWidth()) { Text("إضافة عميل") }
        LazyColumn {
            items(customers) { c ->
                ListItem(headlineContent={ Text(c.name) }, supportingContent={ Text(c.phone) },
                    trailingContent={ Text(money(c.balance), color=Teal) })
                HorizontalDivider()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmployeesScreen(modifier: Modifier, employees: List<Employee>, onChange: (List<Employee>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("موظف") }
    val roles = listOf("مدير", "كاشير", "أمين مخزن", "محاسب", "موظف")
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("الموظفون والصلاحيات", fontSize=22.sp, fontWeight=FontWeight.Bold, color=Navy)
        Text("أضف أعضاء فريق المحل وحدد دور كل شخص.", color=Color.Gray)
        OutlinedTextField(name, { name=it }, label={ Text("اسم الموظف") }, modifier=Modifier.fillMaxWidth())
        var expanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(expanded, { expanded=it }) {
            OutlinedTextField(role, {}, readOnly=true, label={ Text("الدور") },
                trailingIcon={ ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier=Modifier.menuAnchor().fillMaxWidth())
            ExposedDropdownMenu(expanded, { expanded=false }) {
                roles.forEach { r -> DropdownMenuItem(text={ Text(r) }, onClick={ role=r; expanded=false }) }
            }
        }
        Button(onClick={ if(name.isNotBlank()) { onChange(employees+Employee(name,role)); name="" } },
            modifier=Modifier.fillMaxWidth()) { Text("إضافة موظف") }
        employees.forEach { ListItem(headlineContent={ Text(it.name) }, supportingContent={ Text(it.role) }); HorizontalDivider() }
        Text("إدارة الحسابات الفعلية وتطبيق الصلاحيات على السيرفر سيتم تفعيلهما بعد ربط تسجيل الدخول وقاعدة البيانات.", fontSize=12.sp, color=Color.Gray)
    }
}

@Composable
private fun ReportsScreen(modifier: Modifier, sales: Double, expenses: Double, net: Double) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("التقارير والأرباح", fontSize=22.sp, fontWeight=FontWeight.Bold, color=Navy)
        StatCard("المبيعات المسجلة", money(sales), Modifier.fillMaxWidth(), Icons.Default.TrendingUp)
        StatCard("المصروفات المسجلة", money(expenses), Modifier.fillMaxWidth(), Icons.Default.Payments)
        StatCard("صافي مبدئي", money(net), Modifier.fillMaxWidth(), Icons.Default.AccountBalance)
        Text("هذه أرقام الجلسة التجريبية فقط وليست تقارير محاسبية نهائية.", fontSize=12.sp, color=Color.Gray)
    }
}

@Composable
private fun SettingsScreen(modifier: Modifier, shopName: String, onSave: (String) -> Unit) {
    var name by remember(shopName) { mutableStateOf(shopName) }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("إعدادات المحل", fontSize=22.sp, fontWeight=FontWeight.Bold, color=Navy)
        OutlinedTextField(name, { name=it }, label={ Text("اسم المحل") }, modifier=Modifier.fillMaxWidth())
        Button(onClick={ onSave(name.ifBlank { "محلي التجاري" }) }, modifier=Modifier.fillMaxWidth()) { Text("حفظ الاسم") }
        ListItem(headlineContent={ Text("تاجر بلس") }, supportingContent={ Text("الإصدار 1.0.0") })
        ListItem(headlineContent={ Text("التحديثات") }, supportingContent={ Text("سيتم ربط التحديث الإجباري بخادم الإصدارات في مرحلة النشر.") })
    }
}

@Composable
private fun SimpleInfoScreen(modifier: Modifier, title: String, description: String) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(title, fontSize=22.sp, fontWeight=FontWeight.Bold, color=Navy)
        Text(description, color=Color.Gray)
    }
}

private fun money(value: Double): String = String.format("%.2f ج.م", value)
