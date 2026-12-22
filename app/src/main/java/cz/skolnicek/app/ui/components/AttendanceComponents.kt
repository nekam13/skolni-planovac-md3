package cz.skolnicek.app.ui.components

import cz.skolnicek.app.R

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.AttendanceDay
import cz.skolnicek.app.data.model.AttendanceDayStatus
import cz.skolnicek.app.data.model.AttendanceEngine
import cz.skolnicek.app.data.model.AttendanceRecord
import cz.skolnicek.app.data.model.AttendanceStatus
import cz.skolnicek.app.data.model.AttendanceSummary
import cz.skolnicek.app.data.model.ScheduleEngine
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceSummaryBlock(
    summary: AttendanceSummary,
    modifier: Modifier = Modifier,
    showThreshold: Boolean = true,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AttendanceMetric(stringResource(R.string.oduceno), summary.totalLessons.toString(), Modifier.weight(1f))
            AttendanceMetric(stringResource(R.string.absence), summary.missed.toString(), Modifier.weight(1f))
            AttendanceMetric(stringResource(R.string.procenta), cz.skolnicek.app.data.model.Formatters.percent(summary.percent), Modifier.weight(1f))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Tag(stringResource(R.string.pozdni_1_s, summary.late))
            Tag(stringResource(R.string.brzky_1_s, summary.early))
            if (summary.planned > 0) Tag(stringResource(R.string.planovano_1_s, summary.planned))
            if (summary.excused > 0) {
                Tag(
                    stringResource(R.string.skolni_akce_nezapocteno_1_s, summary.excused),
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
        if (showThreshold && summary.overThreshold) {
            Text(
                stringResource(R.string.absence_prekrocila_zvoleny_prah_1_s, summary.thresholdPercent),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun AttendanceMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceHeatmap(
    state: AppState,
    subjectId: String? = null,
    today: LocalDate = LocalDate.now(),
    days: Int = 30,
    columns: Int = 5,
    cellSize: Dp = 48.dp,
    modifier: Modifier = Modifier,
) {
    val cells = remember(state.currentAttendance, state.schedule, state.exceptions, state.holidays, subjectId, today, days) {
        AttendanceEngine.lastDays(state, subjectId, today, days)
    }
    var selected by remember { mutableStateOf<AttendanceDay?>(null) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.poslednich_1_s_dni, days),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        cells.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { day ->
                    HeatmapCell(day = day, cellSize = cellSize, onClick = { selected = day })
                }
            }
        }
        AttendanceLegend()
        selected?.let { day ->
            Text(
                "${ScheduleEngine.formattedDate(day.date)} · ${stringResource(day.status.labelRes)}" +
                    if (day.lessons > 0) " · ${day.lessons} h" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HeatmapCell(day: AttendanceDay, cellSize: Dp, onClick: () -> Unit) {
    val statusLabel = stringResource(day.status.labelRes)
    val (container, content, icon) = when (day.status) {
        AttendanceDayStatus.OK -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Icons.Rounded.Check)
        AttendanceDayStatus.ABSENT -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, Icons.Rounded.EventBusy)
        AttendanceDayStatus.DEVIATION -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Rounded.Schedule)
        AttendanceDayStatus.PLANNED -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Rounded.Event)
        AttendanceDayStatus.SCHOOL_ACTION -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Rounded.Groups)
        AttendanceDayStatus.NO_SCHOOL -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Remove)
    }
    Surface(
        modifier = Modifier
            .size(cellSize)
            .semantics {
                contentDescription = "${ScheduleEngine.formattedDate(day.date)} · $statusLabel"
            }
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = container,
        contentColor = content,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                day.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelSmall.tabular(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttendanceLegend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LegendItem(Icons.Rounded.Check, stringResource(R.string.bez_absence))
        LegendItem(Icons.Rounded.Schedule, stringResource(R.string.pozdni_brzky))
        LegendItem(Icons.Rounded.EventBusy, stringResource(R.string.absence))
        LegendItem(Icons.Rounded.Event, stringResource(R.string.planovana))
        LegendItem(Icons.Rounded.Groups, stringResource(R.string.skolni_akce))
        LegendItem(Icons.Rounded.Remove, stringResource(R.string.bez_vyuky))
    }
}

@Composable
private fun LegendItem(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AttendanceCardFooter(
    record: AttendanceRecord?,
    onSelect: (AttendanceStatus?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AttendanceFooterButton(
            status = AttendanceStatus.LATE,
            record = record,
            onSelect = onSelect,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(topStart = 0.dp, topEnd = 10.dp, bottomEnd = 10.dp, bottomStart = 24.dp),
        )
        AttendanceFooterButton(
            status = AttendanceStatus.ABSENT,
            record = record,
            onSelect = onSelect,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomEnd = 10.dp, bottomStart = 10.dp),
        )
        AttendanceFooterButton(
            status = AttendanceStatus.EARLY,
            record = record,
            onSelect = onSelect,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(topStart = 10.dp, topEnd = 0.dp, bottomEnd = 24.dp, bottomStart = 10.dp),
        )
    }
}

@Composable
private fun AttendanceFooterButton(
    status: AttendanceStatus,
    record: AttendanceRecord?,
    onSelect: (AttendanceStatus?) -> Unit,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
) {
    val selected = record?.status == status
    val container by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        animationSpec = tween(220),
        label = "attendance-segment-container",
    )
    val content by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(220),
        label = "attendance-segment-content",
    )
    Surface(
        modifier = modifier
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.Button, onClick = {
                onSelect(if (selected) null else status)
            }),
        shape = shape,
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(status.icon(), contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = status.shortLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
                if (status != AttendanceStatus.ABSENT) {
                    Text(
                        text = stringResource(R.string.do_10_min),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}


@Composable
private fun AttendanceStatus.shortLabel(): String = when (this) {
    AttendanceStatus.PRESENT -> stringResource(R.string.pritomen)
    AttendanceStatus.LATE -> stringResource(R.string.pozdni)
    AttendanceStatus.ABSENT -> stringResource(R.string.absence)
    AttendanceStatus.EARLY -> stringResource(R.string.brzky)
}

private fun AttendanceStatus.icon(): ImageVector = when (this) {
    AttendanceStatus.PRESENT -> Icons.Rounded.Check
    AttendanceStatus.LATE -> Icons.Rounded.Schedule
    AttendanceStatus.ABSENT -> Icons.Rounded.EventBusy
    AttendanceStatus.EARLY -> Icons.AutoMirrored.Rounded.ExitToApp
}
