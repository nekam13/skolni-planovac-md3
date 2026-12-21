package cz.skolnicek.app.ui.screens

import cz.skolnicek.app.ui.pluralExams
import cz.skolnicek.app.ui.pluralHomework
import cz.skolnicek.app.R

import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.Exam
import cz.skolnicek.app.data.model.Homework
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.ui.MainViewModel
import cz.skolnicek.app.ui.UiState
import cz.skolnicek.app.ui.components.ConfirmDialog
import cz.skolnicek.app.ui.components.DailyQuoteFooter
import cz.skolnicek.app.ui.components.EmptyState
import cz.skolnicek.app.ui.components.ExpandableFabMenu
import cz.skolnicek.app.ui.components.FabScrim
import cz.skolnicek.app.ui.components.FabMenuAction
import cz.skolnicek.app.ui.components.ExamCard
import cz.skolnicek.app.ui.components.HomeworkCard
import cz.skolnicek.app.ui.components.PageHeader
import cz.skolnicek.app.ui.components.SectionCard
import cz.skolnicek.app.ui.components.SectionTitle
import cz.skolnicek.app.ui.dialogs.ExamDialog
import cz.skolnicek.app.ui.dialogs.GradeDialog
import cz.skolnicek.app.ui.dialogs.HomeworkDialog

/**
 * Klíče v jednom `LazyColumn` musí být unikátní napříč písemkami i úkoly. Bez prefixu
 * koliduje písemka s ID `homework-x` s úkolem s ID `x` a seznam spadne.
 */
internal object ExamListKeys {
    fun exam(id: String): String = "exam-$id"
    fun doneExam(id: String): String = "done-exam-$id"
    fun homework(id: String): String = "homework-$id"
    fun doneHomework(id: String): String = "done-homework-$id"
}

@Composable
fun ExamsScreen(ui: UiState, viewModel: MainViewModel) {
    val state = ui.state
    val active = remember(state.currentExams) { state.currentExams.filter { it.gradeId == null }.sortedBy { it.date } }
    val done = remember(state.currentExams) { state.currentExams.filter { it.gradeId != null }.sortedByDescending { it.date } }
    val activeHomework = remember(state.currentHomework) {
        state.currentHomework.filter { !it.done }.sortedBy { it.date }
    }
    val doneHomework = remember(state.currentHomework) {
        state.currentHomework.filter { it.done }.sortedByDescending { it.date }
    }

    var examOpen by remember { mutableStateOf(false) }
    var examBeingEdited by remember { mutableStateOf<Exam?>(null) }
    var gradeOpen by remember { mutableStateOf(false) }
    var gradeExam by remember { mutableStateOf<Exam?>(null) }
    var deleteTarget by remember { mutableStateOf<Exam?>(null) }
    var homeworkOpen by remember { mutableStateOf(false) }
    var homeworkBeingEdited by remember { mutableStateOf<Homework?>(null) }
    var homeworkDeleteTarget by remember { mutableStateOf<Homework?>(null) }
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = fabExpanded) { fabExpanded = false }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxHeight()
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .testTag("exams-list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                PageHeader(
                    title = stringResource(R.string.pisemky),
                    eyebrow = stringResource(R.string.planovani_bez_stresu),
                    subtitle = stringResource(R.string.priprav_se_vcas_pisemka_se_sama_prichyti_k_hodin),
                )
            }
            item {
                SectionTitle(
                    title = stringResource(R.string.ceka_te),
                    trailing = if (active.isEmpty()) null else "${active.size} ${pluralExams(active.size)}",
                )
            }
            if (active.isEmpty()) {
                item {
                    SectionCard {
                        EmptyState(
                            icon = Icons.Rounded.EditNote,
                            title = stringResource(R.string.zadne_naplanovane_pisemky),
                            text = stringResource(R.string.volny_prostor_na_nove_vyzvy),
                            actionLabel = if (state.subjects.isEmpty()) stringResource(R.string.nejprve_pridej_predmet) else stringResource(R.string.naplanovat_pisemku),
                            onAction = if (state.subjects.isEmpty()) null else ({
                                examBeingEdited = null
                                examOpen = true
                            }),
                        )
                    }
                }
            } else {
                items(active, key = { ExamListKeys.exam(it.id) }) { exam ->
                    val date = ScheduleEngine.parseDate(exam.date)
                    val lesson = date?.let { day ->
                        ScheduleEngine.attachExams(state, day).firstOrNull { it.exam.id == exam.id }?.lesson
                    }
                    ExamCard(
                        exam = exam,
                        subject = state.subject(exam.subjectId),
                        lesson = lesson,
                        lessonRange = date?.let { ScheduleEngine.lessonRange(state, it, exam.lessonId) },
                        dragState = null,
                        onEdit = {
                            examBeingEdited = exam
                            examOpen = true
                        },
                        onGrade = {
                            gradeExam = exam
                            gradeOpen = true
                        },
                        onDelete = { deleteTarget = exam },
                    )
                }
            }
            item {
                SectionTitle(
                    title = stringResource(R.string.domaci_ukoly),
                    trailing = if (activeHomework.isEmpty()) null else "${activeHomework.size} ${pluralHomework(activeHomework.size)}",
                )
            }
            if (activeHomework.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.zatim_zadny_nesplneny_ukol),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(activeHomework, key = { ExamListKeys.homework(it.id) }) { item ->
                    val date = ScheduleEngine.parseDate(item.date)
                    val attached = date?.let { ScheduleEngine.attachHomework(state, it).firstOrNull { it.homework.id == item.id } }
                    HomeworkCard(
                        homework = item,
                        subject = state.subject(item.subjectId),
                        lesson = attached?.lesson,
                        lessonRange = date?.let { ScheduleEngine.lessonRange(state, it, item.lessonId) },
                        onEdit = {
                            homeworkBeingEdited = item
                            homeworkOpen = true
                        },
                        onToggle = { viewModel.toggleHomework(item.id) },
                        onDelete = { homeworkDeleteTarget = item },
                    )
                }
            }
            if (doneHomework.isNotEmpty()) {
                item {
                    SectionTitle(
                        title = stringResource(R.string.splnene_ukoly),
                        trailing = "${doneHomework.size} ${pluralHomework(doneHomework.size)}",
                    )
                }
                items(doneHomework, key = { ExamListKeys.doneHomework(it.id) }) { item ->
                    val date = ScheduleEngine.parseDate(item.date)
                    val attached = date?.let { ScheduleEngine.attachHomework(state, it).firstOrNull { it.homework.id == item.id } }
                    HomeworkCard(
                        homework = item,
                        subject = state.subject(item.subjectId),
                        lesson = attached?.lesson,
                        lessonRange = date?.let { ScheduleEngine.lessonRange(state, it, item.lessonId) },
                        onEdit = {
                            homeworkBeingEdited = item
                            homeworkOpen = true
                        },
                        onToggle = { viewModel.toggleHomework(item.id) },
                        onDelete = { homeworkDeleteTarget = item },
                    )
                }
            }
            item {
                SectionTitle(
                    title = stringResource(R.string.dokoncene_pisemky),
                    trailing = if (done.isEmpty()) null else "${done.size} ${pluralExams(done.size)}",
                )
            }
            if (done.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.po_dopsani_pisemky_ji_uzavri_vyslednou_znamkou),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(done, key = { ExamListKeys.doneExam(it.id) }) { exam ->
                    ExamCard(
                        exam = exam,
                        subject = state.subject(exam.subjectId),
                        lesson = null,
                        dragState = null,
                        completed = true,
                    )
                }
            }
            item { DailyQuoteFooter(state, Modifier.padding(end = 84.dp)) }
        }

        if (state.subjects.isNotEmpty()) {
            if (fabExpanded) FabScrim { fabExpanded = false }
            ExpandableFabMenu(
                expanded = fabExpanded,
                onExpandedChange = { fabExpanded = it },
                contentDescription = stringResource(R.string.pridat_pisemku_nebo_ukol),
                actions = listOf(
                    FabMenuAction(
                        label = stringResource(R.string.pridat_pisemku),
                        icon = Icons.Rounded.EditNote,
                        onClick = {
                            examBeingEdited = null
                            examOpen = true
                        },
                    ),
                    FabMenuAction(
                        label = stringResource(R.string.pridat_ukol),
                        icon = Icons.AutoMirrored.Rounded.Assignment,
                        onClick = {
                            homeworkBeingEdited = null
                            homeworkOpen = true
                        },
                    ),
                ),
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    if (examOpen) {
        val deleteAction = examBeingEdited?.let { exam ->
            {
                deleteTarget = exam
                examOpen = false
            }
        }
        ExamDialog(
            exam = examBeingEdited,
            defaultDate = ui.selectedDate,
            subjects = state.subjects,
            state = state,
            onDismiss = { examOpen = false },
            onSave = {
                viewModel.saveExam(it)
                examOpen = false
            },
            onDelete = deleteAction,
        )
    }

    if (gradeOpen) {
        GradeDialog(
            exam = gradeExam,
            initialSubjectId = null,
            defaultDate = ui.selectedDate,
            subjects = state.subjects,
            onDismiss = { gradeOpen = false },
            onSave = { grade ->
                val exam = gradeExam
                if (exam != null) viewModel.finishExam(exam, grade) else viewModel.saveGrade(grade)
                gradeOpen = false
            },
        )
    }

    if (homeworkOpen) {
        HomeworkDialog(
            homework = homeworkBeingEdited,
            defaultDate = ui.selectedDate,
            subjects = state.subjects,
            state = state,
            onDismiss = { homeworkOpen = false },
            onSave = {
                viewModel.saveHomework(it)
                homeworkOpen = false
            },
            onDelete = homeworkBeingEdited?.let { item ->
                {
                    homeworkDeleteTarget = item
                    homeworkOpen = false
                }
            },
        )
    }

    homeworkDeleteTarget?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.smazat_domaci_ukol),
            text = stringResource(R.string.ukol_1_s_bude_odstranen_ostatni_data_zustanou_za, item.title),
            confirmLabel = "Smazat",
            destructive = true,
            onConfirm = {
                viewModel.deleteHomework(item.id)
                homeworkDeleteTarget = null
            },
            onDismiss = { homeworkDeleteTarget = null },
        )
    }

    deleteTarget?.let { exam ->
        ConfirmDialog(
            title = stringResource(R.string.smazat_pisemku),
            text = stringResource(R.string.pisemka_1_s_bude_odstranena_znamky_zustanou_zach, exam.title),
            confirmLabel = "Smazat",
            destructive = true,
            onConfirm = {
                viewModel.deleteExam(exam.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}
