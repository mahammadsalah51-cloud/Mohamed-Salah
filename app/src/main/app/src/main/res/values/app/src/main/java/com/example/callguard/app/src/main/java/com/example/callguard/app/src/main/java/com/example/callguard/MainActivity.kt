package com.example.callguard

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Surface(Modifier.fillMaxSize()) { App() }
                }
            }
        }
    }
}

fun isScreener(c: Context): Boolean = try {
    c.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
} catch (_: Exception) {
    false
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var tab by remember { mutableIntStateOf(0) }
    var v by remember { mutableIntStateOf(0) }
    var enabled by remember { mutableStateOf(store.enabled) }
    var hasRole by remember { mutableStateOf(isScreener(ctx)) }
    var hasContacts by remember {
        mutableStateOf(ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        hasRole = isScreener(ctx)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasContacts = it
    }

    Column(Modifier.statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("حامي المكالمات", style = MaterialTheme.typography.headlineSmall)
                Text(if (enabled) "الحماية مفعّلة" else "الحماية متوقفة", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = enabled, onCheckedChange = { enabled = it; store.enabled = it })
        }
        Spacer(Modifier.height(8.dp))
        if (!hasRole) {
            Button(
                onClick = {
                    try {
                        val rm = ctx.getSystemService(RoleManager::class.java)
                        val intent = rm?.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                        if (intent != null) roleLauncher.launch(intent)
                    } catch (_: Exception) {
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("الخطوة 1: اختار التطبيق كمصفّي للمكالمات (مطلوب)")
            }
        }
        if (!hasContacts) {
            Button(
                onClick = { permLauncher.launch(Manifest.permission.READ_CONTACTS) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("الخطوة 2: اسمح بقراءة جهات الاتصال (لمعرفة المفضلة)")
            }
        }
        TabRow(selectedTabIndex = tab) {
            listOf("السجل", "القائمة السوداء", "الإعدادات").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i; v++ }, text = { Text(t) })
            }
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            0 -> LogTab(store, v) { v++ }
            1 -> BlackTab(store, v) { v++ }
            else -> SettingsTab(store)
        }
    }
}

fun reasonText(r: String) = when (r) {
    "not_favorite" -> "خارج المفضلة"
    "hidden" -> "رقم مخفي"
    "blacklist" -> "قائمة سوداء"
    else -> r
}

@Composable
fun LogTab(store: Store, v: Int, bump: () -> Unit) {
    val logs = remember(v) { store.log() }
    val fmt = remember { SimpleDateFormat("d/M HH:mm", Locale.getDefault()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${logs.size} مكالمة تم كتمها", Modifier.weight(1f))
        TextButton(onClick = { store.clearLog(); bump() }) { Text("مسح السجل") }
    }
    LazyColumn {
        items(logs) { e ->
            ListItem(
                headlineContent = { Text(e.name.ifBlank { e.phone.ifBlank { "رقم مخفي" } }) },
                supportingContent = { Text(fmt.format(Date(e.time)) + " • " + reasonText(e.reason)) }
            )
            HorizontalDivider()
        }
    }
}

@Composable
fun BlackTab(store: Store, v: Int, bump: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    val list = remember(v) { store.blacklist() }
    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("الاسم (اختياري)") }, singleLine = true)
    OutlinedTextField(
        phone, { phone = it }, Modifier.fillMaxWidth(), label = { Text("الرقم") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
    )
    Button(
        onClick = {
            if (phone.count { it.isDigit() } >= 5) {
                store.addBlack(Entry(name.trim(), phone.trim()))
                name = ""
                phone = ""
                bump()
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("إضافة للقائمة")
    }
    LazyColumn {
        items(list, key = { it.phone }) { b ->
            ListItem(
                headlineContent = { Text(b.name.ifBlank { b.phone }) },
                supportingContent = { Text(b.phone) },
                trailingContent = { TextButton(onClick = { store.removeBlack(b.phone); bump() }) { Text("حذف") } }
            )
            HorizontalDivider()
        }
    }
}

@Composable
fun RadioRow(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
fun SettingsTab(store: Store) {
    var mode by remember { mutableStateOf(store.mode) }
    var action by remember { mutableStateOf(store.action) }
    Column {
        Text("وضع الحماية", style = MaterialTheme.typography.titleMedium)
        RadioRow(mode == "favorites", "المفضلة فقط: يرن عليك المفضلين، والباقي يتكتم") { mode = "favorites"; store.mode = "favorites" }
        RadioRow(mode == "blacklist", "الحظر المخصص: أرقام القائمة السوداء فقط تتكتم") { mode = "blacklist"; store.mode = "blacklist" }
        Spacer(Modifier.height(16.dp))
        Text("أسلوب التعامل مع المكالمة", style = MaterialTheme.typography.titleMedium)
        RadioRow(action == "silence", "كتم الرنين (المتصل يسمع رنين عادي ومش هيعرف)") { action = "silence"; store.action = "silence" }
        RadioRow(action == "reject", "رفض المكالمة (المتصل ممكن يحس إنها اتقفلت)") { action = "reject"; store.action = "reject" }
        Spacer(Modifier.height(16.dp))
        Text("التطبيق شغال بدون إنترنت، وكل بياناتك محفوظة على موبايلك فقط.", style = MaterialTheme.typography.bodySmall)
    }
}
