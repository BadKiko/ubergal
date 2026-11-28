package ru.badkiko.ubergal

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.material3.ColorProviders
import androidx.glance.layout.*
import androidx.glance.text.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.flow.first

private val locale = Locale.forLanguageTag("ru")
private val shortDate = DateTimeFormatter.ofPattern("d MMM", locale)
private val weekday = DateTimeFormatter.ofPattern("EE", locale)
private val clock = DateTimeFormatter.ofPattern("HH:mm")

class UberWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UberWidget()
}
class AlarmWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AlarmWidget()
}
suspend fun refreshWidgets(context: Context) {
    UberWidget().updateAll(context)
    AlarmWidget().updateAll(context)
}
class UberWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val flow = Store(context).plans
        val initial = flow.first()
        provideContent {
            val p by flow.collectAsState(initial)
            WidgetTheme(p) { ShiftWidgetBody(p) }
        }
    }
}
class AlarmWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val flow = Store(context).plans
        val initial = flow.first()
        provideContent {
            val p by flow.collectAsState(initial)
            WidgetTheme(p) { AlarmWidgetBody(p) }
        }
    }
}
@Composable
private fun WidgetTheme(p: Plan, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val light = plannerColors(context, p.palette, p.appearance == Appearance.DARK)
    val dark = plannerColors(context, p.palette, p.appearance != Appearance.LIGHT)
    GlanceTheme(colors = ColorProviders(light = light, dark = dark), content = content)
}
@Composable
private fun widgetRoot(page: String): GlanceModifier {
    val c = GlanceTheme.colors
    return GlanceModifier.fillMaxSize().appWidgetBackground().background(c.widgetBackground)
        .cornerRadius(28.dp).padding(10.dp)
        .clickable(actionStartActivity(Intent(LocalContext.current, MainActivity::class.java).putExtra("page", page)))
}
@Composable
private fun ShiftWidgetBody(p: Plan) {
    val today = LocalDate.now()
    val work = p.shift(today) == Shift.WORK
    val c = GlanceTheme.colors
    val wide = LocalSize.current.width >= 220.dp
    val tall = LocalSize.current.height >= 145.dp
    val next = if (AlarmEngine.allowed(LocalContext.current)) p.nextAlarm() else null
    if (wide) {
        Row(widgetRoot("SHIFTS"), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight().fillMaxHeight().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DateFlower(today, work, 54)
                    Spacer(GlanceModifier.width(6.dp))
                    Column {
                        Text(today.format(shortDate), style = TextStyle(color = c.onSurfaceVariant, fontSize = 11.sp))
                        Text(if(work) "Смена" else "Выходной", style = TextStyle(color = c.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                }
                if (tall) {
                    Spacer(GlanceModifier.height(8.dp))
                    Text(if(next != null) "◷ " + next.format(clock) + " · " + next.toLocalDate().format(shortDate) else "◷ Не задан", style = TextStyle(color = c.onSurfaceVariant, fontSize = 11.sp), maxLines = 1)
                    if(p.widgetCycle) Text(p.predictedStart(today)?.let { "Цикл ≈ " + it.format(shortDate) } ?: "Цикл не задан", style = TextStyle(color = c.onSurfaceVariant, fontSize = 11.sp), maxLines = 1)
                }
            }
            Column(GlanceModifier.width(if(LocalSize.current.width >= 285.dp) 108.dp else 82.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(2) { row ->
                    if(row > 0) Spacer(GlanceModifier.height(4.dp))
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        DayCoin(p, today.plusDays((row * 2 + 1).toLong()), GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(4.dp))
                        DayCoin(p, today.plusDays((row * 2 + 2).toLong()), GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    } else {
        Column(widgetRoot("SHIFTS"), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DateFlower(today, work, if(tall) 58 else 42)
                Spacer(GlanceModifier.width(5.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text(if(work) "Смена" else "Отдых", style = TextStyle(color = c.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text(today.format(shortDate), style = TextStyle(color = c.onSurfaceVariant, fontSize = 10.sp))
                }
            }
            Spacer(GlanceModifier.height(6.dp))
            Row(GlanceModifier.fillMaxWidth()) {
                repeat(3) { n ->
                    if(n > 0) Spacer(GlanceModifier.width(3.dp))
                    DayCoin(p, today.plusDays(n + 1L), GlanceModifier.defaultWeight())
                }
            }
            if(tall) {
                Spacer(GlanceModifier.height(4.dp))
                Text(next?.let { "◷ " + it.format(clock) } ?: "◷ Не задан", style = TextStyle(color = c.onSurfaceVariant, fontSize = 11.sp))
                if(p.widgetCycle) Text(p.predictedStart(today)?.let { "Цикл ≈ " + it.format(shortDate) } ?: "Цикл не задан", style = TextStyle(color = c.onSurfaceVariant, fontSize = 10.sp), maxLines = 1)
            }
        }
    }
}
@Composable
private fun DateFlower(date: LocalDate, work: Boolean, size: Int) {
    val c = GlanceTheme.colors
    Box(GlanceModifier.size(size.dp).background(ImageProvider(R.drawable.widget_flower), colorFilter = ColorFilter.tint(if(work) c.primary else c.secondary)), contentAlignment = Alignment.Center) {
        Text(date.dayOfMonth.toString(), style = TextStyle(color = if(work) c.onPrimary else c.onSecondary, fontSize = (size * .43f).sp, fontWeight = FontWeight.Bold))
    }
}
@Composable
private fun DayCoin(p: Plan, date: LocalDate, modifier: GlanceModifier) {
    val c = GlanceTheme.colors
    val work = p.shift(date) == Shift.WORK
    val fill = if(work) c.primaryContainer else c.secondaryContainer
    val ink = if(work) c.onPrimaryContainer else c.onSecondaryContainer
    Box(modifier.height(36.dp).background(ImageProvider(if(work) R.drawable.widget_squircle else R.drawable.widget_circle), colorFilter = ColorFilter.tint(fill)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
            Text(date.dayOfMonth.toString(), style = TextStyle(color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(if(work) "Р" else "В", style = TextStyle(color = ink, fontSize = 9.sp), maxLines = 1)
        }
    }
}
@Composable
private fun AlarmWidgetBody(p: Plan) {
    val c = GlanceTheme.colors
    val next = if(AlarmEngine.allowed(LocalContext.current)) p.nextAlarm() else null
    val tall = LocalSize.current.height >= 130.dp
    Column(widgetRoot("ALARMS"), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.fillMaxWidth().height(if(tall) 72.dp else 52.dp).background(ImageProvider(R.drawable.widget_squircle), colorFilter = ColorFilter.tint(c.primaryContainer)), contentAlignment = Alignment.Center) {
            Text(next?.format(clock) ?: "—:—", style = TextStyle(color = c.onPrimaryContainer, fontSize = if(tall) 33.sp else 26.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(GlanceModifier.height(4.dp))
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(if(tall) 38.dp else 28.dp).background(ImageProvider(R.drawable.widget_flower), colorFilter = ColorFilter.tint(c.secondary)), contentAlignment = Alignment.Center) {
                Text("◷", style = TextStyle(color = c.onSecondary, fontSize = 19.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(GlanceModifier.width(5.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(if(next != null) next.toLocalDate().format(shortDate) else "Не задан", style = TextStyle(color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 12.sp), maxLines = 1)
                if(tall) Text(if(next != null && p.shift(next.toLocalDate()) == Shift.WORK) "Рабочий день" else if(next != null) "Выходной" else "Будильник", style = TextStyle(color = c.onSurfaceVariant, fontSize = 10.sp), maxLines = 1)
            }
        }
    }
}
