package ru.badkiko.ubergal

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val ru = Locale.forLanguageTag("ru")
private val dateFmt = DateTimeFormatter.ofPattern("d MMMM", ru)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(this)
        setContent {
            val p by store.plans.collectAsStateWithLifecycle(initialValue = Plan())
            val scope = rememberCoroutineScope()
            UberTheme(p) {
                PlannerScreen(p) { change ->
                    scope.launch {
                        val updated = store.change(change)
                        AlarmEngine.schedule(this@MainActivity, updated)
                        refreshWidgets(this@MainActivity)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UberTheme(p: Plan, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = when (p.appearance) {
        Appearance.SYSTEM -> isSystemInDarkTheme()
        Appearance.LIGHT -> false
        Appearance.DARK -> true
    }
    MaterialExpressiveTheme(colorScheme = plannerColors(context, p.palette, dark), content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun plannerColors(context: Context, palette: Palette, dark: Boolean): ColorScheme = when (palette) {
        Palette.DYNAMIC -> if (Build.VERSION.SDK_INT >= 31) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else if (dark) darkColorScheme() else expressiveLightColorScheme()
        Palette.EXPRESSIVE -> if (dark) darkColorScheme(
            primary = Color(0xFFD2C2F6), onPrimary = Color(0xFF372750), primaryContainer = Color(0xFF504369), onPrimaryContainer = Color(0xFFF0E6FF),
            secondary = Color(0xFFE9B7CF), onSecondary = Color(0xFF4D263B), secondaryContainer = Color(0xFF614257), onSecondaryContainer = Color(0xFFFFD8E9),
            tertiary = Color(0xFFA8D8C8), onTertiary = Color(0xFF183C32), tertiaryContainer = Color(0xFF254E43), onTertiaryContainer = Color(0xFFC9F5E5),
            surface = Color(0xFF18151F), background = Color(0xFF18151F), onSurface = Color(0xFFE8E1ED), onSurfaceVariant = Color(0xFFC7BED1),
            surfaceContainer = Color(0xFF24212D), surfaceContainerHigh = Color(0xFF2D2938), surfaceContainerHighest = Color(0xFF383342)
        ) else lightColorScheme(
            primary = Color(0xFF655183), onPrimary = Color.White, primaryContainer = Color(0xFFEBDDFF), onPrimaryContainer = Color(0xFF25143F),
            secondary = Color(0xFF89516C), onSecondary = Color.White, secondaryContainer = Color(0xFFFFD8E9), onSecondaryContainer = Color(0xFF371328),
            tertiary = Color(0xFF326759), onTertiary = Color.White, tertiaryContainer = Color(0xFFBDEDDD), onTertiaryContainer = Color(0xFF073A2E),
            surface = Color(0xFFFCF7FF), background = Color(0xFFFCF7FF), onSurface = Color(0xFF211B29), onSurfaceVariant = Color(0xFF51485D),
            surfaceContainer = Color(0xFFF0EAF5), surfaceContainerHigh = Color(0xFFE9E2EF), surfaceContainerHighest = Color(0xFFE0D9E7)
        )
        Palette.MONO -> if (dark) darkColorScheme(
            primary = Color(0xFFE0E0E0), onPrimary = Color(0xFF222222),
            primaryContainer = Color(0xFF414141), onPrimaryContainer = Color.White,
            secondary = Color(0xFFC9C9C9), onSecondary = Color(0xFF252525), secondaryContainer = Color(0xFF303030),
            onSecondaryContainer = Color.White, tertiary = Color(0xFFE0E0E0), onTertiary = Color(0xFF252525),
            tertiaryContainer = Color(0xFF505050), onTertiaryContainer = Color.White,
            background = Color(0xFF121212), surface = Color(0xFF171717),
            surfaceContainer = Color(0xFF252525), surfaceContainerHigh = Color(0xFF303030),
            surfaceContainerHighest = Color(0xFF383838), onSurface = Color.White,
            onSurfaceVariant = Color(0xFFBDBDBD), outline = Color(0xFF898989)
        ) else lightColorScheme(
            primary = Color(0xFF303030), onPrimary = Color.White,
            primaryContainer = Color(0xFFDEDEDE), onPrimaryContainer = Color.Black,
            secondary = Color(0xFF555555), onSecondary = Color.White, secondaryContainer = Color(0xFFEAEAEA),
            onSecondaryContainer = Color.Black, tertiary = Color(0xFF505050), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFCFCFCF), onTertiaryContainer = Color.Black,
            background = Color(0xFFF9F9F9), surface = Color(0xFFF9F9F9),
            surfaceContainer = Color(0xFFEFEFEF), surfaceContainerHigh = Color(0xFFE5E5E5),
            surfaceContainerHighest = Color(0xFFDADADA), onSurface = Color.Black,
            onSurfaceVariant = Color(0xFF555555), outline = Color(0xFF888888)
        )
    }

private typealias Change = ((Plan) -> Plan) -> Unit
private enum class Page(val label: String, val glyph: String) {
    TODAY("Сегодня","⌂"), SHIFTS("Смены","▦"), ALARMS("Будильник","◷"), CYCLE("Цикл","✿"), SETTINGS("Настройки","⚙")
}

@Composable
private fun PlannerScreen(p: Plan, change: Change) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var page by rememberSaveable { mutableStateOf(runCatching { Page.valueOf((context as? Activity)?.intent?.getStringExtra("page") ?: "TODAY") }.getOrDefault(Page.TODAY)) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    var exact by remember { mutableStateOf(AlarmEngine.allowed(context)) }
    var notificationAllowed by remember { mutableStateOf(notificationsAllowed(context)) }
    var fullScreenGranted by remember { mutableStateOf(fullScreenAllowed(context)) }
    val scope = rememberCoroutineScope()
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                today = LocalDate.now()
                exact = AlarmEngine.allowed(context)
                notificationAllowed = notificationsAllowed(context)
                fullScreenGranted = fullScreenAllowed(context)
                scope.launch { AlarmEngine.schedule(context, Store(context).read()); refreshWidgets(context) }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Page.entries.forEach { item ->
                    NavigationBarItem(selected = page == item, onClick = { page = item },
                        icon = { Text(item.glyph, fontSize = 25.sp) },
                        label = { Text(item.label, fontSize = 10.sp, maxLines = 1) })
                }
            }
        }
    ) { padding ->
        AnimatedContent(page, modifier = Modifier.padding(padding), label = "navigation") { target ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("UBERGAL  /  " + today.format(DateTimeFormatter.ofPattern("EEE, d MMM", ru)).uppercase(ru), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(target.label, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                when(target) {
                    Page.TODAY -> Home(p, today, exact, { page = it })
                    Page.SHIFTS -> Shifts(p, today, change)
                    Page.ALARMS -> Alarms(p, exact, notificationAllowed, fullScreenGranted, { notificationAllowed = notificationsAllowed(context) }, change)
                    Page.CYCLE -> Cycle(p, today, change)
                    Page.SETTINGS -> Preferences(p, change)
                }
            }
        }
    }
}

@Composable
private fun Panel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = MaterialTheme.colorScheme
    val ink = when(color) {
        c.primaryContainer -> c.onPrimaryContainer
        c.secondaryContainer -> c.onSecondaryContainer
        c.tertiaryContainer -> c.onTertiaryContainer
        c.errorContainer -> c.onErrorContainer
        else -> c.onSurface
    }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = color, contentColor = ink) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun Home(p: Plan, today: LocalDate, exact: Boolean, navigate: (Page) -> Unit) {
    val work = p.shift(today) == Shift.WORK
    val c = MaterialTheme.colorScheme
    val next = p.nextShift(today.plusDays(1), if (work) Shift.FREE else Shift.WORK)
    Panel {
        Text("ГРАФИК 2 / 2", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(100.dp).background(if(work) c.primary else c.secondary, PetalShape), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val ink = if(work) c.onPrimary else c.onSecondary
                    Text(today.dayOfMonth.toString(), color = ink, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                    Text(today.format(DateTimeFormatter.ofPattern("MMM", ru)), color = ink, fontSize = 13.sp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (work) "Рабочий день" else "Выходной", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(next?.let { (if (work) "Отдых " else "На работу ") + it.format(dateFmt) } ?: "Следующая смена не задана", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(7) { i ->
                val d = today.plusDays(i.toLong())
                val working = p.shift(d) == Shift.WORK
                val fill = if(working) c.primaryContainer else c.surfaceContainerHighest
                val ink = if(working) c.onPrimaryContainer else c.onSurface
                Surface(Modifier.weight(1f), color = fill, contentColor = ink,
                    border = if(i == 0) BorderStroke(2.dp, c.primary) else null,
                    shape = if (working) RoundedCornerShape(12.dp) else CircleShape) {
                    Column(Modifier.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(d.format(DateTimeFormatter.ofPattern("EE", ru)), fontSize = 10.sp)
                        Text(d.dayOfMonth.toString(), fontWeight = FontWeight.Bold)
                        Text(if(working) "Р" else "В", fontSize = 9.sp)
                    }
                }
            }
        }
        Button(onClick = { navigate(Page.SHIFTS) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть график") }
    }
    Panel {
        Text("◷  СЛЕДУЮЩИЙ БУДИЛЬНИК", style = MaterialTheme.typography.labelLarge)
        val alarm = p.nextAlarm()
        Text(if (alarm != null && exact) alarm.toLocalTime().format(timeFmt) else "— : —", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
        Text(if (!exact && alarm != null) "Требуется разрешение" else alarm?.toLocalDate()?.format(dateFmt) ?: "Пока не настроен")
        OutlinedButton(onClick = { navigate(Page.ALARMS) }) { Text("Настроить") }
    }
    Panel(color = c.secondaryContainer) {
        Text("✿  ТВОЙ ЦИКЛ", style = MaterialTheme.typography.labelLarge)
        val date = p.predictedStart(today)
        Text(date?.let { "≈ " + ChronoUnit.DAYS.between(today, it) + " дн." } ?: "Добавь начало цикла", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(date?.let { "До прогнозируемых месячных · " + it.format(dateFmt) } ?: "Личный календарь, только на устройстве")
        FilledTonalButton(onClick = { navigate(Page.CYCLE) }) { Text("Календарь цикла") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Shifts(p: Plan, today: LocalDate, change: Change) {
    var selected by remember { mutableStateOf(today) }
    var anchorPicker by remember { mutableStateOf(false) }
    Panel {
        Text("Первый рабочий день", style = MaterialTheme.typography.titleMedium)
        Text(p.anchor.format(dateFmt) + " " + p.anchor.year, style = MaterialTheme.typography.headlineSmall)
        FilledTonalButton(onClick = { anchorPicker = true }) { Text("Изменить начало графика") }
        Text("Два рабочих дня, затем два выходных. Нажми на дату для исключения.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    MonthCalendar(today, selected, { selected = it }, { d -> if (p.shift(d) == Shift.WORK) DayMark.WORK else DayMark.FREE })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) { Text("Р · Рабочий", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onPrimaryContainer) }
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) { Text("В · Выходной", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurface) }
    }
    Panel {
        Text(selected.format(dateFmt), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = p.shift(selected) == Shift.WORK, onClick = { change { it.copy(overrides = it.overrides + (selected to Shift.WORK)) } }, label = { Text("Рабочий") })
            FilterChip(selected = p.shift(selected) == Shift.FREE, onClick = { change { it.copy(overrides = it.overrides + (selected to Shift.FREE)) } }, label = { Text("Выходной") })
        }
        if (selected in p.overrides) TextButton(onClick = { change { it.copy(overrides = it.overrides - selected) } }) { Text("Вернуть по графику") }
    }
    if (anchorPicker) DateDialog(p.anchor, { anchorPicker = false }) { date -> change { it.copy(anchor = date) }; anchorPicker = false }
}

private object PetalShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val radius = min(size.width, size.height) / 2f
        repeat(361) { i ->
            val a = i * PI / 180.0
            val r = radius * (0.945 + 0.05 * cos(10 * a))
            val x = size.width / 2 + (r * cos(a)).toFloat()
            val y = size.height / 2 + (r * sin(a)).toFloat()
            if(i == 0) path.moveTo(x,y) else path.lineTo(x,y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

private enum class DayMark { WORK, FREE, PERIOD, PREDICTION, OVULATION, FERTILE, NONE }

@Composable
private fun MonthCalendar(today: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit, mark: (LocalDate) -> DayMark) {
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    val c = MaterialTheme.colorScheme
    val start = month.atDay(1)
    val offset = start.dayOfWeek.value - 1
    val rows = (offset + month.lengthOfMonth() + 6) / 7
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { month = month.minusMonths(1) }) { Text("‹", fontSize = 26.sp) }
            Text(month.atDay(1).format(DateTimeFormatter.ofPattern("LLLL yyyy", ru)).replaceFirstChar { it.titlecase(ru) },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = { month = month.plusMonths(1) }) { Text("›", fontSize = 26.sp) }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = c.onSurfaceVariant) }
        }
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(7) { col ->
                    val n = row * 7 + col - offset + 1
                    if (n !in 1..month.lengthOfMonth()) {
                        Spacer(Modifier.weight(1f).height(42.dp))
                    } else {
                        val d = month.atDay(n)
                        val m = mark(d)
                        val color by animateColorAsState(
                            when (m) {
                                DayMark.WORK -> c.primaryContainer
                                DayMark.FREE -> c.surfaceContainerHighest
                                DayMark.PERIOD -> c.secondary
                                DayMark.PREDICTION -> c.secondaryContainer
                                DayMark.OVULATION -> c.tertiary
                                DayMark.FERTILE -> c.tertiaryContainer
                                DayMark.NONE -> c.surfaceContainerHigh
                            }, label = "day"
                        )
                        val ink = when (m) {
                            DayMark.WORK -> c.onPrimaryContainer
                            DayMark.FREE -> c.onSurface
                            DayMark.PERIOD -> c.onSecondary
                            DayMark.PREDICTION -> c.onSecondaryContainer
                            DayMark.OVULATION -> c.onTertiary
                            DayMark.FERTILE -> c.onTertiaryContainer
                            DayMark.NONE -> c.onSurfaceVariant
                        }
                        Surface(onClick = { onSelect(d) }, modifier = Modifier.weight(1f).height(44.dp),
                            color = color, contentColor = ink, shape = when(m) {
                                DayMark.FREE, DayMark.FERTILE, DayMark.NONE -> CircleShape
                                DayMark.OVULATION -> PetalShape
                                else -> RoundedCornerShape(12.dp)
                            },
                            border = if (d == selected) BorderStroke(2.dp, c.primary) else if(d == today) BorderStroke(1.dp, c.outline) else null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(n.toString(), color = ink, fontWeight = if (d == today) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp)
                                if (m != DayMark.NONE) Text(when(m) {
                                    DayMark.WORK -> "Р"; DayMark.FREE -> "В"; DayMark.PERIOD -> "●"; DayMark.PREDICTION -> "○"; DayMark.OVULATION -> "✦"; DayMark.FERTILE -> "·"; else -> ""
                                }, color = ink, fontSize = 9.sp, lineHeight = 10.sp)
                            }
                        }
                    }
                }
            }
        }
        TextButton(onClick = { month = YearMonth.from(today); onSelect(today) }) { Text("Сегодня") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(date: LocalDate, dismiss: () -> Unit, confirm: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(onDismissRequest = dismiss, confirmButton = {
        TextButton(onClick = { state.selectedDateMillis?.let { confirm(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } }, enabled = state.selectedDateMillis != null) { Text("Выбрать") }
    }, dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } }) { DatePicker(state) }
}

private fun notificationsAllowed(context: Context): Boolean = (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) && context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
private fun fullScreenAllowed(context: Context): Boolean = Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

@Composable
private fun Alarms(p: Plan, exact: Boolean, notifications: Boolean, fullScreen: Boolean, onPermissionResult: () -> Unit, change: Change) {
    val context = LocalContext.current
    val notification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onPermissionResult() }
    var editWork by remember { mutableStateOf<Boolean?>(null) }
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            change { it.copy(ringtone = uri?.toString() ?: "") }
        }
    }
    if (!exact) Panel(color = MaterialTheme.colorScheme.errorContainer) {
        Text("Точные будильники не разрешены", fontWeight = FontWeight.Bold)
        Text("Разреши системный доступ, иначе сигнал не будет запланирован.")
        Button(onClick = {
            if (Build.VERSION.SDK_INT >= 31) context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName)))
        }) { Text("Разрешить") }
    }
    if (!notifications) {
        Panel {
            Text("Уведомления нужны для управления сигналом.")
            FilledTonalButton(onClick = {
                if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notification.launch(Manifest.permission.POST_NOTIFICATIONS)
                else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("Разрешить уведомления") }
        }
    }
    AlarmCard("Рабочие дни", p.workAlarm, p.workEnabled, { change { p -> p.copy(workEnabled = it) } }, { editWork = true })
    AlarmCard("Выходные дни", p.freeAlarm, p.freeEnabled, { change { p -> p.copy(freeEnabled = it) } }, { editWork = false })
    Panel {
        ToggleRow("Вибрация", p.vibrate) { v -> change { it.copy(vibrate = v) } }
        TextButton(onClick = {
            soundPicker.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, if (p.ringtone.isBlank()) RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) else Uri.parse(p.ringtone))
            })
        }) { Text("Мелодия будильника") }
        if (Build.VERSION.SDK_INT >= 34 && !fullScreen) {
            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + context.packageName))) }) { Text("Разрешить полноэкранный сигнал") }
        }
        Text("Повтор сигнала — через 5 минут. Проверь будильник перед использованием.")
        OutlinedButton(onClick = { context.startForegroundService(Intent(context, RingService::class.java)) }) { Text("Проверить сигнал") }
    }
    editWork?.let { work ->
        val time = if (work) p.workAlarm else p.freeAlarm
        ExpressiveTimeDialog(time, if(work) "Рабочие дни" else "Выходные дни", { editWork = null }) { newTime ->
            change { if(work) it.copy(workAlarm = newTime) else it.copy(freeAlarm = newTime) }
            editWork = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveTimeDialog(time: LocalTime, title: String, dismiss: () -> Unit, confirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute, is24Hour = true)
    var dial by rememberSaveable { mutableStateOf(true) }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.padding(16.dp).widthIn(max = 400.dp).fillMaxWidth(), shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("ВРЕМЯ БУДИЛЬНИКА", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (dial) TimePicker(state = state, shapes = TimePickerDefaults.shapes(), colors = TimePickerDefaults.vibrantColors())
                else TimeInput(state = state)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { dial = !dial }, enabled = dial || state.isInputValid) { Text(if(dial) "Ввод" else "Циферблат") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = dismiss) { Text("Отмена") }
                }
                Button(onClick = { confirm(LocalTime.of(state.hour, state.minute)) }, enabled = dial || state.isInputValid, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Сохранить") }
            }
        }
    }
}

@Composable
private fun AlarmCard(title: String, time: LocalTime, enabled: Boolean, toggle: (Boolean) -> Unit, edit: () -> Unit) {
    Panel(color = if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClick = edit)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(time.format(timeFmt), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            }
            Switch(checked = enabled, onCheckedChange = toggle)
        }
        TextButton(onClick = edit) { Text("Изменить время") }
    }
}

@Composable
private fun Cycle(p: Plan, today: LocalDate, change: Change) {
    var selected by remember { mutableStateOf(today) }
    val c = MaterialTheme.colorScheme
    Panel(color = c.secondaryContainer) {
        Text("✿  ЛИЧНЫЙ КАЛЕНДАРЬ", style = MaterialTheme.typography.labelLarge)
        Text(p.predictedStart(today)?.format(dateFmt) ?: "Начни отслеживать", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(if (p.cycleStarts.isEmpty()) "Отметь первый день последних месячных" else "Ожидаемое начало следующих месячных")
        Button(onClick = { change { it.copy(cycleStarts = it.cycleStarts + today) } }, enabled = today !in p.cycleStarts) { Text("Начались сегодня") }
    }
    MonthCalendar(today, selected, { selected = it }) {
        when (p.phase(it)) {
            Phase.PERIOD -> DayMark.PERIOD
            Phase.PREDICTED_PERIOD -> DayMark.PREDICTION
            Phase.OVULATION -> DayMark.OVULATION
            Phase.FERTILE -> DayMark.FERTILE
            else -> DayMark.NONE
        }
    }
    Panel {
        Text("● Месячные   ○ Прогноз   ✦ Овуляция   · Фертильное окно", style = MaterialTheme.typography.bodySmall)
        Text(selected.format(dateFmt), style = MaterialTheme.typography.titleLarge)
        if (selected in p.cycleStarts) OutlinedButton(onClick = { change { it.copy(cycleStarts = it.cycleStarts - selected) } }) { Text("Удалить отметку начала") }
        else Button(onClick = { change { it.copy(cycleStarts = it.cycleStarts + selected) } }, enabled = !selected.isAfter(today)) { Text("Отметить начало месячных") }
        Text("Прогноз приблизительный. Не используй его как метод контрацепции.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
    Panel {
        Stepper("Длина цикла", p.cycleLength, 21..60) { v -> change { it.copy(cycleLength = v) } }
        Stepper("Длительность месячных", p.periodLength, 1..14) { v -> change { it.copy(periodLength = v) } }
    }
    if (p.cycleStarts.isNotEmpty()) Panel {
        Text("История", style = MaterialTheme.typography.titleLarge)
        p.cycleStarts.sortedDescending().take(12).forEach { Text(it.format(dateFmt) + " " + it.year) }
    }
}

@Composable
private fun Stepper(title: String, value: Int, range: IntRange, set: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        TextButton(onClick = { set(value - 1) }, enabled = value > range.first) { Text("−", fontSize = 22.sp) }
        Text(value.toString(), fontWeight = FontWeight.Bold)
        TextButton(onClick = { set(value + 1) }, enabled = value < range.last) { Text("+", fontSize = 22.sp) }
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, toggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked, onCheckedChange = toggle)
    }
}

@Composable
private fun Preferences(p: Plan, change: Change) {
    var clear by remember { mutableStateOf(false) }
    Panel {
        Text("Цветовая тема", style = MaterialTheme.typography.titleLarge)
        Palette.entries.forEach { palette ->
            Row(Modifier.fillMaxWidth().clickable { change { it.copy(palette = palette) } }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = p.palette == palette, onClick = { change { it.copy(palette = palette) } })
                Text(when(palette) { Palette.DYNAMIC -> "Цвета обоев"; Palette.EXPRESSIVE -> "Expressive"; Palette.MONO -> "Монохром" })
            }
        }
    }
    Panel {
        Text("Оформление", style = MaterialTheme.typography.titleLarge)
        Appearance.entries.forEach { appearance ->
            Row(Modifier.fillMaxWidth().clickable { change { it.copy(appearance = appearance) } }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = p.appearance == appearance, onClick = { change { it.copy(appearance = appearance) } })
                Text(when(appearance) { Appearance.SYSTEM -> "Системное"; Appearance.LIGHT -> "Светлое"; Appearance.DARK -> "Тёмное" })
            }
        }
    }
    Panel {
        Text("Виджет", style = MaterialTheme.typography.titleLarge)
        ToggleRow("Показывать данные цикла", p.widgetCycle) { v -> change { it.copy(widgetCycle = v) } }
        Text("На рабочем столе доступны два виджета: Смены (2×2 / 4×2) и Будильник (2×2). Данные цикла скрыты по умолчанию.")
    }
    Panel {
        Text("Конфиденциальность", style = MaterialTheme.typography.titleLarge)
        Text("Все данные остаются на устройстве. Нет аккаунта, рекламы, сети и аналитики.")
        OutlinedButton(onClick = { clear = true }) { Text("Удалить историю цикла") }
    }
    if (clear) AlertDialog(onDismissRequest = { clear = false }, title = { Text("Удалить историю?") },
        text = { Text("Все отметки начала месячных будут удалены с устройства.") },
        confirmButton = { TextButton(onClick = { change { it.copy(cycleStarts = emptySet()) }; clear = false }) { Text("Удалить") } },
        dismissButton = { TextButton(onClick = { clear = false }) { Text("Отмена") } })
}

class RingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()
        setContent {
            val p by Store(this).plans.collectAsStateWithLifecycle(initialValue = Plan())
            UberTheme(p) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("✳", fontSize = 84.sp, color = MaterialTheme.colorScheme.primary)
                        Text(LocalTime.now().format(timeFmt), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                        Text("Пора вставать!", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(48.dp))
                        Button(onClick = { stopService(Intent(this@RingActivity, RingService::class.java)); finish() }, modifier = Modifier.fillMaxWidth().height(64.dp)) { Text("Выключить") }
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(onClick = { AlarmEngine.snooze(this@RingActivity); stopService(Intent(this@RingActivity, RingService::class.java)); finish() }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Ещё 5 минут") }
                    }
                }
            }
        }
    }
}
