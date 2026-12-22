package cz.skolnicek.app.ui.screens

import cz.skolnicek.app.ui.pluralLessons
import cz.skolnicek.app.ui.pluralHomework
import cz.skolnicek.app.ui.pluralActivities
import cz.skolnicek.app.R

import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tour
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.Activity
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.AttendanceEngine
import cz.skolnicek.app.data.model.AttendanceStatus
import cz.skolnicek.app.data.model.Exam
import cz.skolnicek.app.data.model.Homework
import cz.skolnicek.app.data.model.ResolvedLesson
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.model.SchoolAction
import cz.skolnicek.app.ui.MainViewModel
import cz.skolnicek.app.ui.ScheduleGreeting
import cz.skolnicek.app.ui.UiState
import cz.skolnicek.app.ui.components.ActivityCard
import cz.skolnicek.app.ui.components.CalendarStrip
import cz.skolnicek.app.ui.components.ConfirmDialog
import cz.skolnicek.app.ui.components.DragContainer
import cz.skolnicek.app.ui.components.DailyQuoteFooter
import cz.skolnicek.app.ui.components.DragDropState
import cz.skolnicek.app.ui.components.EmptyState
import cz.skolnicek.app.ui.components.ExamCard
import cz.skolnicek.app.ui.components.ExpandableFabMenu
import cz.skolnicek.app.ui.components.FabScrim
import cz.skolnicek.app.ui.components.FabMenuAction
import cz.skolnicek.app.ui.components.HomeworkCard
import cz.skolnicek.app.ui.components.LessonCard
import cz.skolnicek.app.ui.components.MaxWidthContent
import cz.skolnicek.app.ui.components.PageHeader
import cz.skolnicek.app.ui.components.SchoolActionCard
import cz.skolnicek.app.ui.components.SectionCard
import cz.skolnicek.app.ui.components.SectionTitle
import cz.skolnicek.app.ui.components.StatTile
import cz.skolnicek.app.ui.components.Tag
import cz.skolnicek.app.ui.dialogs.ActivityDialog
import cz.skolnicek.app.ui.dialogs.ExamDialog
import cz.skolnicek.app.ui.dialogs.GradeDialog
import cz.skolnicek.app.ui.dialogs.HomeworkDialog
import cz.skolnicek.app.ui.dialogs.LessonEditorSheet
import cz.skolnicek.app.ui.dialogs.SchoolActionDialog
import cz.skolnicek.app.ui.dialogs.SubjectDialog
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay

@Composable
fun ScheduleScreen(ui: UiState, viewModel: MainViewModel, wide: Boolean = false) {
    val context = LocalContext.current
    val state = ui.state
    val date = ui.selectedDate
    val hasSubjects = state.subjects.isNotEmpty()
    val dragState = remember { DragDropState() }
    dragState.onDrop = { item, target ->
        when {
            item.kind == cz.skolnicek.app.ui.components.DragKind.EXAM && target.startsWith("date:") -> {
                val targetDate = ScheduleEngine.parseDate(target.removePrefix("date:"))
                if (targetDate != null) viewModel.moveExam(item.key, targetDate)
            }
            item.kind == cz.skolnicek.app.ui.components.DragKind.EXAM && target.startsWith("lesson:") -> {
                viewModel.moveExam(item.key, date, target.removePrefix("lesson:"))
            }
            item.kind == cz.skolnicek.app.ui.components.DragKind.LESSON && target.startsWith("lesson:") -> {
                viewModel.moveLesson(date, item.key, target.removePrefix("lesson:"))
            }
        }
    }

    var editorOpen by remember { mutableStateOf(false) }
    var editorLesson by remember { mutableStateOf<ResolvedLesson?>(null) }
    var editorNew by remember { mutableStateOf(false) }
    var examOpen by remember { mutableStateOf(false) }
    var examBeingEdited by remember { mutableStateOf<Exam?>(null) }
    var gradeOpen by remember { mutableStateOf(false) }
    var gradeExam by remember { mutableStateOf<Exam?>(null) }
    var subjectOpen by remember { mutableStateOf(false) }
    var examToDelete by remember { mutableStateOf<Exam?>(null) }
    var homeworkOpen by remember { mutableStateOf(false) }
    var homeworkBeingEdited by remember { mutableStateOf<Homework?>(null) }
    var homeworkToDelete by remember { mutableStateOf<Homework?>(null) }
    var activityOpen by remember { mutableStateOf(false) }
    var activityBeingEdited by remember { mutableStateOf<Activity?>(null) }
    var activityToDelete by remember { mutableStateOf<Activity?>(null) }
    var schoolActionOpen by remember { mutableStateOf(false) }
    var schoolActionBeingEdited by remember { mutableStateOf<SchoolAction?>(null) }
    var schoolActionToDelete by remember { mutableStateOf<SchoolAction?>(null) }
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = fabExpanded) { fabExpanded = false }

    val lessonsToday = remember(state, date) {
        ScheduleEngine.scheduleForDate(state, date).lessons.count { !it.dropped }
    }
    val examsToday = remember(state, date) {
        state.currentExams.count { it.date == date.toString() && it.gradeId == null }
    }
    val openHomeworkCount = remember(state.currentHomework) {
        state.currentHomework.count { !it.done }
    }

    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val renderDay: @Composable () -> Unit = {
        AnimatedContent(
            targetState = date,
            transitionSpec = {
                val forward = targetState.isAfter(initialState)
                (
                    slideInHorizontally(tween(260)) { if (forward) it / 3 else -it / 3 } +
                        fadeIn(tween(220))
                    ).togetherWith(
                    slideOutHorizontally(tween(220)) { if (forward) -it / 3 else it / 3 } +
                        fadeOut(tween(160)),
                ).using(SizeTransform(clip = false))
            },
            label = "schedule-day-transition",
        ) { dayDate ->
            DayContent(
                state = state,
                date = dayDate,
                showingNormal = ui.showHolidaySchedule,
                hasSubjects = hasSubjects,
                dragState = dragState,
                attendanceEnabled = state.settings.attendance.enabled,
                onAttendance = { lesson, status -> viewModel.setLessonAttendance(dayDate, lesson, status) },
                onOpenLesson = {
                    editorLesson = it
                    editorNew = false
                    editorOpen = true
                },
                onOpenExam = {
                    examBeingEdited = it
                    examOpen = true
                },
                onGradeExam = {
                    gradeExam = it
                    gradeOpen = true
                },
                onDeleteExam = { examToDelete = it },
                onAddLesson = {
                    editorLesson = null
                    editorNew = true
                    editorOpen = true
                },
                onAddSubject = { subjectOpen = true },
                onAddActivity = {
                    activityBeingEdited = null
                    activityOpen = true
                },
                onOpenActivity = {
                    activityBeingEdited = it
                    activityOpen = true
                },
                onAddSchoolAction = {
                    schoolActionBeingEdited = null
                    schoolActionOpen = true
                },
                onOpenSchoolAction = {
                    schoolActionBeingEdited = it
                    schoolActionOpen = true
                },
                onMarkDayPresent = { viewModel.markDayPresent(dayDate) },
                onShowNormal = viewModel::showNormalSchedule,
                onAddHomework = {
                    homeworkBeingEdited = null
                    homeworkOpen = true
                },
                onEditHomework = {
                    homeworkBeingEdited = it
                    homeworkOpen = true
                },
                onToggleHomework = { viewModel.toggleHomework(it.id) },
                onDeleteHomework = { homeworkToDelete = it },
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExpandableFabMenu(
                expanded = fabExpanded,
                onExpandedChange = { fabExpanded = it },
                contentDescription = stringResource(R.string.pridat_hodinu_nebo_aktivitu),
                actions = listOf(
                    FabMenuAction(
                        label = stringResource(R.string.pridat_hodinu),
                        icon = Icons.Rounded.Schedule,
                        onClick = {
                            editorLesson = null
                            editorNew = true
                            editorOpen = true
                        },
                    ),
                    FabMenuAction(
                        label = stringResource(R.string.pridat_aktivitu_krouzek),
                        icon = Icons.Rounded.Groups,
                        onClick = {
                            activityBeingEdited = null
                            activityOpen = true
                        },
                    ),
                    FabMenuAction(
                        label = stringResource(R.string.skolni_akce_pridat),
                        icon = Icons.Rounded.Tour,
                        onClick = {
                            schoolActionBeingEdited = null
                            schoolActionOpen = true
                        },
                    ),
                ),
            )
        },
    ) { inner ->
        DragContainer(dragState, Modifier.fillMaxSize().padding(inner)) {
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.weight(0.48f).fillMaxHeight(),
                        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            PageHeader(
                                title = stringResource(R.string.tvuj_rozvrh),
                                eyebrow = stringResource(R.string.vitej_zpet_1_s, ScheduleEngine.weekdayAndDate(date)),
                                subtitle = ScheduleGreeting.message(context, state, date),
                            )
                        }
                        item {
                            CalendarStrip(
                                weekStart = ui.weekStart,
                                selectedDate = date,
                                dragState = dragState,
                                onSelectDate = viewModel::selectDate,
                                onPreviousWeek = viewModel::previousWeek,
                                onNextWeek = viewModel::nextWeek,
                                onToday = viewModel::today,
                            )
                        }
                        item {
                            ScheduleStats(
                                lessons = lessonsToday,
                                exams = examsToday,
                                homework = openHomeworkCount,
                            )
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(0.52f).fillMaxHeight(),
                        contentPadding = PaddingValues(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item { renderDay() }
                        item { DailyQuoteFooter(state) }
                    }
                }
            } else {
                MaxWidthContent {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().testTag("schedule-list"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            PageHeader(
                                title = stringResource(R.string.tvuj_rozvrh),
                                eyebrow = stringResource(R.string.vitej_zpet_1_s, ScheduleEngine.weekdayAndDate(date)),
                                subtitle = ScheduleGreeting.message(context, state, date),
                            )
                        }
                        item {
                            CalendarStrip(
                                weekStart = ui.weekStart,
                                selectedDate = date,
                                dragState = dragState,
                                onSelectDate = viewModel::selectDate,
                                onPreviousWeek = viewModel::previousWeek,
                                onNextWeek = viewModel::nextWeek,
                                onToday = viewModel::today,
                            )
                        }
                        item {
                            ScheduleStats(
                                lessons = lessonsToday,
                                exams = examsToday,
                                homework = openHomeworkCount,
                            )
                        }
                        item { renderDay() }
                        item { DailyQuoteFooter(state) }
                    }
                }
            }
            if (fabExpanded) FabScrim { fabExpanded = false }
        }
    }

    if (editorOpen) {
        LessonEditorSheet(
            lesson = editorLesson,
            date = date,
            subjects = state.subjects,
            bells = state.settings.bells,
            state = state,
            isNew = editorNew,
            onDismiss = { editorOpen = false },
            onSave = { change ->
                viewModel.saveLessonChange(date, change, change.extra)
                editorOpen = false
            },
            onReset = {
                editorLesson?.let { viewModel.resetLessonChange(date, it.sourceId) }
                editorOpen = false
            },
            onDelete = {
                editorLesson?.let { viewModel.deleteExtraLesson(date, it.id) }
                editorOpen = false
            },
        )
    }

    if (examOpen) {
        val deleteAction = examBeingEdited?.let { exam ->
            {
                examToDelete = exam
                examOpen = false
            }
        }
        ExamDialog(
            exam = examBeingEdited,
            defaultDate = date,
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

    examToDelete?.let { exam ->
        ConfirmDialog(
            title = stringResource(R.string.smazat_pisemku),
            text = stringResource(R.string.pisemka_1_s_bude_odstranena_znamky_zustanou_zach, exam.title),
            confirmLabel = "Smazat",
            destructive = true,
            onConfirm = {
                viewModel.deleteExam(exam.id)
                examToDelete = null
            },
            onDismiss = { examToDelete = null },
        )
    }

    if (homeworkOpen) {
        HomeworkDialog(
            homework = homeworkBeingEdited,
            defaultDate = date,
            subjects = state.subjects,
            state = state,
            onDismiss = { homeworkOpen = false },
            onSave = {
                viewModel.saveHomework(it)
                homeworkOpen = false
            },
            onDelete = homeworkBeingEdited?.let { item ->
                {
                    homeworkToDelete = item
                    homeworkOpen = false
                }
            },
        )
    }

    homeworkToDelete?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.smazat_domaci_ukol),
            text = stringResource(R.string.ukol_1_s_bude_odstranen_ostatni_data_zustanou_za, item.title),
            confirmLabel = "Smazat",
            destructive = true,
            onConfirm = {
                viewModel.deleteHomework(item.id)
                homeworkToDelete = null
            },
            onDismiss = { homeworkToDelete = null },
        )
    }

    if (subjectOpen) {
        SubjectDialog(
            subject = null,
            onDismiss = { subjectOpen = false },
            onSave = {
                viewModel.saveSubject(it)
                subjectOpen = false
            },
        )
    }

    if (gradeOpen) {
        GradeDialog(
            exam = gradeExam,
            initialSubjectId = null,
            defaultDate = date,
            subjects = state.subjects,
            onDismiss = { gradeOpen = false },
            onSave = { grade ->
                val exam = gradeExam
                if (exam != null) viewModel.finishExam(exam, grade) else viewModel.saveGrade(grade)
                gradeOpen = false
            },
        )
    }

    if (activityOpen) {
        ActivityDialog(
            activity = activityBeingEdited,
            defaultDate = date,
            onDismiss = { activityOpen = false },
            onSave = {
                viewModel.saveActivity(it)
                activityOpen = false
            },
            onDelete = activityBeingEdited?.let { item ->
                {
                    activityToDelete = item
                    activityOpen = false
                }
            },
        )
    }

    activityToDelete?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.smazat_aktivitu),
            text = stringResource(R.string.aktivita_1_s_bude_odstranena_z_rozvrhu_skolni_vy, item.name),
            confirmLabel = stringResource(R.string.smazat),
            destructive = true,
            onConfirm = {
                viewModel.deleteActivity(item)
                activityToDelete = null
            },
            onDismiss = { activityToDelete = null },
        )
    }

    if (schoolActionOpen) {
        SchoolActionDialog(
            action = schoolActionBeingEdited,
            defaultDate = date,
            onDismiss = { schoolActionOpen = false },
            onSave = {
                viewModel.saveSchoolAction(it)
                schoolActionOpen = false
            },
            onDelete = schoolActionBeingEdited?.let { item ->
                {
                    schoolActionToDelete = item
                    schoolActionOpen = false
                }
            },
        )
    }

    schoolActionToDelete?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.skolni_akce_smazat),
            text = stringResource(R.string.skolni_akce_smazat_text, item.name),
            confirmLabel = stringResource(R.string.smazat),
            destructive = true,
            onConfirm = {
                viewModel.deleteSchoolAction(item)
                schoolActionToDelete = null
            },
            onDismiss = { schoolActionToDelete = null },
        )
    }
}

@Composable
private fun ScheduleStats(lessons: Int, exams: Int, homework: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatTile(
            value = lessons.toString(),
            label = "hodin",
            icon = Icons.Rounded.Schedule,
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            seed = 11,
            modifier = Modifier.weight(1f),
        )
        StatTile(
            value = exams.toString(),
            label = stringResource(R.string.pisemek),
            icon = Icons.Rounded.EditNote,
            container = MaterialTheme.colorScheme.tertiaryContainer,
            content = MaterialTheme.colorScheme.onTertiaryContainer,
            seed = 27,
            modifier = Modifier.weight(1f),
        )
        StatTile(
            value = homework.toString(),
            label = stringResource(R.string.ukolu),
            icon = Icons.AutoMirrored.Rounded.Assignment,
            container = MaterialTheme.colorScheme.secondaryContainer,
            content = MaterialTheme.colorScheme.onSecondaryContainer,
            seed = 43,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DayContent(
    state: AppState,
    date: LocalDate,
    showingNormal: Boolean,
    hasSubjects: Boolean,
    dragState: DragDropState,
    attendanceEnabled: Boolean,
    onAttendance: (ResolvedLesson, AttendanceStatus?) -> Unit,
    onOpenLesson: (ResolvedLesson) -> Unit,
    onOpenExam: (Exam) -> Unit,
    onGradeExam: (Exam) -> Unit,
    onDeleteExam: (Exam) -> Unit,
    onAddLesson: () -> Unit,
    onAddSubject: () -> Unit,
    onAddActivity: () -> Unit,
    onOpenActivity: (Activity) -> Unit,
    onAddSchoolAction: () -> Unit,
    onOpenSchoolAction: (SchoolAction) -> Unit,
    onMarkDayPresent: () -> Unit,
    onShowNormal: () -> Unit,
    onAddHomework: () -> Unit,
    onEditHomework: (Homework) -> Unit,
    onToggleHomework: (Homework) -> Unit,
    onDeleteHomework: (Homework) -> Unit,
) {
    val now by produceState(initialValue = LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(30_000)
        }
    }
    val day = remember(state, date) { ScheduleEngine.scheduleForDate(state, date) }
    val normal = showingNormal && day.holiday != null
    val lessons = remember(state, date, normal) {
        if (normal) ScheduleEngine.baseLessons(state, date.dayOfWeek.value) else day.lessons
    }
    val groups = remember(lessons) { ScheduleEngine.groupLessons(lessons) }
    val examsToday = remember(state.currentExams, date) {
        state.currentExams.filter { it.date == date.toString() && it.gradeId == null }
    }
    val attached = remember(state, date) { ScheduleEngine.attachExams(state, date) }
    val attachedHomework = remember(state, date) { ScheduleEngine.attachHomework(state, date) }
    val homeworkToday = attachedHomework.map { it.homework }
    val activities = remember(state, date) { ScheduleEngine.activitiesForDate(state, date) }
    val schoolActions = remember(state.currentSchoolActions, date) {
        state.currentSchoolActions.filter { it.coversDay(date) }
    }
    val activeLessons = lessons.filter { !it.dropped }
    val attendanceLessons = activeLessons.filter { !it.excused }
    val today = now.toLocalDate()
    val nowMinutes = now.hour * 60 + now.minute
    val currentSourceId = if (date == today) {
        groups.firstOrNull { group ->
            val start = ScheduleEngine.minutesOfDay(group.lesson.start)
            val end = ScheduleEngine.minutesOfDay(group.end)
            !group.lesson.dropped && nowMinutes >= start && nowMinutes < end
        }?.lesson?.sourceId
    } else {
        null
    }
    val allEnded = attendanceLessons.isNotEmpty() && attendanceLessons.all {
        AttendanceEngine.hasEnded(date, it.end, now)
    }
    val dayConfirmed = attendanceEnabled && allEnded && attendanceLessons.all { lesson ->
        AttendanceEngine.recordFor(state.currentAttendance, date, lesson) != null
    }
    var attendanceEditing by remember(date) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(
            title = stringResource(R.string.vyucovani),
            trailing = if (lessons.isEmpty()) null else "${lessons.size} ${pluralLessons(lessons.size)}",
        )
        if (schoolActions.isNotEmpty()) {
            SectionTitle(
                title = stringResource(R.string.skolni_akce),
                action = {
                    IconButton(onClick = onAddSchoolAction) {
                        Icon(Icons.Rounded.Tour, contentDescription = stringResource(R.string.skolni_akce_pridat))
                    }
                },
            )
            schoolActions.forEach { action ->
                SchoolActionCard(action = action, onClick = { onOpenSchoolAction(action) })
            }
        }
        when {
            day.holiday != null && !normal -> SectionCard {
                HolidayCardContent(
                    name = day.holiday.name,
                    from = day.holiday.from,
                    to = day.holiday.to,
                    onShowNormal = onShowNormal,
                )
            }

            groups.isEmpty() -> SectionCard {
                val schoolDay = ScheduleEngine.isSchoolDay(date)
                EmptyState(
                    icon = if (schoolDay) Icons.Rounded.WbSunny else Icons.Rounded.BeachAccess,
                    title = when {
                        !hasSubjects -> stringResource(R.string.nejprve_si_pridej_predmet)
                        schoolDay -> stringResource(R.string.zadne_hodiny_v_rozvrhu)
                        else -> stringResource(R.string.vikendovy_klid)
                    },
                    text = when {
                        !hasSubjects -> stringResource(R.string.predmety_najdes_i_v_zalozce_predmety_pak_muzes_s)
                        schoolDay -> stringResource(R.string.pridej_si_mimoradnou_hodinu_nebo_uprav_svuj_vych)
                        else -> stringResource(R.string.na_vikend_nemas_naplanovane_vyucovani)
                    },
                    actionLabel = when {
                        !hasSubjects -> stringResource(R.string.pridat_predmet)
                        schoolDay -> stringResource(R.string.pridat_mimoradnou_hodinu)
                        else -> null
                    },
                    onAction = when {
                        !hasSubjects -> onAddSubject
                        schoolDay -> onAddLesson
                        else -> null
                    },
                )
            }

            else -> groups.forEach { group ->
                val subject = state.subject(group.lesson.subjectId)
                val groupExams = examsToday.filter { exam ->
                    val key = exam.lessonId
                    if (key == null) exam.subjectId == group.lesson.subjectId else key in group.combinedIds
                }
                val groupHomework = homeworkToday.filter { item ->
                    val key = item.lessonId
                    if (key == null) {
                        item.subjectId == group.lesson.subjectId
                    } else {
                        key in group.combinedIds
                    }
                }
                val attendanceVisible = attendanceEnabled && !group.lesson.dropped && !group.lesson.excused &&
                    AttendanceEngine.hasEnded(date, group.end, now) &&
                    (!dayConfirmed || attendanceEditing)
                val attendanceHandler: ((AttendanceStatus?) -> Unit)? = if (attendanceVisible) {
                    { status -> onAttendance(group.lesson, status) }
                } else {
                    null
                }
                LessonCard(
                    group = group,
                    subject = subject,
                    exams = groupExams,
                    dragState = dragState,
                    homework = groupHomework,
                    attendance = if (attendanceVisible) {
                        AttendanceEngine.recordFor(state.currentAttendance, date, group.lesson)
                    } else {
                        null
                    },
                    onAttendance = attendanceHandler,
                    current = group.lesson.sourceId == currentSourceId,
                    onClick = { onOpenLesson(group.lesson) },
                )
            }
        }
        if (attendanceEnabled && allEnded) {
            if (dayConfirmed && !attendanceEditing) {
                SectionCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.dochazka_je_potvrzena),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                stringResource(R.string.vsechny_hodiny_dne_maji_zapsany_stav_tlacitka_js),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        TextButton(onClick = { attendanceEditing = true }) { Text("Upravit") }
                    }
                }
            } else if (dayConfirmed) {
                SectionCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.upravujes_dochazku),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { attendanceEditing = false }) { Text("Hotovo") }
                    }
                }
            } else {
                SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        stringResource(R.string.vyuka_skoncila),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        stringResource(R.string.nemusis_prochazet_kazdou_hodinu_potvrd_pritomnos),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    FilledTonalButton(
                        onClick = onMarkDayPresent,
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cely_den_pritomen))
                    }
                }
            }
        }
        if (activities.isNotEmpty()) {
            SectionTitle(
                title = stringResource(R.string.krouzky_a_aktivity),
                trailing = "${activities.size} ${pluralActivities(activities.size)}",
                action = {
                    IconButton(onClick = onAddActivity) {
                        Icon(Icons.Rounded.Groups, contentDescription = stringResource(R.string.pridat_aktivitu))
                    }
                },
            )
            activities.forEach { activity ->
                ActivityCard(activity = activity, onClick = { onOpenActivity(activity) })
            }
        }
        if (normal) {
            Text(
                stringResource(R.string.bezny_rozvrh_pro_tento_den_plati_volno),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (examsToday.isNotEmpty()) {
            SectionTitle(stringResource(R.string.pisemky_v_tento_den))
            examsToday.forEach { exam ->
                ExamCard(
                    exam = exam,
                    subject = state.subject(exam.subjectId),
                    lesson = attached.firstOrNull { it.exam.id == exam.id }?.lesson,
                    lessonRange = ScheduleEngine.lessonRange(state, date, exam.lessonId),
                    dragState = dragState,
                    onEdit = { onOpenExam(exam) },
                    onGrade = { onGradeExam(exam) },
                    onDelete = { onDeleteExam(exam) },
                )
            }
        }
        SectionTitle(
            title = stringResource(R.string.domaci_ukoly),
            trailing = if (homeworkToday.isEmpty()) null else "${homeworkToday.size} ${pluralHomework(homeworkToday.size)}",
            action = if (hasSubjects) {
                {
                    TextButton(onClick = onAddHomework) { Text(stringResource(R.string.pridat_ukol)) }
                }
            } else {
                null
            },
        )
        if (homeworkToday.isEmpty()) {
            Text(
                stringResource(R.string.zatim_zadny_domaci_ukol_pridej_ho_k_hodine_a_pri),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            attachedHomework.forEach { attachedItem ->
                val item = attachedItem.homework
                HomeworkCard(
                    homework = item,
                    subject = state.subject(item.subjectId),
                    lesson = attachedItem.lesson,
                    lessonRange = attachedItem.lesson?.let {
                        ScheduleEngine.lessonRange(state, date, it)
                    },
                    onEdit = { onEditHomework(item) },
                    onToggle = { onToggleHomework(item) },
                    onDelete = { onDeleteHomework(item) },
                )
            }
        }
    }
}

@Composable
private fun HolidayCardContent(
    name: String,
    from: String,
    to: String,
    onShowNormal: () -> Unit,
) {
    val fromText = ScheduleEngine.parseDate(from)?.let(ScheduleEngine::formattedDateShort) ?: from
    val toText = ScheduleEngine.parseDate(to)?.let(ScheduleEngine::formattedDateShort) ?: to
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Rounded.BeachAccess,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Tag("Volno · $fromText – $toText")
            Spacer(Modifier.height(6.dp))
            Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
    Text(
        stringResource(R.string.uzij_si_volno_pro_tento_den_nejsou_naplanovane_z),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp),
    )
    TextButton(onClick = onShowNormal, modifier = Modifier.padding(top = 4.dp)) {
        Text(stringResource(R.string.zobrazit_bezny_rozvrh))
    }
}
