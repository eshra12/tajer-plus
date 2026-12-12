package com.tajerplus.app

import android.os.Bundle
import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF172B4D)
private val Muted = Color(0xFF7B8798)
private val Teal = Color(0xFF11A99A)
private val Canvas = Color(0xFFF4F7FB)
private val Violet = Color(0xFF7567E8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TajerPlusApp() }
    }
}

@Composable
fun TajerPlusApp() {
    val activity = LocalContext.current as? Activity
    var page by remember { mutableStateOf("الرئيسية") }
    var showExit by remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<String>() }
    BackHandler {
        if (showExit) showExit = false
        else if (history.isNotEmpty()) page = history.removeAt(history.lastIndex)
        else showExit = true
    }
    MaterialTheme(colorScheme = lightColorScheme(primary = Ink, secondary = Teal, background = Canvas, surface = Color.White)) {
        Scaffold(containerColor = Canvas, bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                listOf("الرئيسية" to Icons.Default.SpaceDashboard, "المبيعات" to Icons.Default.PointOfSale,
                    "المخزون" to Icons.Default.Inventory2, "المزيد" to Icons.Default.Menu).forEach { (label, icon) ->
                    NavigationBarItem(selected = page == label, onClick = { if (page != label) { history.add(page); page = label } },
                        icon = { Icon(icon, null) }, label = { Text(label, fontSize = 10.sp) })
                }
            }
        }) { padding ->
            AnimatedContent(targetState = page, modifier = Modifier.padding(padding),
                transitionSpec = { (fadeIn(tween(220)) + slideInHorizontally { it / 12 }) togetherWith (fadeOut(tween(150)) + slideOutHorizontally { -it / 12 }) }, label = "page") { target ->
                when (target) {
                    "الرئيسية" -> Dashboard(onOpen = { history.add(page); page = it })
                    "المبيعات" -> SimplePage("المبيعات", "سجّل عمليات البيع وتابع فواتيرك", Icons.Default.PointOfSale)
                    "المخزون" -> SimplePage("المخزون", "تابع المنتجات والكميات والتنبيهات", Icons.Default.Inventory2)
                    else -> MorePage(onOpen = { history.add(page); page = it })
                }
            }
        }
        if (showExit) AlertDialog(onDismissRequest = { showExit = false }, title = { Text("الخروج من تاجر بلس") },
            text = { Text("هل تريد إغلاق التطبيق؟") }, confirmButton = { TextButton(onClick = { activity?.finish() }) { Text("خروج") } },
            dismissButton = { TextButton(onClick = { showExit = false }) { Text("إلغاء") } })
    }
}

// Dashboard is intentionally self-contained; data wiring will be added with the database layer.
@Composable
private fun Dashboard(onOpen: (String) -> Unit) {
    var greetingVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { greetingVisible = true }
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("صباح الخير 👋", color = Muted, fontSize = 13.sp)
                    Text("خلّي تجارتك أسهل", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                }
                Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.NotificationsNone, null, tint = Ink, modifier = Modifier.size(25.dp))
                    Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(7.dp).clip(CircleShape).background(Color(0xFFFF6B6B)))
                }
            }
        }
        item {
            AnimatedVisibility(greetingVisible, enter = fadeIn(tween(500)) + slideInHorizontally { it / 3 }) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF172B4D), Color(0xFF276C83), Color(0xFF11A99A)))).padding(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = Color.White.copy(alpha = .16f), shape = RoundedCornerShape(50)) { Text("نظرة عامة", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
                            Spacer(Modifier.weight(1f)); Icon(Icons.Default.AutoGraph, null, tint = Color.White.copy(alpha = .8f), modifier = Modifier.size(34.dp))
                        }
                        Text("أهلاً بيك في تاجر بلس", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("كل أرقام محلك ومتابعة شغلك في مكان واحد.", color = Color.White.copy(alpha = .82f), fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HeroMetric("مبيعات اليوم", "0.00 ج.م")
                            HeroMetric("عدد الفواتير", "0")
                        }
                    }
                    Icon(Icons.Default.Storefront, null, tint = Color.White.copy(alpha = .09f), modifier = Modifier.align(Alignment.BottomEnd).size(112.dp))
                }
            }
        }
        item { SectionTitle("ملخص اليوم", "عرض سريع لأداء المحل") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("صافي الربح", "0.00", "جنيه", Icons.Default.TrendingUp, Teal, Modifier.weight(1f))
                    StatCard("المصروفات", "0.00", "جنيه", Icons.Default.ReceiptLong, Color(0xFFFF9B54), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("المنتجات", "0", "صنف", Icons.Default.Inventory2, Violet, Modifier.weight(1f))
                    StatCard("ديون العملاء", "0.00", "جنيه", Icons.Default.AccountBalanceWallet, Color(0xFFE56C8A), Modifier.weight(1f))
                }
            }
        }
        item { SectionTitle("اختصارات سريعة", "أنجز شغلك بضغطة واحدة") }
        item {
            val actions = listOf(MenuItem("فاتورة جديدة", Icons.Default.AddShoppingCart, Teal), MenuItem("إضافة منتج", Icons.Default.AddBox, Violet), MenuItem("تسجيل مصروف", Icons.Default.Payments, Color(0xFFFF9B54)), MenuItem("إضافة عميل", Icons.Default.PersonAddAlt1, Color(0xFFE56C8A)))
            LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.height(190.dp), userScrollEnabled = false, verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(actions) { action -> ActionTile(action) { onOpen(when(action.title) { "فاتورة جديدة" -> "المبيعات"; "إضافة منتج" -> "المخزون"; "تسجيل مصروف" -> "المصروفات"; else -> "العملاء" }) } }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).clickable { onOpen("التقارير") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFECEBFF)), contentAlignment = Alignment.Center) { Icon(Icons.Default.BarChart, null, tint = Violet) }
                Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("تقارير تجارتك", fontWeight = FontWeight.Bold, color = Ink); Text("راجع حركة البيع والأرباح", color = Muted, fontSize = 11.sp) }; Icon(Icons.Default.ChevronLeft, null, tint = Muted)
            }
        }
    }
}

@Composable private fun HeroMetric(label: String, value: String) {
    Column(Modifier.width(132.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .13f)).padding(12.dp)) {
        Text(label, color = Color.White.copy(alpha = .75f), fontSize = 11.sp); Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable private fun SectionTitle(title: String, subtitle: String) {
    Column { Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold); Text(subtitle, color = Muted, fontSize = 11.sp) }
}

@Composable private fun StatCard(title: String, value: String, unit: String, icon: ImageVector, accent: Color, modifier: Modifier) {
    var shown by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else .92f, tween(420, easing = FastOutSlowInEasing), label = "statScale")
    Surface(modifier = modifier.scale(scale), color = Color.White, shape = RoundedCornerShape(20.dp), shadowElevation = 1.dp) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = .12f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = accent, modifier = Modifier.size(19.dp)) }; Spacer(Modifier.weight(1f)); Icon(Icons.Default.MoreHoriz, null, tint = Muted) }
            Text(title, color = Muted, fontSize = 11.sp); Row(verticalAlignment = Alignment.Bottom) { Text(value, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold); Spacer(Modifier.width(4.dp)); Text(unit, color = Muted, fontSize = 10.sp, modifier = Modifier.padding(bottom = 3.dp)) }
        }
    }
}

private data class MenuItem(val title: String, val icon: ImageVector, val color: Color)
@Composable private fun ActionTile(item: MenuItem, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.White, shape = RoundedCornerShape(18.dp), shadowElevation = 1.dp) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(item.color.copy(alpha = .12f)), contentAlignment = Alignment.Center) { Icon(item.icon, null, tint = item.color) }
            Spacer(Modifier.width(10.dp)); Text(item.title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable private fun SimplePage(title: String, subtitle: String, icon: ImageVector) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(title, color = Ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Surface(color = Color.White, shape = RoundedCornerShape(24.dp), shadowElevation = 1.dp) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(76.dp).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Teal.copy(alpha = .16f), Violet.copy(alpha = .16f)))), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Teal, modifier = Modifier.size(38.dp)) }
                Text(title, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold); Text(subtitle, color = Muted, fontSize = 13.sp)
                Text("سيتم توصيل هذه الشاشة بوظائف النظام وقاعدة البيانات في المرحلة التالية.", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable private fun MorePage(onOpen: (String) -> Unit) {
    val items = listOf("المصروفات" to Icons.Default.ReceiptLong, "العملاء والديون" to Icons.Default.People, "الموردون" to Icons.Default.LocalShipping, "الموظفون" to Icons.Default.Badge, "التقارير" to Icons.Default.QueryStats, "الفروع" to Icons.Default.Store, "الإعدادات" to Icons.Default.Settings)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("كل الأقسام", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold); Text("إدارة كل تفاصيل نشاطك", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)) }
        items(items.size) { index ->
            val (name, icon) = items[index]
            Surface(onClick = { onOpen(name) }, color = Color.White, shape = RoundedCornerShape(17.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFEAF5F5)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Teal) }
                    Spacer(Modifier.width(13.dp)); Text(name, color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Icon(Icons.Default.ChevronLeft, null, tint = Muted)
                }
            }
        }
    }
}
