package com.yurii.sip
import android.Manifest
import android.content.Intent
import android.os.*
import android.provider.Settings
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

val Midnight = Color(0xFF1E1F26); val Ink = Color(0xFF283655); val Berry = Color(0xFF4D648D); val Violet = Color(0xFFD0E1F9)
private val Dark = darkColorScheme(primary = Violet, onPrimary = Midnight, secondary = Berry, secondaryContainer = Berry,
    onSecondaryContainer = Violet, background = Midnight, onBackground = Violet, surface = Midnight, onSurface = Violet,
    surfaceVariant = Ink, onSurfaceVariant = Violet, surfaceContainer = Ink, surfaceContainerHigh = Ink,
    surfaceContainerHighest = Ink, outline = Berry)
private val Light = lightColorScheme(primary = Ink, onPrimary = Violet, secondary = Berry, secondaryContainer = Violet,
    onSecondaryContainer = Midnight, background = Color(0xFFF4F8FE), onBackground = Midnight, surface = Color(0xFFF4F8FE),
    onSurface = Midnight, surfaceVariant = Violet, onSurfaceVariant = Midnight, surfaceContainer = Violet,
    surfaceContainerHigh = Violet, surfaceContainerHighest = Violet, outline = Berry)

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) Dark else Light, AppShapes, AppType) { Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainer)))) { Root() }
                } }
        }
    }
    override fun onResume() {
        super.onResume()
        CoroutineScope(Dispatchers.IO).launch { Reminders.schedule(applicationContext) }
    }
}

@Composable fun Root() {
    val c = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val p = remember { Store.profile(c) }.collectAsState(null).value ?: return
    var tab by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun save(n: Profile) { scope.launch {
        Store.save(c, n); Reminders.schedule(c)
        val today = Calc.day(LocalDateTime.now(), n.wake).toString()
        val dao = Store.dao(c)
        if (dao.stats().first().any { it.date == today }) dao.put(Day(today, n.target))
    } }
    if (!p.onboarded) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
            Glyph(0, modifier = Modifier.size(96.dp).align(Alignment.CenterHorizontally))
            Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.headlineMedium)
            ProfileForm(p, stringResource(R.string.start)) {
                save(it.copy(onboarded = true))
                if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        return
    }
    Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground, bottomBar = {
        NavigationBar(containerColor = Color.Transparent) {
            listOf(R.string.today to 0, R.string.stats to 1, R.string.settings to 2).forEachIndexed { i, (name, icon) ->
                NavigationBarItem(tab == i, { tab = i }, { Glyph(icon) }, label = { Text(stringResource(name)) })
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).padding(horizontal = 20.dp)) {
            when (tab) {
                0 -> Today(p)
                1 -> Statistics(p)
                else -> Column(Modifier.verticalScroll(rememberScrollState())) {
                    val enabled = c.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()
                    val exact = Build.VERSION.SDK_INT < 31 || c.getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms()
                    fun open(action: String) = c.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName))
                    Text(stringResource(R.string.notif, stringResource(if (enabled) R.string.on else R.string.off)))
                    Text(stringResource(R.string.timing, stringResource(if (exact) R.string.exact else R.string.approx)))
                    if (Build.VERSION.SDK_INT >= 33) TextButton({ c.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS,
                        android.net.Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) { Text(stringResource(R.string.language)) }
                    TextButton({ open(Settings.ACTION_APP_NOTIFICATION_SETTINGS) }) { Text(stringResource(R.string.notif_settings)) }
                    if (!exact) TextButton({ c.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        android.net.Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) { Text(stringResource(R.string.allow_exact)) }
                    ProfileForm(p, stringResource(R.string.save), full = true) { save(it); tab = 0 }
                }
            }
        }
    }
}

@Composable fun Field(label: String, value: String, set: (String) -> Unit) = OutlinedTextField(
    value, set, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraSmall, label = { Text(label) }, singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = if (":" in value) KeyboardType.Text else KeyboardType.Decimal))

private fun minutes(s: String) = runCatching { LocalTime.parse(s.trim()).run { hour * 60 + minute } }.getOrNull()

@Composable fun ProfileForm(p: Profile, action: String, full: Boolean = false, done: (Profile) -> Unit) {
    var age by remember { mutableStateOf("${p.age}") }
    var kg by remember { mutableStateOf("${p.weight}") }
    var manual by remember { mutableStateOf(if (p.onboarded) "${p.target}" else "") }
    var wake by remember { mutableStateOf(Calc.clock(p.wake)) }
    var sleep by remember { mutableStateOf(Calc.clock(p.sleep)) }
    var every by remember { mutableStateOf("${p.interval}") }
    var mgg by remember { mutableStateOf("${p.mgPerG}") }
    var teaMl by remember { mutableStateOf("${p.teaMl}") }
    var teaMg by remember { mutableStateOf("${p.teaMg}") }
    var error by remember { mutableStateOf(false) }
    val a = age.toIntOrNull()?.takeIf { it in 14..100 }
    val w = kg.toIntOrNull()?.takeIf { it in 30..250 }
    val suggested = if (a != null && w != null) Calc.targetGlasses(a, w) else null
    Spacer(Modifier.height(16.dp))
    Field(stringResource(R.string.age), age) { age = it }
    Field(stringResource(R.string.weight), kg) { kg = it }
    Field(stringResource(R.string.glasses_field, "${suggested ?: "?"}"), manual) { manual = it }
    Spacer(Modifier.height(16.dp))
    Field(stringResource(R.string.wake), wake) { wake = it }
    Field(stringResource(R.string.sleep), sleep) { sleep = it }
    if (full) {
        Spacer(Modifier.height(16.dp))
        Field(stringResource(R.string.mgg), mgg) { mgg = it }
    }
    if (error) Text(stringResource(R.string.error), color = MaterialTheme.colorScheme.error)
    Button({
        val t = if (manual.isBlank()) suggested else manual.toIntOrNull()?.takeIf { it in 4..16 }
        val from = minutes(wake); val to = minutes(sleep); val step = every.toIntOrNull()?.takeIf { it in 15..360 }
        val m = mgg.replace(',', '.').toFloatOrNull()?.takeIf { it in 1f..30f }
        val ml = teaMl.toIntOrNull()?.takeIf { it in 50..1000 }; val mg = teaMg.toIntOrNull()?.takeIf { it in 0..200 }
        if (a == null || w == null || t == null || from == null || to == null || step == null || m == null || ml == null || mg == null ||
            (to - from + 1440) % 1440 < 240)
            error = true
        else done(p.copy(age = a, weight = w, target = t, wake = from, sleep = to, interval = step, mgPerG = m, teaMl = ml, teaMg = mg))
    }, Modifier.fillMaxWidth().padding(vertical = 20.dp).height(56.dp)) { Text(action) }
}
