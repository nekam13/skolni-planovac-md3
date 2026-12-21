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
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import cz.skolnicek.app.MainActivity
import cz.skolnicek.app.data.model.CompactKind
import cz.skolnicek.app.data.model.CompactWidgetContent
import cz.skolnicek.app.data.model.WidgetContentBuilder
import java.time.LocalDateTime

class CompactWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = LocalDateTime.now()
        val cached = WidgetSnapshot.compact(context)
        val fresh = WidgetRefresher.compact(context, now)
        provideContent {
            GlanceTheme {
                CompactBody(fresh ?: cached ?: WidgetContentBuilder.compactFallback(now, context))
            }
        }
        // update() uvnitř provideGlance spouští celý widget znovu a Glance tím pádem
        // nikdy nedokončí první vykreslení. Snapshot stačí uložit, obnovu řeší plánovač.
        if (fresh != null && fresh != cached) {
            WidgetSnapshot.write(
                context,
                WidgetSnapshot.day(context) ?: WidgetContentBuilder.dayFallback(now.toLocalDate(), context),
                fresh,
            )
        }
    }
}

class CompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CompactWidget()
}

@Composable
private fun CompactBody(content: CompactWidgetContent) {
    val accent = when (content.kind) {
        CompactKind.CURRENT -> GlanceTheme.colors.primary
        CompactKind.NEXT -> GlanceTheme.colors.secondary
        CompactKind.HOLIDAY, CompactKind.WEEKEND -> GlanceTheme.colors.tertiary
        CompactKind.NEXT_DAY, CompactKind.EMPTY -> GlanceTheme.colors.outline
    }
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
        horizontalAlignment = Alignment.Horizontal.Start,
    ) {
        Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
            Box(
                GlanceModifier
                    .width(6.dp)
                    .height(36.dp)
                    .background(accent)
                    .cornerRadius(3.dp),
            ) {}
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(
                    content.eyebrow,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Text(
                    content.title,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
            Text(
                content.time,
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                ),
                maxLines = 1,
            )
        }
        if (content.detail.isNotBlank()) {
            Text(
                content.detail,
                modifier = GlanceModifier.padding(top = 8.dp),
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                ),
                maxLines = 1,
            )
        }
        content.notices.take(2).forEach { notice ->
            Text(
                notice,
                modifier = GlanceModifier.padding(top = 3.dp),
                style = TextStyle(
                    color = GlanceTheme.colors.secondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.defaultWeight())
        Text(
            LocalContext.current.getString(cz.skolnicek.app.R.string.widget_otevrit),
            modifier = GlanceModifier.padding(top = 6.dp),
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}
