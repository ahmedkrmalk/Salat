package com.salatiplus.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.salatiplus.app.alarms.AlarmScheduler
import com.salatiplus.app.prayer.PrayerTimesCalculator
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true || result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            loadLocationAndSchedule()
        } else {
            scheduleWithSavedLocation()
        }
    }

    override fun onResume() {
        super.onResume()
        scheduleWithSavedLocation()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) permissions += Manifest.permission.POST_NOTIFICATIONS
        permissions += Manifest.permission.ACCESS_FINE_LOCATION
        permissions += Manifest.permission.ACCESS_COARSE_LOCATION
        if (permissions.isNotEmpty()) permissionLauncher.launch(permissions.toTypedArray())
        AlarmScheduler.createChannel(this)
        AlarmScheduler.requestExactAlarmPermission(this)
        scheduleWithSavedLocation()
        setContent { SalatiApp() }
    }

    private fun scheduleWithSavedLocation() {
        val prefs = getSharedPreferences("salati_settings", MODE_PRIVATE)
        val lat = prefs.getFloat("latitude", 30.0444f).toDouble()
        val lon = prefs.getFloat("longitude", 31.2357f).toDouble()
        val pre = prefs.getBoolean("pre_alert", true)
        AlarmScheduler.scheduleDay(this, LocalDate.now(), lat, lon, pre)
        AlarmScheduler.scheduleDay(this, LocalDate.now().plusDays(1), lat, lon, pre)
    }

    private fun loadLocationAndSchedule() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        LocationServices.getFusedLocationProviderClient(this).lastLocation
            .addOnSuccessListener { location ->
                if (location != null) {
                    getSharedPreferences("salati_settings", MODE_PRIVATE).edit()
                        .putFloat("latitude", location.latitude.toFloat())
                        .putFloat("longitude", location.longitude.toFloat()).apply()
                    scheduleWithSavedLocation()
                }
            }
    }
}

private data class Prayer(val name: String, val time: String, val key: String)

@Composable
private fun SalatiApp() {
    val context = LocalContext.current
    val settings = remember { context.getSharedPreferences("salati_settings", android.content.Context.MODE_PRIVATE) }
    var themeIndex by remember { mutableIntStateOf(settings.getInt("theme_index", 0).coerceIn(0, 23)) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var count by remember { mutableIntStateOf(settings.getInt("tasbih_count", 0)) }
    var preAlert by remember { mutableStateOf(settings.getBoolean("pre_alert", true)) }
    val palettes = listOf(
        listOf(Color(0xFF071B33), Color(0xFF126E82), Color(0xFFFFD166)),
        listOf(Color(0xFF241044), Color(0xFF7B2CBF), Color(0xFFFFC857)),
        listOf(Color(0xFF052E2B), Color(0xFF168A72), Color(0xFFB7EF6A)),
        listOf(Color(0xFF351313), Color(0xFFB23A48), Color(0xFFFFD6A5)),
        listOf(Color(0xFF14213D), Color(0xFF4361EE), Color(0xFF4CC9F0)),
        listOf(Color(0xFF302B27), Color(0xFF8D6E63), Color(0xFFFFD8A8))
    ) + (0..17).map { i ->
        val hue = (i * 19 + 15) % 360
        listOf(Color.hsv(hue.toFloat(), .62f, .22f), Color.hsv(hue.toFloat(), .72f, .62f), Color.hsv((hue+42).toFloat(), .55f, 1f))
    }
    val p = palettes[themeIndex]
    val prayers = remember {
        val lat = settings.getFloat("latitude", 30.0444f).toDouble()
        val lon = settings.getFloat("longitude", 31.2357f).toDouble()
        val t = PrayerTimesCalculator.calculate(LocalDate.now(), lat, lon)
        listOf(
            Prayer("الفجر", t.fajr, "fajr"), Prayer("الشروق", t.sunrise, "sunrise"),
            Prayer("الظهر", t.dhuhr, "dhuhr"), Prayer("العصر", t.asr, "asr"),
            Prayer("المغرب", t.maghrib, "maghrib"), Prayer("العشاء", t.isha, "isha")
        )
    }
    MaterialTheme(colorScheme = darkColorScheme(
        primary = p[2], secondary = p[1], background = p[0], surface = p[0],
        onPrimary = Color.Black, onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = p[0], bottomBar = {
            NavigationBar(containerColor = p[0]) {
                listOf("الرئيسية", "القبلة", "المسبحة", "الإعدادات").forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = selectedTab == i, onClick = { selectedTab = i },
                        icon = { Icon(listOf(Icons.Default.Home, Icons.Default.Explore, Icons.Default.Favorite, Icons.Default.Settings)[i], null) },
                        label = { Text(label) }, colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = p[2], selectedTextColor = p[2],
                            indicatorColor = p[1], unselectedIconColor = Color.LightGray
                        )
                    )
                }
            }
        }) { padding ->
            when (selectedTab) {
                0 -> HomeScreen(p, prayers, padding, preAlert) {
                    preAlert = it
                    context.getSharedPreferences("salati_settings", android.content.Context.MODE_PRIVATE).edit().putBoolean("pre_alert", it).apply()
                    val prefs = context.getSharedPreferences("salati_settings", android.content.Context.MODE_PRIVATE)
                    val lat = prefs.getFloat("latitude", 30.0444f).toDouble()
                    val lon = prefs.getFloat("longitude", 31.2357f).toDouble()
                    AlarmScheduler.scheduleDay(context, LocalDate.now(), lat, lon, it)
                    AlarmScheduler.scheduleDay(context, LocalDate.now().plusDays(1), lat, lon, it)
                }
                1 -> QiblaScreen(p, padding)
                2 -> TasbihScreen(p, padding, count) { count = it; settings.edit().putInt("tasbih_count", it).apply() }
                else -> SettingsScreen(p, padding, themeIndex, { themeIndex = it; settings.edit().putInt("theme_index", it).apply() }, preAlert) {
                    preAlert = it
                    context.getSharedPreferences("salati_settings", android.content.Context.MODE_PRIVATE).edit().putBoolean("pre_alert", it).apply()
                    val prefs = context.getSharedPreferences("salati_settings", android.content.Context.MODE_PRIVATE)
                    val lat = prefs.getFloat("latitude", 30.0444f).toDouble()
                    val lon = prefs.getFloat("longitude", 31.2357f).toDouble()
                    AlarmScheduler.scheduleDay(context, LocalDate.now(), lat, lon, it)
                    AlarmScheduler.scheduleDay(context, LocalDate.now().plusDays(1), lat, lon, it)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(p: List<Color>, prayers: List<Prayer>, padding: PaddingValues, preAlert: Boolean, onPreAlert: (Boolean)->Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("السلام عليكم", color = Color.White.copy(.75f))
                    Text("حي على الصلاة", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Icon(Icons.Default.NotificationsActive, null, tint = p[2], modifier = Modifier.size(30.dp))
            }
        }
        item {
            Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = p[1])) {
                Column(Modifier.fillMaxWidth().padding(22.dp)) {
                    Text("مواقيت الصلاة اليوم", color = Color.White.copy(.8f))
                    Text("مواقيت حسب موقعك • GPS", color = Color.White.copy(.8f), fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("الصلاة القادمة", color = Color.White.copy(.8f))
                    Text("الظهر", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    Text("تابع الوقت المتبقي للصلاة", color = Color.White.copy(.8f))
                }
            }
        }
        item { Text("مواقيت اليوم", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        items(prayers.size) { i ->
            val prayer = prayers[i]
            Card(colors = CardDefaults.cardColors(containerColor = Color.White.copy(.09f)), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(prayer.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(prayer.time, color = p[2], fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White.copy(.08f))) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text("تنبيه قبل الصلاة", color = Color.White); Text("قبل الموعد بـ 15 دقيقة", color = Color.LightGray, fontSize = 12.sp) }
                    Switch(checked = preAlert, onCheckedChange = onPreAlert)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White.copy(.08f))) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WbSunny, null, tint = p[2])
                    Spacer(Modifier.width(10.dp))
                    Column { Text("الطقس", color = Color.White); Text("سيتم جلب الطقس حسب موقعك عند تفعيل خدمة الموقع", color = Color.LightGray, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun QiblaScreen(p: List<Color>, padding: PaddingValues) {
    Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Explore, null, tint = p[2], modifier = Modifier.size(110.dp))
        Text("اتجاه القبلة", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("سيتم تفعيل البوصلة الحية بعد معايرة مستشعر الهاتف", color = Color.LightGray)
    }
}

@Composable
private fun TasbihScreen(p: List<Color>, padding: PaddingValues, count: Int, onCount: (Int)->Unit) {
    Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("المسبحة الإلكترونية", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(28.dp))
        Text(count.toString(), color = p[2], fontSize = 64.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Button(onClick = { onCount(count + 1) }, colors = ButtonDefaults.buttonColors(containerColor = p[2])) {
            Text("تسبيح", color = Color.Black, fontSize = 20.sp)
        }
        TextButton(onClick = { onCount(0) }) { Text("تصفير العداد", color = Color.White) }
    }
}

@Composable
private fun SettingsScreen(p: List<Color>, padding: PaddingValues, theme: Int, onTheme: (Int)->Unit, pre: Boolean, onPre: (Boolean)->Unit) {
    val context = LocalContext.current
    val audioPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            context.getSharedPreferences("salati_settings", android.content.Context.MODE_PRIVATE).edit().putString("adhan_uri", uri.toString()).apply()
        }
    }
    Column(Modifier.fillMaxSize().padding(padding).padding(18.dp)) {
        Text("الإعدادات والتخصيص", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("تنبيه قبل الصلاة بـ15 دقيقة", color = Color.White)
            Switch(pre, onPre)
        }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.MusicNote, null)
            Spacer(Modifier.width(8.dp))
            Text(if (context.getSharedPreferences("salati_settings", android.content.Context.MODE_PRIVATE).contains("adhan_uri")) "تغيير ملف صوت الأذان" else "اختيار ملف صوت الأذان / المؤذن")
        }
        Text("اختر ملف أذان محفوظًا على هاتفك. سيستخدمه التطبيق عند موعد الصلاة.", color = Color.LightGray, fontSize = 12.sp)
        Spacer(Modifier.height(20.dp))
        Text("اختر الثيم • 24 لوحة لونية", color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        for (r in 0 until 6) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in 0 until 4) {
                    val index = r * 4 + c
                    val hue = (index * 19 + 15) % 360
                    val color = if (index < 6) listOf(Color(0xFF126E82), Color(0xFF7B2CBF), Color(0xFF168A72), Color(0xFFB23A48), Color(0xFF4361EE), Color(0xFF8D6E63))[index] else Color.hsv(hue.toFloat(), .72f, .62f)
                    Surface(onClick = { onTheme(index) }, color = color, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                        Box(contentAlignment = Alignment.Center) { if (theme == index) Icon(Icons.Default.Check, null, tint = Color.White) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Text("الموقع الافتراضي عند تعذر GPS: القاهرة. يمكن تفعيل اختيار المدينة اليدوي في التحديث التالي.", color = Color.LightGray, fontSize = 12.sp)
    }
}
