package cz.skolnicek.app.ui.components

import cz.skolnicek.app.R

import android.graphics.Paint
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.skolnicek.app.data.model.Grades
import cz.skolnicek.app.data.model.TrendBucket
import kotlin.math.max

@Composable
fun GradeTrendChart(
    buckets: List<TrendBucket>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 156.dp,
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val noGrade = stringResource(R.string.bez_znamky)
    val description = stringResource(R.string.graf_vyvoje_znamek) + buckets.joinToString(", ") { bucket ->
        "${bucket.label} ${bucket.average?.let(Grades::formatAverage) ?: noGrade}"
    }

    Column(modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .padding(top = 6.dp)
                .semantics { contentDescription = description },
        ) {
            val topInset = 22.dp.toPx()
            val bottomInset = 6.dp.toPx()
            val plotHeight = size.height - topInset - bottomInset
            val slot = size.width / max(buckets.size, 1)
            val barWidth = slot * 0.52f
            val baseline = size.height - bottomInset
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = onSurfaceVariant.toArgb()
                textSize = 9.sp.toPx()
                textAlign = Paint.Align.CENTER
                fontFeatureSettings = "tnum"
            }

            drawLine(
                color = outlineVariant,
                start = Offset(0f, baseline),
                end = Offset(size.width, baseline),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = outlineVariant,
                start = Offset(0f, topInset + plotHeight * 0.5f),
                end = Offset(size.width, topInset + plotHeight * 0.5f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            )

            val points = mutableListOf<Offset>()
            buckets.forEachIndexed { index, bucket ->
                val centerX = slot * index + slot / 2f
                val average = bucket.average
                if (average == null) {
                    drawCircle(
                        color = outlineVariant,
                        radius = 2.5.dp.toPx(),
                        center = Offset(centerX, baseline - 3.dp.toPx()),
                    )
                } else {
                    val normalized = ((5.0 - average) / 4.0).coerceIn(0.0, 1.0).toFloat()
                    val barHeight = max(4.dp.toPx(), plotHeight * normalized)
                    val top = baseline - barHeight
                    drawRoundRect(
                        color = primaryContainer,
                        topLeft = Offset(centerX - barWidth / 2f, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(7.dp.toPx()),
                    )
                    drawCircle(color = primary, radius = 3.dp.toPx(), center = Offset(centerX, top))
                    points += Offset(centerX, top)
                    drawContext.canvas.nativeCanvas.drawText(
                        Grades.formatAverage(average),
                        centerX,
                        (top - 5.dp.toPx()).coerceAtLeast(10.dp.toPx()),
                        paint,
                    )
                }
            }
            if (points.size > 1) {
                for (index in 0 until points.lastIndex) {
                    drawLine(
                        color = primary,
                        start = points[index],
                        end = points[index + 1],
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            buckets.forEach { bucket ->
                Text(
                    bucket.label,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (buckets.all { it.average == null }) {
            Text(
                stringResource(R.string.v_tomto_obdobi_zatim_nejsou_znamky_graf_se_napln),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
