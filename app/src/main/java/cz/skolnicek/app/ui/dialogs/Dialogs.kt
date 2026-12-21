@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package cz.skolnicek.app.ui.dialogs

import cz.skolnicek.app.ui.slotLabelText
import cz.skolnicek.app.R

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.Activity
import cz.skolnicek.app.data.model.ActivityIcon
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.Bell
import cz.skolnicek.app.data.model.DemoData
import cz.skolnicek.app.data.model.Exam
import cz.skolnicek.app.data.model.Grade
import cz.skolnicek.app.data.model.Grades
import cz.skolnicek.app.data.model.Holiday
import cz.skolnicek.app.data.model.Homework
import cz.skolnicek.app.data.model.Lesson
import cz.skolnicek.app.data.model.LessonChange
import cz.skolnicek.app.data.model.ResolvedLesson
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.model.SuggestionEngine
import cz.skolnicek.app.data.model.Subject
import cz.skolnicek.app.data.model.SubjectColors
import cz.skolnicek.app.ui.components.DateField
import cz.skolnicek.app.ui.components.DragDropState
import cz.skolnicek.app.ui.components.DragHandle
import cz.skolnicek.app.ui.components.DragItem
import cz.skolnicek.app.ui.components.DragKind
import cz.skolnicek.app.ui.components.DropdownField
import cz.skolnicek.app.ui.components.SmartSuggestionField
import cz.skolnicek.app.ui.components.TimeField
import cz.skolnicek.app.ui.components.vector
import cz.skolnicek.app.ui.components.dropTarget
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun LessonEditorSheet(
    lesson: ResolvedLesson?,
    date: LocalDate,
    subjects: List<Subject>,
    bells: List<Bell>,
    state: AppState,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (LessonChange) -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var subjectId by remember { mutableStateOf(lesson?.subjectId ?: subjects.firstOrNull()?.id.orEmpty()) }
    var slot by remember { mutableStateOf(lesson?.slot ?: 1) }
    var start by remember { mutableStateOf(lesson?.start ?: bellFor(bells, 1)?.start ?: "08:00") }
    var end by remember { mutableStateOf(lesson?.end ?: bellFor(bells, 1)?.end ?: "08:45") }
    var teacher by remember { mutableStateOf(lesson?.teacher.orEmpty()) }
    var room by remember { mutableStateOf(lesson?.room.orEmpty()) }
    var note by remember { mutableStateOf(lesson?.note.orEmpty()) }
    var dropped by remember { mutableStateOf(lesson?.dropped ?: false) }
    val teacherSuggestions = remember(state, subjectId) { SuggestionEngine.teachers(state, subjectId) }
    val roomSuggestions = remember(state, subjectId) { SuggestionEngine.rooms(state, subjectId) }
    val valid = subjectId.isNotBlank() && start.isNotBlank() && end.isNotBlank() && start < end

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        scrimColor = BottomSheetDefaults.ScrimColor,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (isNew) stringResource(R.string.mimoradna_hodina) else stringResource(R.string.uprava_hodiny_jen_tento_den),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.t_1_s_vychozi_rozvrh_zustane_beze_zmeny, ScheduleEngine.formattedDate(date)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (lesson != null) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (lesson.dropped) {
                                Text(stringResource(R.string.odpada), style = MaterialTheme.typography.labelMedium)
                            } else if (lesson.note.isNotBlank()) {
                                Text(stringResource(R.string.praktikum_suplovani), style = MaterialTheme.typography.labelMedium)
                            } else if (lesson.changed) {
                                Text(stringResource(R.string.suplovani), style = MaterialTheme.typography.labelMedium)
                            } else {
                                Text(stringResource(R.string.pravidelna_hodina), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Text(
                            "${subjects.firstOrNull { it.id == lesson.subjectId }?.name ?: stringResource(R.string.predmet)} · ${lesson.start}–${lesson.end}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "${lesson.room.ifBlank { stringResource(R.string.bez_mistnosti) }} · " +
                                lesson.teacher.ifBlank { stringResource(R.string.ucitel_neni_zadan_maly) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            DropdownField(
                label = stringResource(R.string.predmet),
                selected = subjectId,
                options = subjects.map { it.id to "${it.name} (${it.abbr})" },
                onSelect = { subjectId = it },
            )
            DropdownField(
                label = stringResource(R.string.hodina),
                selected = slot,
                options = (0..9).map { it to slotLabelText(it) },
                onSelect = { newSlot ->
                    slot = newSlot
                    bellFor(bells, newSlot)?.let {
                        start = it.start
                        end = it.end
                    }
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeField(stringResource(R.string.zacatek), start, { start = it }, Modifier.weight(1f))
                TimeField("Konec", end, { end = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SmartSuggestionField(
                    label = stringResource(R.string.ucitel),
                    value = teacher,
                    onValueChange = { teacher = it },
                    suggestions = teacherSuggestions,
                    modifier = Modifier.weight(1f),
                )
                SmartSuggestionField(
                    label = stringResource(R.string.mistnost),
                    value = room,
                    onValueChange = { room = it },
                    suggestions = roomSuggestions,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                label = { Text(stringResource(R.string.poznamka_napr_praktikum)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!isNew) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = dropped, onCheckedChange = { dropped = it })
                    Text(stringResource(R.string.tato_hodina_odpada), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!valid) {
                Text(
                    stringResource(R.string.zkontroluj_cas_zacatek_musi_byt_pred_koncem),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Button(
                onClick = {
                    onSave(
                        LessonChange(
                            id = if (isNew) UUID.randomUUID().toString() else lesson?.id,
                            sourceId = if (isNew || lesson?.extra == true) null else lesson?.sourceId,
                            extra = isNew || lesson?.extra == true,
                            subjectId = subjectId,
                            slot = slot,
                            teacher = teacher.trim(),
                            room = room.trim(),
                            start = start,
                            end = end,
                            note = note.trim(),
                            dropped = dropped,
                        ),
                    )
                },
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (isNew) stringResource(R.string.pridat_hodinu) else stringResource(R.string.ulozit_zmenu))
            }
            if (!isNew && lesson != null) {
                if (lesson.extra) {
                    OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.smazat_mimoradnou_hodinu))
                    }
                } else {
                    OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.vratit_vychozi_stav))
                    }
                }
            }
        }
    }
}

@Composable
fun ExamDialog(
    exam: Exam?,
    defaultDate: LocalDate,
    subjects: List<Subject>,
    state: AppState? = null,
    onDismiss: () -> Unit,
    onSave: (Exam) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var title by remember { mutableStateOf(exam?.title.orEmpty()) }
    var date by remember { mutableStateOf(exam?.date ?: defaultDate.toString()) }
    var subjectId by remember { mutableStateOf(exam?.subjectId ?: subjects.firstOrNull()?.id.orEmpty()) }
    var description by remember { mutableStateOf(exam?.description.orEmpty()) }
    var lessonId by remember { mutableStateOf(exam?.lessonId) }
    val parsedDate = ScheduleEngine.parseDate(date)
    val choices = remember(state, date, subjectId) {
        if (state == null) emptyList() else {
            parsedDate?.let { ScheduleEngine.lessonChoices(state, it, subjectId) }.orEmpty()
        }
    }
    LaunchedEffect(date, subjectId, choices) {
        if (state != null && (lessonId == null || choices.none { it.lessonId == lessonId })) {
            lessonId = choices.firstOrNull()?.lessonId
        }
    }
    val valid = title.isNotBlank() && subjectId.isNotBlank() && date.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (exam == null) stringResource(R.string.nova_pisemka) else stringResource(R.string.upravit_pisemku)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text(stringResource(R.string.nazev_pisemky)) },
                    placeholder = { Text(stringResource(R.string.napriklad_ctvrtletni_prace)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                DateField("Datum", date, { date = it })
                DropdownField(
                    label = stringResource(R.string.predmet),
                    selected = subjectId,
                    options = subjects.map { it.id to "${it.name} (${it.abbr})" },
                    onSelect = { subjectId = it },
                )
                if (state != null && choices.isNotEmpty()) {
                    DropdownField(
                        label = stringResource(R.string.hodina_ve_ktere_se_pise),
                        selected = lessonId,
                        options = choices.map { it.lessonId to it.label },
                        onSelect = { lessonId = it },
                    )
                    if (choices.size > 1) {
                        Text(
                            stringResource(R.string.predmet_ma_v_tento_den_vice_hodin_vyber_konkretn),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else if (state != null) {
                    Text(
                        stringResource(R.string.predmet_v_tento_den_nema_hodinu_pisemka_zustane),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1000) },
                    label = { Text(stringResource(R.string.popis_nebo_poznamka)) },
                    placeholder = { Text("Co si zopakovat?") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        Exam(
                            id = exam?.id ?: UUID.randomUUID().toString(),
                            title = title.trim(),
                            description = description.trim(),
                            subjectId = subjectId,
                            date = date,
                            lessonId = lessonId,
                            gradeId = exam?.gradeId,
                            periodId = exam?.periodId.orEmpty(),
                        ),
                    )
                },
            ) { Text(if (exam == null) stringResource(R.string.naplanovat) else stringResource(R.string.ulozit_zmeny)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Smazat", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) }
            }
        },
    )
}

@Composable
fun HomeworkDialog(
    homework: Homework?,
    defaultDate: LocalDate,
    subjects: List<Subject>,
    state: AppState,
    onDismiss: () -> Unit,
    onSave: (Homework) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var title by remember { mutableStateOf(homework?.title.orEmpty()) }
    var date by remember { mutableStateOf(homework?.date ?: defaultDate.toString()) }
    var subjectId by remember { mutableStateOf(homework?.subjectId ?: subjects.firstOrNull()?.id.orEmpty()) }
    var description by remember { mutableStateOf(homework?.description.orEmpty()) }
    var done by remember { mutableStateOf(homework?.done ?: false) }
    var lessonId by remember { mutableStateOf(homework?.lessonId) }
    val parsedDate = ScheduleEngine.parseDate(date)
    val choices = remember(state, date, subjectId) {
        parsedDate?.let { ScheduleEngine.lessonChoices(state, it, subjectId) }.orEmpty()
    }
    LaunchedEffect(date, subjectId, choices) {
        if (lessonId == null || choices.none { it.lessonId == lessonId }) {
            lessonId = choices.firstOrNull()?.lessonId
        }
    }
    val valid = title.isNotBlank() && subjectId.isNotBlank() && date.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (homework == null) stringResource(R.string.novy_domaci_ukol) else stringResource(R.string.upravit_domaci_ukol)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text(stringResource(R.string.nazev_ukolu)) },
                    placeholder = { Text(stringResource(R.string.napriklad_pracovni_list_12)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                DateField(stringResource(R.string.termin), date, { date = it })
                DropdownField(
                    label = stringResource(R.string.predmet),
                    selected = subjectId,
                    options = subjects.map { it.id to "${it.name} (${it.abbr})" },
                    onSelect = { subjectId = it },
                )
                if (choices.isNotEmpty()) {
                    DropdownField(
                        label = stringResource(R.string.hodina_ke_ktere_se_ukol_vaze),
                        selected = lessonId,
                        options = choices.map { it.lessonId to it.label },
                        onSelect = { lessonId = it },
                    )
                    if (choices.size > 1) {
                        Text(
                            stringResource(R.string.predmet_ma_v_tento_den_vice_hodin_vyber_konkretn_2),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    Text(
                        stringResource(R.string.predmet_v_tento_den_nema_hodinu_ukol_ulozime_bez),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1000) },
                    label = { Text(stringResource(R.string.popis_ukolu)) },
                    placeholder = { Text(stringResource(R.string.co_je_potreba_udelat)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = { done = it })
                    Text(stringResource(R.string.ukol_je_splneny), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        Homework(
                            id = homework?.id ?: UUID.randomUUID().toString(),
                            title = title.trim(),
                            description = description.trim(),
                            subjectId = subjectId,
                            date = date,
                            lessonId = lessonId,
                            done = done,
                            periodId = homework?.periodId.orEmpty(),
                        ),
                    )
                },
            ) { Text(if (homework == null) stringResource(R.string.pridat_ukol) else stringResource(R.string.ulozit_zmeny)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Smazat", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) }
            }
        },
    )
}

@Composable
fun GradeDialog(
    exam: Exam?,
    initialSubjectId: String?,
    defaultDate: LocalDate,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onSave: (Grade) -> Unit,
    grade: Grade? = null,
    onDelete: (() -> Unit)? = null,
) {
    var subjectId by remember {
        mutableStateOf(
            grade?.subjectId ?: exam?.subjectId ?: initialSubjectId ?: subjects.firstOrNull()?.id.orEmpty(),
        )
    }
    var value by remember { mutableStateOf(grade?.value ?: "1") }
    var weight by remember { mutableStateOf((grade?.weight ?: 1).toFloat()) }
    var star by remember { mutableStateOf(grade?.star ?: false) }
    var date by remember { mutableStateOf(grade?.date ?: exam?.date ?: defaultDate.toString()) }
    var note by remember { mutableStateOf(grade?.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    exam != null -> stringResource(R.string.vysledek_pisemky)
                    grade != null -> stringResource(R.string.upravit_znamku)
                    else -> stringResource(R.string.pridat_znamku)
                },
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (exam != null) {
                    Text(
                        stringResource(R.string.t_1_s_znamka_se_zapise_k_predmetu_a_pisemka_se_uza, exam.title),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownField(
                    label = stringResource(R.string.predmet),
                    selected = subjectId,
                    options = subjects.map { it.id to "${it.name} (${it.abbr})" },
                    onSelect = { subjectId = it },
                )
                Text(stringResource(R.string.znamka), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Grades.values.forEach { option ->
                        FilterChip(
                            selected = value == option,
                            onClick = { value = option },
                            label = { Text(option) },
                        )
                    }
                }
                Text(stringResource(R.string.vaha_1_s_1_10, weight.roundToInt()), style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = weight,
                    onValueChange = { weight = it },
                    valueRange = 1f..10f,
                    steps = 8,
                )
                DateField("Datum", date, { date = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = star, onCheckedChange = { star = it })
                    Text(stringResource(R.string.pridat_hvezdicku), style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    stringResource(R.string.hvezdicka_je_jen_pro_radost_vypocet_prumeru_neme),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(stringResource(R.string.poznamka)) },
                    placeholder = { Text(stringResource(R.string.napriklad_ustni_zkouseni_projekt)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = subjectId.isNotBlank(),
                onClick = {
                    onSave(
                        Grade(
                            id = grade?.id ?: UUID.randomUUID().toString(),
                            subjectId = subjectId,
                            value = value,
                            weight = weight.roundToInt(),
                            star = star,
                            date = date,
                            periodId = grade?.periodId.orEmpty(),
                            note = note.trim(),
                        ),
                    )
                },
            ) {
                Text(
                    when {
                        exam != null -> stringResource(R.string.uzavrit_pisemku)
                        grade != null -> stringResource(R.string.ulozit_zmeny)
                        else -> stringResource(R.string.pridat_znamku)
                    },
                )
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Smazat", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) }
            }
        },
    )
}

@Composable
fun ActivityDialog(
    activity: Activity?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Activity) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(activity?.name.orEmpty()) }
    var weekly by remember { mutableStateOf(activity?.date.isNullOrBlank()) }
    var weekday by remember { mutableStateOf(activity?.weekday ?: defaultDate.dayOfWeek.value) }
    var date by remember { mutableStateOf(activity?.date?.takeIf { it.isNotBlank() } ?: defaultDate.toString()) }
    var start by remember { mutableStateOf(activity?.start ?: "16:00") }
    var end by remember { mutableStateOf(activity?.end ?: "17:00") }
    var place by remember { mutableStateOf(activity?.place.orEmpty()) }
    var note by remember { mutableStateOf(activity?.note.orEmpty()) }
    var color by remember { mutableStateOf(activity?.color ?: 210) }
    var icon by remember { mutableStateOf(activity?.icon ?: ActivityIcon.SPORT) }
    val valid = name.isNotBlank() && start.isNotBlank() && end.isNotBlank() && start < end &&
        (weekly || ScheduleEngine.parseDate(date) != null)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        scrimColor = BottomSheetDefaults.ScrimColor,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (activity == null) stringResource(R.string.nova_mimoskolni_aktivita) else stringResource(R.string.uprava_aktivity),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.krouzky_zus_treninky_a_dalsi_aktivity_se_zobrazi),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text(stringResource(R.string.nazev_aktivity)) },
                placeholder = { Text(stringResource(R.string.fotbal_zus_klavir_krouzek_robotiky)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = weekly, onCheckedChange = { weekly = it })
                Text(stringResource(R.string.opakovat_kazdy_tyden), style = MaterialTheme.typography.bodyMedium)
            }
            if (weekly) {
                Text("Den", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { day ->
                        FilterChip(
                            selected = weekday == day,
                            onClick = { weekday = day },
                            label = { Text(ScheduleEngine.shortDay(day)) },
                        )
                    }
                }
            } else {
                DateField("Datum", date, { date = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeField(stringResource(R.string.zacatek), start, { start = it }, Modifier.weight(1f))
                TimeField("Konec", end, { end = it }, Modifier.weight(1f))
            }
            OutlinedTextField(
                value = place,
                onValueChange = { place = it.take(60) },
                label = { Text(stringResource(R.string.misto_volitelne)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                label = { Text(stringResource(R.string.poznamka_volitelne)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Ikona", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActivityIcon.entries.forEach { option ->
                    FilterChip(
                        selected = icon == option,
                        onClick = { icon = option },
                        label = { Text(option.label) },
                        leadingIcon = {
                            Icon(option.vector(), contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                    )
                }
            }
            Text("Barva", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                activityColors.forEach { (hue, labelRes) ->
                    FilterChip(
                        selected = color == hue,
                        onClick = { color = hue },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(12.dp)
                                        .background(Color(SubjectColors.hsl(hue, 0.55, 0.45)), CircleShape),
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(stringResource(labelRes))
                            }
                        },
                    )
                }
            }
            if (!valid) {
                Text(
                    stringResource(R.string.zkontroluj_nazev_a_cas_zacatek_musi_byt_pred_kon),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Button(
                onClick = {
                    onSave(
                        Activity(
                            id = activity?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            weekday = weekday.coerceIn(1, 7),
                            start = start,
                            end = end,
                            place = place.trim(),
                            note = note.trim(),
                            color = color,
                            icon = icon,
                            date = if (weekly) "" else date,
                        ),
                    )
                },
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (activity == null) stringResource(R.string.pridat_aktivitu) else stringResource(R.string.ulozit_aktivitu))
            }
            if (onDelete != null) {
                OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                    Text("Smazat aktivitu", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private val activityColors = listOf(
    210 to R.string.modra,
    150 to R.string.zelena,
    30 to R.string.oranzova,
    280 to R.string.fialova,
    340 to R.string.ruzova,
    100 to R.string.olivova,
    0 to R.string.cervena,
    250 to R.string.indigo,
)

@Composable
fun SubjectDialog(
    subject: Subject?,
    onDismiss: () -> Unit,
    onSave: (Subject) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(subject?.name.orEmpty()) }
    var abbr by remember { mutableStateOf(subject?.abbr.orEmpty()) }
    val valid = name.isNotBlank() && abbr.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (subject == null) stringResource(R.string.novy_predmet) else stringResource(R.string.upravit_predmet)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.nazev)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = abbr,
                    onValueChange = { abbr = it.take(8) },
                    label = { Text("Zkratka") },
                    singleLine = true,
                )
                Text(
                    stringResource(R.string.barva_predmetu_se_pocita_z_celeho_nazvu_takze_je),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        Subject(
                            id = subject?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            abbr = abbr.trim(),
                        ),
                    )
                },
            ) { Text(stringResource(R.string.ulozit)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Smazat", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) }
            }
        },
    )
}

@Composable
fun HolidayDialog(
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Holiday) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var from by remember { mutableStateOf(defaultDate.toString()) }
    var to by remember { mutableStateOf(defaultDate.toString()) }
    val valid = name.isNotBlank() && from.isNotBlank() && to.isNotBlank() && from <= to
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pridat_volno_nebo_prazdniny)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text(stringResource(R.string.nazev)) },
                    placeholder = { Text(stringResource(R.string.jarni_prazdniny)) },
                    singleLine = true,
                )
                DateField("Od", from, { from = it })
                DateField("Do", to, { to = it })
                if (from > to) {
                    Text(
                        stringResource(R.string.datum_od_nemuze_byt_po_datu_do),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onSave(Holiday(name.trim(), from, to)) },
            ) { Text(stringResource(R.string.pridat_volno)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) } },
    )
}

@Composable
fun SchoolSettingsDialog(
    schoolYearEnd: String,
    semesterBreak: String,
    bells: List<Bell>,
    onDismiss: () -> Unit,
    onSave: (String, String, List<Bell>) -> Unit,
) {
    var yearEnd by remember { mutableStateOf(schoolYearEnd) }
    var breakDate by remember { mutableStateOf(semesterBreak) }
    val rows = remember {
        mutableStateListOf<Bell>().apply {
            for (slot in 0..9) {
                add(bells.firstOrNull { it.slot == slot } ?: DemoData.defaultBells()[slot])
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.zvoneni_skolni_rok_a_pololeti)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DateField(stringResource(R.string.konec_skolniho_roku), yearEnd, { yearEnd = it })
                DateField(stringResource(R.string.konec_1_pololeti), breakDate, { breakDate = it })
                Text(
                    stringResource(R.string.casy_jednotlivych_hodin_vcetne_nulte_pouziji_se),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                rows.forEachIndexed { index, bell ->
                    HorizontalDivider()
                    Text(slotLabelText(index), style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeField(
                            stringResource(R.string.zacatek),
                            bell.start,
                            { rows[index] = rows[index].copy(start = it) },
                            Modifier.weight(1f),
                        )
                        TimeField(
                            "Konec",
                            bell.end,
                            { rows[index] = rows[index].copy(end = it) },
                            Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = ScheduleEngine.parseDate(yearEnd) != null,
                onClick = {
                    onSave(
                        yearEnd,
                        breakDate,
                        rows.mapIndexedNotNull { index, bell ->
                            if (bell.start.isNotBlank() && bell.end.isNotBlank() && bell.start < bell.end) {
                                Bell(index, bell.start, bell.end)
                            } else {
                                null
                            }
                        },
                    )
                },
            ) { Text(stringResource(R.string.ulozit_nastaveni)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) } },
    )
}

@Composable
fun NewSchoolYearDialog(
    currentYear: String,
    nextYear: String,
    onDismiss: () -> Unit,
    onConfirm: (carrySubjects: Boolean, carryBells: Boolean, carrySchedule: Boolean) -> Unit,
) {
    var carrySubjects by remember { mutableStateOf(true) }
    var carryBells by remember { mutableStateOf(true) }
    var carrySchedule by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.zahajit_novy_skolni_rok)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.skolni_rok_1_s_se_uzavre_a_zacne_2_s, currentYear, nextYear),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.znamky_a_pisemky_zustanou_v_archivu_novy_rok_zac),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CheckRow(stringResource(R.string.prenest_predmety), carrySubjects) {
                    carrySubjects = it
                    if (!it) carrySchedule = false
                }
                CheckRow(stringResource(R.string.prenest_zvoneni), carryBells) { carryBells = it }
                CheckRow(stringResource(R.string.prenest_vychozi_rozvrh), carrySchedule && carrySubjects, enabled = carrySubjects) {
                    carrySchedule = it
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(carrySubjects, carryBells, carrySchedule && carrySubjects) }) {
                Text(stringResource(R.string.zahajit_novy_rok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) } },
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange, enabled = enabled)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

private data class DefaultRow(
    val id: String?,
    val subjectId: String,
    val start: String,
    val end: String,
    val teacher: String,
    val room: String,
)

@Composable
fun DefaultScheduleDialog(
    weekday: Int,
    subjects: List<Subject>,
    bells: List<Bell>,
    lessons: List<Lesson>,
    state: AppState,
    onDismiss: () -> Unit,
    onSave: (Int, List<Lesson>) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedWeekday by remember { mutableStateOf(weekday) }
    val rows = remember {
        mutableStateListOf<DefaultRow>().apply {
            addAll(buildRows(selectedWeekday, lessons, bells))
        }
    }
    val dragState = remember { DragDropState() }
    var error by remember { mutableStateOf<String?>(null) }
    dragState.onDrop = { item, target ->
        if (item.kind == DragKind.SLOT && target.startsWith("slot:")) {
            val from = item.key.removePrefix("slot:").toIntOrNull()
            val to = target.removePrefix("slot:").toIntOrNull()
            if (from != null && to != null && from != to && from in rows.indices && to in rows.indices) {
                val moved = rows[from]
                rows[from] = rows[to]
                rows[to] = moved
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        scrimColor = BottomSheetDefaults.ScrimColor,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.vychozi_rozvrh),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.predmet_i_udaje_hodiny_pretahni_za_uchyt_na_jino),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DropdownField(
                label = stringResource(R.string.den_v_tydnu),
                selected = selectedWeekday,
                options = (1..5).map { it to ScheduleEngine.fullDay(it) },
                onSelect = { day ->
                    selectedWeekday = day
                    rows.clear()
                    rows.addAll(buildRows(day, lessons, bells))
                },
            )
            rows.forEachIndexed { index, row ->
                val slot = index
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .dropTarget(dragState, "slot:$slot"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                slotLabelText(slot),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            DragHandle(
                                state = dragState,
                                item = DragItem(DragKind.SLOT, "slot:$slot", slotLabelText(slot)),
                            )
                        }
                        DropdownField(
                            label = stringResource(R.string.predmet),
                            selected = row.subjectId,
                            options = listOf("" to "Bez hodiny") + subjects.map { it.id to "${it.name} (${it.abbr})" },
                            onSelect = { rows[index] = rows[index].copy(subjectId = it) },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TimeField(
                                "Od",
                                row.start,
                                { rows[index] = rows[index].copy(start = it) },
                                Modifier.weight(1f),
                            )
                            TimeField(
                                "Do",
                                row.end,
                                { rows[index] = rows[index].copy(end = it) },
                                Modifier.weight(1f),
                            )
                        }
                        val teacherSuggestions = remember(state, row.subjectId) {
                            SuggestionEngine.teachers(state, row.subjectId)
                        }
                        val roomSuggestions = remember(state, row.subjectId) {
                            SuggestionEngine.rooms(state, row.subjectId)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmartSuggestionField(
                                label = stringResource(R.string.ucitel),
                                value = row.teacher,
                                onValueChange = { rows[index] = rows[index].copy(teacher = it) },
                                suggestions = teacherSuggestions,
                                modifier = Modifier.weight(1f),
                            )
                            SmartSuggestionField(
                                label = stringResource(R.string.mistnost),
                                value = row.room,
                                onValueChange = { rows[index] = rows[index].copy(room = it) },
                                suggestions = roomSuggestions,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            val invalidTime = stringResource(R.string.zkontroluj_cas_1_s)
            Button(
                onClick = {
                    val invalid = rows.withIndex().firstOrNull { (_, row) ->
                        row.subjectId.isNotBlank() &&
                            (row.start.isBlank() || row.end.isBlank() || row.start >= row.end)
                    }
                    if (invalid != null) {
                        error = invalidTime.format(
                            cz.skolnicek.app.util.Texts.slotLabel(context, invalid.index),
                        )
                        return@Button
                    }
                    val result = rows.mapIndexedNotNull { index, row ->
                        if (row.subjectId.isBlank()) {
                            null
                        } else {
                            Lesson(
                                id = row.id ?: UUID.randomUUID().toString(),
                                weekday = selectedWeekday,
                                slot = index,
                                subjectId = row.subjectId,
                                teacher = row.teacher.trim(),
                                room = row.room.trim(),
                                start = row.start,
                                end = row.end,
                            )
                        }
                    }
                    onSave(selectedWeekday, result)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.ulozit_vychozi_rozvrh)) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun buildRows(weekday: Int, lessons: List<Lesson>, bells: List<Bell>): List<DefaultRow> =
    (0..9).map { slot ->
        val lesson = lessons.firstOrNull { it.weekday == weekday && it.slot == slot }
        val bell = bellFor(bells, slot)
        DefaultRow(
            id = lesson?.id,
            subjectId = lesson?.subjectId.orEmpty(),
            start = lesson?.start ?: bell?.start ?: "%02d:00".format(7 + slot),
            end = lesson?.end ?: bell?.end ?: "%02d:45".format(7 + slot),
            teacher = lesson?.teacher.orEmpty(),
            room = lesson?.room.orEmpty(),
        )
    }

private fun bellFor(bells: List<Bell>, slot: Int): Bell? = bells.firstOrNull { it.slot == slot }



@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun WhatIfDialog(
    subjectName: String,
    onDismiss: () -> Unit,
    onAdd: (cz.skolnicek.app.data.model.SimulatedGrade) -> Unit,
) {
    var value by remember { mutableStateOf("1") }
    var weight by remember { mutableStateOf(1f) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.zkusebni_znamka)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.t_1_s_simulace_se_neulozi_do_skutecneho_prumeru, subjectName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.znamka), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Grades.values.forEach { option ->
                        FilterChip(
                            selected = value == option,
                            onClick = { value = option },
                            label = { Text(option) },
                        )
                    }
                }
                Text(stringResource(R.string.vaha_1_s_1_10, weight.roundToInt()), style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = weight,
                    onValueChange = { weight = it },
                    valueRange = 1f..10f,
                    steps = 8,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(cz.skolnicek.app.data.model.SimulatedGrade(value, weight.roundToInt())) }) {
                Text(stringResource(R.string.pridat_do_simulace))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) } },
    )
}
