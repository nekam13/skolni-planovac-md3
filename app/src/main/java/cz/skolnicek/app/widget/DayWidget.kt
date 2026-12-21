package cz.skolnicek.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import cz.skolnicek.app.MainActivity
import cz.skolnicek.app.data.model.DayWidgetContent
import cz.skolnicek.app.data.model.WidgetActivityRow
import cz.skolnicek.app.data.model.WidgetContentBuilder
import cz.skolnicek.app.util.Plurals
import cz.skolnicek.app.data.model.WidgetLessonRow
import java.time.LocalDate
import java.time.LocalDateTime

class DayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now()
        val cached = WidgetSnapshot.day(context)?.takeIf { it.date == today }
        val fresh = WidgetRefresher.day(context, today)
        provideContent {
            GlanceTheme {
                DayBody(fresh ?: cached ?: WidgetContentBuilder.dayFallback(today, context))
            }
        }
        if (fresh != null && fresh != cached) {
            WidgetSnapshot.write(
                context,
                fresh,
                WidgetSnapshot.compact(context)
                    ?: WidgetContentBuilder.compactFallback(LocalDateTime.now(), context),
            )
        }
    }
}

class DayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DayWidget()
}

@Composable
private fun DayBody(content: DayWidgetContent) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Text(
                    content.label,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Text(
                    when {
                        content.lessonCount > 0 -> "${content.lessonCount} ${Plurals.lessons(LocalContext.current, content.lessonCount)}"
                        content.holidayName != null -> LocalContext.current.getString(cz.skolnicek.app.R.string.volno_kratce)
                        content.emptyTitle != null -> content.emptyTitle
                        else -> LocalContext.current.getString(cz.skolnicek.app.R.string.bez_vyuky)
                    },
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }
            Text(
                "Dnes",
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }

        LazyColumn(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .padding(top = 8.dp),
        ) {
            if (content.holidayName != null) {
                item {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(GlanceTheme.colors.tertiaryContainer)
                            .cornerRadius(16.dp)
                            .padding(10.dp),
                    ) {
                        Text(
                            "Volno",
                            style = TextStyle(
                                color = GlanceTheme.colors.onTertiaryContainer,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            content.holidayName,
                            style = TextStyle(
                                color = GlanceTheme.colors.onTertiaryContainer,
                                fontSize = 14.sp,
                            ),
                        )
                        content.nextSchoolDetail?.takeIf { it.isNotBlank() }?.let { detail ->
                            Text(
                                detail,
                                modifier = GlanceModifier.padding(top = 4.dp),
                                style = TextStyle(
                                    color = GlanceTheme.colors.onTertiaryContainer,
                                    fontSize = 11.sp,
                                ),
                                maxLines = 2,
                            )
                        }
                    }
                }
            } else if (content.lessons.isEmpty()) {
                item {
                    Column {
                        Text(
                            content.emptyTitle ?: LocalContext.current.getString(cz.skolnicek.app.R.string.widget_dnes_zadne_vyucovani),
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        content.nextSchoolDetail?.takeIf { it.isNotBlank() }?.let { detail ->
                            Text(
                                detail,
                                modifier = GlanceModifier.padding(top = 3.dp),
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                ),
                                maxLines = 2,
                            )
                        }
                    }
                }
            }

            if (content.lessons.isNotEmpty()) {
                items(content.lessons.size) { index ->
                    LessonRow(content.lessons[index])
                }
            }

            if (content.activities.isNotEmpty()) {
                item {
                    Text(
                        LocalContext.current.getString(cz.skolnicek.app.R.string.widget_krouzky),
                        modifier = GlanceModifier.padding(top = 8.dp, bottom = 4.dp),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                items(content.activities.size) { index ->
                    ActivityRow(content.activities[index])
                }
            }

            content.extra.take(3).forEach { extra ->
                item {
                    Text(
                        extra,
                        modifier = GlanceModifier.padding(top = 3.dp),
                        style = TextStyle(
                            color = GlanceTheme.colors.secondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }

            item {
                Text(
                    LocalContext.current.getString(cz.skolnicek.app.R.string.widget_otevrit),
                    modifier = GlanceModifier.padding(top = 8.dp),
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun LessonRow(row: WidgetLessonRow) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Vertical.Top,
    ) {
        Column(GlanceModifier.width(50.dp)) {
            Text(
                row.start,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                ),
                maxLines = 1,
            )
            Text(
                row.end,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                ),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.width(8.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                row.subject,
                style = TextStyle(
                    color = if (row.dropped) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (row.dropped) TextDecoration.LineThrough else TextDecoration.None,
                ),
                maxLines = 1,
            )
            if (row.detail.isNotBlank()) {
                Text(
                    row.detail,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 10.sp,
                    ),
                    maxLines = 1,
                )
            }
            if (row.changed && !row.dropped) {
                Text(
                    LocalContext.current.getString(cz.skolnicek.app.R.string.widget_zmena),
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
            row.notices.take(2).forEach { notice ->
                Text(
                    notice,
                    style = TextStyle(
                        color = GlanceTheme.colors.secondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ActivityRow(row: WidgetActivityRow) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(12.dp)
            .padding(8.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            "${row.start}–${row.end}",
            style = TextStyle(
                color = GlanceTheme.colors.onSecondaryContainer,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
            ),
            maxLines = 1,
        )
        Spacer(GlanceModifier.width(8.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                row.name,
                style = TextStyle(
                    color = GlanceTheme.colors.onSecondaryContainer,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (row.place.isNotBlank()) {
                Text(
                    row.place,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSecondaryContainer,
                        fontSize = 10.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
