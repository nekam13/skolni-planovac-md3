package cz.skolnicek.app.ui.components

import cz.skolnicek.app.R

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.AttendanceRecord
import cz.skolnicek.app.data.model.AttendanceStatus
import cz.skolnicek.app.data.model.Exam
import cz.skolnicek.app.data.model.Homework
import cz.skolnicek.app.data.model.LessonGroup
import cz.skolnicek.app.data.model.Subject
import cz.skolnicek.app.data.model.SubjectColors
import cz.skolnicek.app.ui.theme.isDarkSurface

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonCard(
    group: LessonGroup,
    subject: Subject,
    exams: List<Exam>,
    dragState: DragDropState,
    homework: List<Homework> = emptyList(),
    attendance: AttendanceRecord? = null,
    onAttendance: ((AttendanceStatus?) -> Unit)? = null,
    current: Boolean = false,
    onClick: () -> Unit,
) {
    val lesson = group.lesson
    val palette = SubjectColors.paletteFor(subject.name)
    val dark = isDarkSurface()
    val container = if (lesson.excused) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        Color(if (dark) palette.darkContainer else palette.lightContainer)
    }
    val content = if (lesson.excused) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        Color(if (dark) palette.darkContent else palette.lightContent)
    }
    val key = "lesson:${lesson.sourceId}"
    val hovered = dragState.hoverKey == key

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (current) {
                    Modifier
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(28.dp))
                        .padding(2.dp)
                } else {
                    Modifier
                },
            ),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .dropTarget(dragState, key)
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (hovered) MaterialTheme.colorScheme.primaryContainer else container,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.widthIn(min = 48.dp)) {
                        Text(
                            lesson.start,
                            style = MaterialTheme.typography.titleSmall,
                            color = content,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            group.end,
                            style = MaterialTheme.typography.labelSmall,
                            color = content.copy(alpha = 0.9f),
                        )
                    }
                    SubjectMark(subject)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                subject.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = content,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (group.combined) {
                                Tag(stringResource(R.string.dvojhodinovka), container = MaterialTheme.colorScheme.secondaryContainer)
                            }
                        }
                        val slotText = if (lesson.slot == 0) "H0" else "H${lesson.slot}"
                        Text(
                            text = "${lesson.teacher.ifBlank { stringResource(R.string.ucitel_neni_zadan) }} · " +
                                if (group.combined) "$slotText–H${group.secondSlot}" else slotText,
                            style = MaterialTheme.typography.bodySmall,
                            color = content.copy(alpha = 0.9f),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            if (current) {
                                Tag(
                                    stringResource(R.string.prave_probiha),
                                    container = MaterialTheme.colorScheme.primary,
                                    content = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                            if (lesson.dropped) {
                                Tag(
                                    stringResource(R.string.odpada),
                                    container = MaterialTheme.colorScheme.errorContainer,
                                    content = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            if (lesson.changed && !lesson.dropped) Tag(stringResource(R.string.zmena))
                            if (lesson.note.isNotBlank()) {
                                Tag(
                                    lesson.note,
                                    container = MaterialTheme.colorScheme.tertiaryContainer,
                                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            if (lesson.excused) {
                                Tag(
                                    lesson.schoolActionName.ifBlank { stringResource(R.string.skolni_akce) },
                                    container = MaterialTheme.colorScheme.tertiary,
                                    content = MaterialTheme.colorScheme.onTertiary,
                                )
                            }
                            Text(
                                lesson.room.ifBlank { stringResource(R.string.bez_mistnosti_2) },
                                style = MaterialTheme.typography.labelSmall,
                                color = content.copy(alpha = 0.9f),
                            )
                        }
                        exams.forEach { exam ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.EditNote,
                                    contentDescription = null,
                                    tint = content,
                                    modifier = Modifier.width(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    exam.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = content,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        homework.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Assignment,
                                    contentDescription = null,
                                    tint = content,
                                    modifier = Modifier.width(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (item.done) stringResource(R.string.ukol_splnen_1_s, item.title) else stringResource(R.string.du_1_s, item.title),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = content,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    DragHandle(
                        state = dragState,
                        item = DragItem(DragKind.LESSON, lesson.sourceId, subject.name),
                    )
                }
                AnimatedVisibility(
                    visible = onAttendance != null,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                ) {
                    AttendanceCardFooter(
                        record = attendance,
                        onSelect = onAttendance ?: {},
                    )
                }
            }
        }
    }
}
