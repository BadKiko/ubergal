package ru.badkiko.ubergal

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.color.ColorProvider
import androidx.glance.layout.*
import androidx.glance.material3.ColorProviders
import androidx.glance.text.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class UberWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UberWidget()
}
class UberWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val plan = Store(context).read()
        provideContent {
            GlanceTheme {
                WidgetBody(plan)
            }
        }
    }
}
@Composable
private fun WidgetBody(p: Plan) {
    val today = LocalDate.now()
    val colors = GlanceTheme.colors
    val fmt = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.forLanguageTag("ru"))
    Column(
        modifier = GlanceModifier.fillMaxSize().appWidgetBackground().background(colors.surface)
            .cornerRadius(28.dp).padding(14.dp).clickable(actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(today.format(fmt), style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp))
        Text(if (p.shift(today) == Shift.WORK) "Рабочий день" else "Выходной", style = TextStyle(color = colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold))
        Spacer(GlanceModifier.height(8.dp))
        Row(GlanceModifier.fillMaxWidth()) {
            repeat(4) { n ->
                val date = today.plusDays(n.toLong())
                val working = p.shift(date) == Shift.WORK
                Box(GlanceModifier.defaultWeight().height(38.dp).padding(2.dp).background(if (working) colors.primaryContainer else colors.secondaryContainer).cornerRadius(if (n == 0) 18.dp else 10.dp), contentAlignment = Alignment.Center) {
                    Text(date.dayOfMonth.toString() + if (working) " Р" else " В", style = TextStyle(color = if (working) colors.onPrimaryContainer else colors.onSecondaryContainer, fontSize = 12.sp))
                }
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        val next = if (AlarmEngine.allowed(androidx.glance.LocalContext.current)) p.nextAlarm() else null
        Text(next?.format(DateTimeFormatter.ofPattern("'Будильник' HH:mm · dd.MM")) ?: "Будильник не задан", style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp))
        if (p.widgetCycle) {
            val start = p.predictedStart(today)
            Text(start?.format(DateTimeFormatter.ofPattern("'Цикл ≈' dd.MM")) ?: "Цикл не настроен", style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp))
        }
    }
}
