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
                        UberWidget().updateAll(this@MainActivity)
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
    val color = when (p.palette) {
        Palette.DYNAMIC -> if (Build.VERSION.SDK_INT >= 31) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else if (dark) darkColorScheme() else expressiveLightColorScheme()
        Palette.EXPRESSIVE -> if (dark) darkColorScheme(
            primary = Color(0xFFD8B9FF), primaryContainer = Color(0xFF553681),
            secondary = Color(0xFFF0B7D0), secondaryContainer = Color(0xFF633A50),
            tertiary = Color(0xFFA8D8C8), tertiaryContainer = Color(0xFF254E43),
            surface = Color(0xFF17131D), background = Color(0xFF17131D)
        ) else expressiveLightColorScheme(
            primary = Color(0xFF684491), primaryContainer = Color(0xFFEBDDFF),
            secondary = Color(0xFF89516C), secondaryContainer = Color(0xFFFFD8E9),
            tertiary = Color(0xFF326759), tertiaryContainer = Color(0xFFBDEDDD),
            surface = Color(0xFFFCF7FF), background = Color(0xFFFCF7FF)
        )
        Palette.MONO -> if (dark) darkColorScheme(
            primary = Color(0xFFE0E0E0), onPrimary = Color(0xFF222222),
            primaryContainer = Color(0xFF414141), onPrimaryContainer = Color.White,
            secondary = Color(0xFFC9C9C9), secondaryContainer = Color(0xFF303030),
            onSecondaryContainer = Color.White, tertiary = Color(0xFFE0E0E0),
            tertiaryContainer = Color(0xFF505050), onTertiaryContainer = Color.White,
            background = Color(0xFF121212), surface = Color(0xFF171717),
            surfaceContainer = Color(0xFF252525), surfaceContainerHigh = Color(0xFF303030),
            surfaceContainerHighest = Color(0xFF383838), onSurface = Color.White,
            onSurfaceVariant = Color(0xFFBDBDBD), outline = Color(0xFF898989)
        ) else lightColorScheme(
            primary = Color(0xFF303030), onPrimary = Color.White,
            primaryContainer = Color(0xFFDEDEDE), onPrimaryContainer = Color.Black,
            secondary = Color(0xFF555555), secondaryContainer = Color(0xFFEAEAEA),
            onSecondaryContainer = Color.Black, tertiary = Color(0xFF505050),
            tertiaryContainer = Color(0xFFCFCFCF), onTertiaryContainer = Color.Black,
            background = Color(0xFFF9F9F9), surface = Color(0xFFF9F9F9),
            surfaceContainer = Color(0xFFEFEFEF), surfaceContainerHigh = Color(0xFFE5E5E5),
            surfaceContainerHighest = Color(0xFFDADADA), onSurface = Color.Black,
            onSurfaceVariant = Color(0xFF555555), outline = Color(0xFF888888)
        )
    }
    MaterialExpressiveTheme(colorScheme = color, content = content)
}

private typealias Change = ((Plan) -> Plan) -> Unit
private enum class Page(val label: String, val glyph: String) {
    TODAY("Сегодня","⌂"), SHIFTS("Смены","▦"), ALARMS("Будильник","◷"), CYCLE("Цикл","✿"), SETTINGS("Настройки","⚙")
}

@Composable
private fun PlannerScreen(p: Plan, change: Change) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var page by rememberSaveable { mutableStateOf(Page.TODAY) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    var exact by remember { mutableStateOf(AlarmEngine.allowed(context)) }
    val scope = rememberCoroutineScope()
    DisposableEffect(owner, p) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                today = LocalDate.now()
                exact = AlarmEngine.allowed(context)
                scope.launch { AlarmEngine.schedule(context, Store(context).read()) }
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
                    Page.ALARMS -> Alarms(p, exact, change)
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
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = color) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun Home(p: Plan, today: LocalDate, exact: Boolean, navigate: (Page) -> Unit) {
    val work = p.shift(today) == Shift.WORK
    val c = MaterialTheme.colorScheme
    val next = p.nextShift(today.plusDays(1), if (work) Shift.FREE else Shift.WORK)
    Panel(color = if (work) c.primaryContainer else c.tertiaryContainer) {
        Text("✳  ГРАФИК 2 / 2", style = MaterialTheme.typography.labelLarge)
        Text(if (work) "Рабочий\nдень" else "Твой\nвыходной", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
        Text(next?.let { (if (work) "Выходной " else "На работу ") + it.format(dateFmt) } ?: "Следующая смена не задана")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(7) { i ->
                val d = today.plusDays(i.toLong())
                val working = p.shift(d) == Shift.WORK
                Surface(Modifier.weight(1f), color = if (working) c.primary else c.surface,
                    shape = RoundedCornerShape(if (i == 0) 24.dp else 12.dp)) {
                    Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val ink = if (working) c.onPrimary else c.onSurface
                        Text(d.format(DateTimeFormatter.ofPattern("EE", ru)), color = ink, fontSize = 10.sp)
                        Text(d.dayOfMonth.toString(), color = ink, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        FilledTonalButton(onClick = { navigate(Page.SHIFTS) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть график") }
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
                                DayMark.FREE -> c.tertiaryContainer
                                DayMark.PERIOD -> c.secondary
                                DayMark.PREDICTION -> c.secondaryContainer
                                DayMark.OVULATION -> c.tertiary
                                DayMark.FERTILE -> c.tertiaryContainer
                                DayMark.NONE -> c.surfaceContainerHigh
                            }, label = "day"
                        )
                        val ink = when (m) {
                            DayMark.PERIOD -> c.onSecondary
                            DayMark.OVULATION -> c.onTertiary
                            else -> c.onSurface
                        }
                        Surface(onClick = { onSelect(d) }, modifier = Modifier.weight(1f).height(44.dp),
                            color = color, shape = if (d == selected || d == today) CircleShape else RoundedCornerShape(12.dp),
                            border = if (d == selected) BorderStroke(2.dp, c.primary) else null) {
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

@Composable
private fun Alarms(p: Plan, exact: Boolean, change: Change) {
    val context = LocalContext.current
    val notification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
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
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
        Panel { Text("Уведомления нужны для управления сигналом."); FilledTonalButton(onClick = { notification.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Разрешить уведомления") } }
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
        if (Build.VERSION.SDK_INT >= 34 && !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + context.packageName))) }) { Text("Разрешить полноэкранный сигнал") }
        }
        Text("Повтор сигнала — через 5 минут. Проверь будильник перед использованием.")
        OutlinedButton(onClick = { context.startForegroundService(Intent(context, RingService::class.java)) }) { Text("Проверить сигнал") }
    }
    editWork?.let { work ->
        val time = if (work) p.workAlarm else p.freeAlarm
        DisposableEffect(work) {
            val dialog = TimePickerDialog(context, { _, h, m ->
                change { if (work) it.copy(workAlarm = LocalTime.of(h,m)) else it.copy(freeAlarm = LocalTime.of(h,m)) }
                editWork = null
            }, time.hour, time.minute, true)
            dialog.setOnDismissListener { editWork = null }
            dialog.show()
            onDispose { dialog.setOnDismissListener(null); dialog.dismiss() }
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
        Text("Добавь UberGal через меню виджетов рабочего стола. Данные цикла скрыты по умолчанию.")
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
