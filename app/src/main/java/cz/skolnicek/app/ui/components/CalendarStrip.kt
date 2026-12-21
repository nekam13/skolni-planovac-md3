package cz.skolnicek.app.ui.components

import cz.skolnicek.app.R

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.ScheduleEngine
import java.time.LocalDate

@Composable
fun CalendarStrip(
    weekStart: LocalDate,
    selectedDate: LocalDate,
    dragState: DragDropState,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onToday: () -> Unit,
) {
    val dates = ScheduleEngine.weekDates(weekStart)
    val today = LocalDate.now()
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    ScheduleEngine.monthYear(weekStart.plusDays(3)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(R.string.tyden_1_s_2_s, weekStart.dayOfMonth, weekStart.plusDays(6).dayOfMonth),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onPreviousWeek) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = stringResource(R.string.predchozi_tyden))
            }
            TextButton(onClick = onToday) { Text(stringResource(R.string.dnes)) }
            IconButton(onClick = onNextWeek) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = stringResource(R.string.dalsi_tyden))
            }
        }
        Spacer(Modifier.height(10.dp))
        val selectedLabel = stringResource(R.string.vybrany)
        val todaySelectedLabel = stringResource(R.string.dnes_vybrany)
        val todayLabel = stringResource(R.string.dnes)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dates.forEach { date ->
                val key = "date:$date"
                DayCell(
                    date = date,
                    selected = date == selectedDate,
                    today = date == today,
                    hovered = dragState.hoverKey == key,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(key)
                        .dropTarget(dragState, key)
                        .semantics {
                            this.selected = date == selectedDate
                            stateDescription = when {
                                date == selectedDate && date == today -> todaySelectedLabel
                                date == selectedDate -> selectedLabel
                                date == today -> todayLabel
                                else -> ""
                            }
                            contentDescription = ScheduleEngine.formattedDate(date)
                        }
                        .clickable { onSelectDate(date) },
                )
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    selected: Boolean,
    today: Boolean,
    hovered: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetContainer = when {
        hovered -> MaterialTheme.colorScheme.tertiaryContainer
        selected -> MaterialTheme.colorScheme.primary
        today -> MaterialTheme.colorScheme.secondaryContainer
        else -> Color.Transparent
    }
    val container by animateColorAsState(targetContainer, tween(260), label = "day-container")
    val content by animateColorAsState(
        when {
            selected -> MaterialTheme.colorScheme.onPrimary
            today -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        tween(220),
        label = "day-content",
    )
    val scale by animateFloatAsState(if (selected) 1.03f else 1f, tween(260), label = "day-scale")
    val shape = if (selected) expressiveShape(date.dayOfMonth) else RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .heightIn(min = 60.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(container, shape)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = ScheduleEngine.shortDay(date.dayOfWeek.value),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) content else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected || today) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            color = if (!selected && !today && date.dayOfWeek.value >= 6) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                content
            },
        )
    }
}
