package cz.skolnicek.app.ui.screens

import cz.skolnicek.app.ui.pluralSubjects
import cz.skolnicek.app.ui.pluralGrades
import cz.skolnicek.app.R

import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.AttendanceEngine
import cz.skolnicek.app.data.model.AttendanceRecord
import cz.skolnicek.app.data.model.AttendanceSummary
import cz.skolnicek.app.data.model.Grade
import cz.skolnicek.app.data.model.GradeAnalytics
import cz.skolnicek.app.data.model.Grades
import cz.skolnicek.app.data.model.ReportGrade
import cz.skolnicek.app.data.model.SchoolPeriods
import cz.skolnicek.app.data.model.Subject
import cz.skolnicek.app.data.model.SubjectSort
import cz.skolnicek.app.data.model.SubjectSorting
import cz.skolnicek.app.data.model.TrendBucket
import cz.skolnicek.app.data.model.TrendPeriod
import cz.skolnicek.app.ui.MainViewModel
import cz.skolnicek.app.ui.UiState
import cz.skolnicek.app.ui.components.AttendanceHeatmap
import cz.skolnicek.app.ui.components.AttendanceSummaryBlock
import cz.skolnicek.app.ui.components.ConfirmDialog
import cz.skolnicek.app.ui.components.DailyQuoteFooter
import cz.skolnicek.app.ui.components.EmptyState
import cz.skolnicek.app.ui.components.ExpandableFabMenu
import cz.skolnicek.app.ui.components.FabScrim
import cz.skolnicek.app.ui.components.ExpressiveBadge
import cz.skolnicek.app.ui.components.FabMenuAction
import cz.skolnicek.app.ui.components.GradeTrendChart
import cz.skolnicek.app.ui.components.PageHeader
import cz.skolnicek.app.ui.components.SectionCard
import cz.skolnicek.app.ui.components.SectionTitle
import cz.skolnicek.app.ui.components.SubjectMark
import cz.skolnicek.app.ui.components.Tag
import cz.skolnicek.app.ui.components.expressiveShape
import cz.skolnicek.app.ui.components.tabular
import cz.skolnicek.app.ui.dialogs.AttendanceRecordDialog
import cz.skolnicek.app.ui.dialogs.GradeDialog
import cz.skolnicek.app.ui.dialogs.PlannedAbsenceDialog
import cz.skolnicek.app.ui.dialogs.SubjectDialog
import java.time.LocalDate
import java.util.UUID

@Composable
fun SubjectsScreen(ui: UiState, viewModel: MainViewModel, wide: Boolean = false) {
    val state = ui.state
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = state.subjects.firstOrNull { it.id == selectedId }

    BackHandler(enabled = selectedId != null) { selectedId = null }

    LaunchedEffect(state.subjects, selectedId) {
        if (selectedId != null && selected == null) selectedId = null
    }

    var gradeOpen by remember { mutableStateOf(false) }
    var gradeSubject by remember { mutableStateOf<String?>(null) }
    var gradeBeingEdited by remember { mutableStateOf<Grade?>(null) }
    var subjectOpen by remember { mutableStateOf(false) }
    var subjectBeingEdited by remember { mutableStateOf<Subject?>(null) }
    var deleteGrade by remember { mutableStateOf<Grade?>(null) }
    var deleteSubject by remember { mutableStateOf<Subject?>(null) }
    var attendanceEdit by remember { mutableStateOf<AttendanceRecord?>(null) }
    var plannedOpen by remember { mutableStateOf(false) }

    val detail: @Composable (Subject, Boolean) -> Unit = { subject, compact ->
        SubjectDetail(
            state = state,
            subject = subject,
            compact = compact,
            onBack = { selectedId = null },
            onEditSubject = {
                subjectBeingEdited = subject
                subjectOpen = true
            },
            onDeleteSubject = { deleteSubject = subject },
            onAddGrade = {
                gradeBeingEdited = null
                gradeSubject = subject.id
                gradeOpen = true
            },
            onEditGrade = {
                gradeBeingEdited = it
                gradeSubject = subject.id
                gradeOpen = true
            },
            onDeleteGrade = { deleteGrade = it },
            onSaveSimulated = { simulated ->
                simulated.forEach { sim ->
                    viewModel.saveGrade(
                        Grade(
                            id = UUID.randomUUID().toString(),
                            subjectId = subject.id,
                            value = sim.value,
                            weight = sim.weight,
                            date = LocalDate.now().toString(),
                        ),
                    )
                }
            },
            onSaveReport = { semester, value ->
                val existing = state.currentReportGrades.firstOrNull {
                    it.subjectId == subject.id && it.semester == semester
                }
                viewModel.saveReportGrade(
                    ReportGrade(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        subjectId = subject.id,
                        semester = semester,
                        value = value,
                        note = existing?.note.orEmpty(),
                        schoolYear = state.settings.schoolYear,
                    ),
                )
            },
            onDeleteReport = { semester ->
                state.currentReportGrades.firstOrNull {
                    it.subjectId == subject.id && it.semester == semester
                }?.let { viewModel.deleteReportGrade(it.id) }
            },
            onEditAttendance = { attendanceEdit = it },
            onPlanAttendance = { plannedOpen = true },
        )
    }

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(0.44f).fillMaxHeight()) {
                SubjectsOverview(
                    state = state,
                    selectedId = selectedId,
                    sort = ui.settings.subjectSort,
                    onSortChange = viewModel::setSubjectSort,
                    onSelect = { selectedId = it },
                    onAddSubject = {
                        subjectBeingEdited = null
                        subjectOpen = true
                    },
                    onAddGrade = {
                        gradeBeingEdited = null
                        gradeSubject = it
                        gradeOpen = true
                    },
                    onAddAbsence = { plannedOpen = true },
                )
            }
            Box(Modifier.weight(0.56f).fillMaxHeight()) {
                if (selected == null) {
                    EmptyDetail(
                        onAddSubject = if (state.subjects.isEmpty()) {
                            {
                                subjectBeingEdited = null
                                subjectOpen = true
                            }
                        } else {
                            null
                        },
                    )
                } else {
                    detail(selected, false)
                }
            }
        }
    } else if (selected == null) {
        SubjectsOverview(
            state = state,
            selectedId = selectedId,
            sort = ui.settings.subjectSort,
            onSortChange = viewModel::setSubjectSort,
            onSelect = { selectedId = it },
            onAddSubject = {
                subjectBeingEdited = null
                subjectOpen = true
            },
            onAddGrade = {
                gradeBeingEdited = null
                gradeSubject = it
                gradeOpen = true
            },
            onAddAbsence = { plannedOpen = true },
        )
    } else {
        detail(selected, true)
    }

    if (gradeOpen) {
        GradeDialog(
            exam = null,
            initialSubjectId = gradeSubject,
            defaultDate = ui.selectedDate,
            subjects = state.subjects,
            grade = gradeBeingEdited,
            onDismiss = {
                gradeOpen = false
                gradeBeingEdited = null
            },
            onSave = { grade ->
                viewModel.saveGrade(grade)
                gradeOpen = false
                gradeBeingEdited = null
            },
            onDelete = gradeBeingEdited?.let { item ->
                {
                    deleteGrade = item
                    gradeOpen = false
                    gradeBeingEdited = null
                }
            },
        )
    }

    if (subjectOpen) {
        SubjectDialog(
            subject = subjectBeingEdited,
            onDismiss = { subjectOpen = false },
            onSave = {
                viewModel.saveSubject(it)
                subjectOpen = false
            },
            onDelete = subjectBeingEdited?.let { subject ->
                {
                    deleteSubject = subject
                    subjectOpen = false
                }
            },
        )
    }

    if (plannedOpen) {
        PlannedAbsenceDialog(
            state = state,
            defaultDate = ui.selectedDate,
            onDismiss = { plannedOpen = false },
            onSave = { from, to, subjectId, slot, note ->
                viewModel.planAttendance(from, to, subjectId, slot, note)
                plannedOpen = false
            },
        )
    }

    attendanceEdit?.let { record ->
        AttendanceRecordDialog(
            record = record,
            subjectName = state.subjectName(record.subjectId),
            onDismiss = { attendanceEdit = null },
            onSave = {
                viewModel.saveAttendance(it)
                attendanceEdit = null
            },
            onDelete = {
                viewModel.deleteAttendance(it)
                attendanceEdit = null
            },
        )
    }

    deleteGrade?.let { grade ->
        ConfirmDialog(
            title = stringResource(R.string.smazat_znamku),
            text = stringResource(
                R.string.znamka_bude_odstranena,
                "${grade.value}${if (grade.star) "*" else ""}",
            ),
            confirmLabel = "Smazat",
            destructive = true,
            onConfirm = {
                viewModel.deleteGrade(grade.id)
                deleteGrade = null
            },
            onDismiss = { deleteGrade = null },
        )
    }

    deleteSubject?.let { subject ->
        val grades = state.grades.count { it.subjectId == subject.id }
        val exams = state.exams.count { it.subjectId == subject.id }
        val homework = state.homework.count { it.subjectId == subject.id }
        val attendance = state.attendance.count { it.subjectId == subject.id }
        ConfirmDialog(
            title = stringResource(R.string.smazat_predmet_2),
            text = stringResource(R.string.opravdu_smazat_predmet_1_s_vcetne_2_s_znamek_3_s, subject.name, grades, exams) +
                stringResource(R.string.t_1_s_domacich_ukolu_a_2_s_zaznamu_dochazky, homework, attendance),
            confirmLabel = stringResource(R.string.smazat_predmet),
            destructive = true,
            onConfirm = {
                viewModel.deleteSubject(subject)
                selectedId = null
                deleteSubject = null
            },
            onDismiss = { deleteSubject = null },
        )
    }
}

@Composable
private fun subjectSortLabel(sort: SubjectSort): String = when (sort) {
    SubjectSort.NAME -> stringResource(R.string.nazev)
    SubjectSort.AVERAGE -> stringResource(R.string.prumer)
    SubjectSort.ABSENCE -> stringResource(R.string.absence)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectsOverview(
    state: AppState,
    selectedId: String?,
    sort: SubjectSort,
    onSortChange: (SubjectSort) -> Unit,
    onSelect: (String) -> Unit,
    onAddSubject: () -> Unit,
    onAddGrade: (String?) -> Unit,
    onAddAbsence: () -> Unit,
) {
    val currentGrades = state.currentGrades
    val overall = remember(currentGrades) { Grades.weightedAverage(currentGrades) }
    var trendPeriod by rememberSaveable { mutableStateOf(TrendPeriod.SEMESTER.name) }
    val period = TrendPeriod.entries.firstOrNull { it.name == trendPeriod } ?: TrendPeriod.SEMESTER
    var filterSubjectId by rememberSaveable { mutableStateOf<String?>(null) }
    val filteredGrades = remember(currentGrades, filterSubjectId) {
        currentGrades.filter { filterSubjectId == null || it.subjectId == filterSubjectId }
    }
    val buckets = remember(filteredGrades, period) {
        GradeAnalytics.trend(filteredGrades, period, LocalDate.now(), null)
    }
    val filteredAverage = remember(filteredGrades) { Grades.weightedAverage(filteredGrades) }
    val sortedSubjects = remember(state.subjects, state.currentGrades, state.currentAttendance, sort) {
        SubjectSorting.sort(state, sort)
    }
    val attendanceSummary = remember(state.currentAttendance, state.settings.attendance, state.schedule) {
        if (state.settings.attendance.enabled) AttendanceEngine.summary(state, null) else null
    }
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = fabExpanded) { fabExpanded = false }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("subjects-list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                PageHeader(
                    title = stringResource(R.string.predmety),
                    eyebrow = SchoolPeriods.label(state.settings),
                    subtitle = stringResource(R.string.prumery_vyvoj_a_absence_na_jednom_miste),
                    compact = true,
                )
            }
            item {
                OverallAverageCard(
                    overall = overall,
                    gradeCount = currentGrades.size,
                    subjectCount = state.subjects.size,
                )
            }
            item {
                SummaryPager(
                    state = state,
                    currentGrades = currentGrades,
                    overall = overall,
                    filteredAverage = filteredAverage,
                    attendanceSummary = attendanceSummary,
                    period = period,
                    onPeriodChange = { trendPeriod = it.name },
                    filterSubjectId = filterSubjectId,
                    onFilterChange = { filterSubjectId = it },
                    buckets = buckets,
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(
                        title = stringResource(R.string.predmety),
                        trailing = "${state.subjects.size} ${pluralSubjects(state.subjects.size)}",
                    )
                    if (state.subjects.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("subjects-sort"),
                        ) {
                            SubjectSort.entries.forEach { option ->
                                FilterChip(
                                    selected = option == sort,
                                    onClick = { onSortChange(option) },
                                    label = { Text(subjectSortLabel(option)) },
                                )
                            }
                        }
                    }
                }
            }
            if (state.subjects.isEmpty()) {
                item {
                    SectionCard {
                        EmptyState(
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            title = stringResource(R.string.pridej_prvni_predmet),
                            text = stringResource(R.string.ke_kazdemu_predmetu_muzes_psat_znamky_s_vahou_1),
                            actionLabel = stringResource(R.string.pridat_predmet),
                            onAction = onAddSubject,
                        )
                    }
                }
            } else {
                items(sortedSubjects, key = { it.id }) { subject ->
                    SubjectSummaryCard(
                        state = state,
                        subject = subject,
                        selected = selectedId == subject.id,
                        onClick = { onSelect(subject.id) },
                    )
                }
                item {
                    AddSubjectCard(onClick = onAddSubject)
                }
            }
            item { DailyQuoteFooter(state, Modifier.padding(end = 84.dp)) }
        }

        if (fabExpanded) FabScrim { fabExpanded = false }
        ExpandableFabMenu(
            expanded = fabExpanded,
            onExpandedChange = { fabExpanded = it },
            contentDescription = stringResource(R.string.pridat_znamku_nebo_absenci),
            actions = listOf(
                FabMenuAction(
                    label = stringResource(R.string.pridat_znamku),
                    icon = Icons.Rounded.Grade,
                    onClick = {
                        if (state.subjects.isEmpty()) onAddSubject() else onAddGrade(null)
                    },
                ),
                FabMenuAction(
                    label = stringResource(R.string.pridat_absenci),
                    icon = Icons.Rounded.EventBusy,
                    onClick = onAddAbsence,
                ),
            ),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun OverallAverageCard(
    overall: Double?,
    gradeCount: Int,
    subjectCount: Int,
) {
    SectionCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, expressiveShape(overall?.hashCode() ?: 5)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    Grades.formatAverage(overall),
                    style = MaterialTheme.typography.headlineSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.celkovy_vazeny_prumer), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "$gradeCount ${pluralGrades(gradeCount)} · $subjectCount ${pluralSubjects(subjectCount)}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SummaryPager(
    state: AppState,
    currentGrades: List<Grade>,
    overall: Double?,
    filteredAverage: Double?,
    attendanceSummary: AttendanceSummary?,
    period: TrendPeriod,
    onPeriodChange: (TrendPeriod) -> Unit,
    filterSubjectId: String?,
    onFilterChange: (String?) -> Unit,
    buckets: List<TrendBucket>,
) {
    val pageCount = if (attendanceSummary != null) 2 else 1
    val pagerState = rememberPagerState(pageCount = { pageCount })
    Column(Modifier.animateContentSize()) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().testTag("subjects-summary-pager"),
        ) { page ->
            if (page == 0) {
                GradeTrendCard(
                    state = state,
                    overall = overall,
                    filteredAverage = filteredAverage,
                    gradeCount = currentGrades.size,
                    period = period,
                    onPeriodChange = onPeriodChange,
                    filterSubjectId = filterSubjectId,
                    onFilterChange = onFilterChange,
                    buckets = buckets,
                    modifier = Modifier.heightIn(min = 360.dp),
                )
            } else {
                AttendanceOverviewCard(
                    state = state,
                    summary = attendanceSummary,
                    modifier = Modifier.heightIn(min = 360.dp),
                )
            }
        }
        if (pageCount > 1) {
            PagerDots(
                count = pageCount,
                current = pagerState.currentPage,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradeTrendCard(
    state: AppState,
    overall: Double?,
    filteredAverage: Double?,
    gradeCount: Int,
    period: TrendPeriod,
    onPeriodChange: (TrendPeriod) -> Unit,
    filterSubjectId: String?,
    onFilterChange: (String?) -> Unit,
    buckets: List<TrendBucket>,
    modifier: Modifier = Modifier,
) {
    SectionCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.vyvoj_znamek),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (filterSubjectId == null) {
                        "Celkem · $gradeCount ${pluralGrades(gradeCount)} · ${Grades.formatAverage(overall)}"
                    } else {
                        "${state.subjectName(filterSubjectId)} · ${Grades.formatAverage(filteredAverage)}"
                    },
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TrendPeriod.entries.forEach { option ->
                FilterChip(
                    selected = period == option,
                    onClick = { onPeriodChange(option) },
                    label = { Text(option.label) },
                )
            }
        }
        Row(
            modifier = Modifier
                .padding(top = 6.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = filterSubjectId == null,
                onClick = { onFilterChange(null) },
                label = { Text(stringResource(R.string.vse)) },
            )
            state.subjects.forEach { subject ->
                FilterChip(
                    selected = filterSubjectId == subject.id,
                    onClick = { onFilterChange(subject.id) },
                    label = { Text(subject.abbr) },
                )
            }
        }
        if (gradeCount < 2) {
            Text(
                stringResource(R.string.pro_graf_vyvoje_potrebujes_alespon_dve_znamky),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            GradeTrendChart(buckets, Modifier.padding(top = 4.dp), chartHeight = 96.dp)
        }
    }
}

@Composable
private fun AttendanceOverviewCard(
    state: AppState,
    summary: AttendanceSummary?,
    modifier: Modifier = Modifier,
) {
    SectionCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.EventBusy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.prehled_absence),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(R.string.oducene_hodiny_absence_a_poslednich_30_dni),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (summary != null) {
            AttendanceSummaryBlock(summary, Modifier.padding(top = 10.dp))
            AttendanceHeatmap(
                state = state,
                today = LocalDate.now(),
                days = 30,
                columns = 6,
                cellSize = 40.dp,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun PagerDots(count: Int, current: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .semantics { contentDescription = "Strana ${current + 1} z $count" },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val width by animateDpAsState(
                targetValue = if (index == current) 22.dp else 8.dp,
                label = "pager-dot-width",
            )
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = width, height = 8.dp)
                    .background(
                        if (index == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    ),
            )
        }
    }
}

@Composable
private fun AddSubjectCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveBadge(
                icon = Icons.Rounded.LibraryAdd,
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
                seed = 31,
            )
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.pridat_predmet), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.novy_predmet_znamky_a_vazeny_prumer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SubjectSummaryCard(
    state: AppState,
    subject: Subject,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val grades = state.currentGrades.filter { it.subjectId == subject.id }
    val average = remember(grades) { Grades.weightedAverage(grades) }
    val attendance = remember(state.currentAttendance, state.schedule, subject.id, state.settings.attendance) {
        if (state.settings.attendance.enabled) AttendanceEngine.summary(state, subject.id) else null
    }
    val report = state.currentReportGrades.firstOrNull {
        it.subjectId == subject.id && it.semester == state.settings.semester
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SubjectMark(subject)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(subject.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${grades.size} ${pluralGrades(grades.size)}" +
                            (report?.value?.let { stringResource(R.string.vysvedceni_1_s, it) } ?: ""),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        Grades.formatAverage(average),
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (average == null) stringResource(R.string.bez_prumeru) else stringResource(R.string.vazeny_prumer),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (attendance != null) {
                Tag(
                    AttendanceEngine.compactText(attendance),
                    container = if (attendance.overThreshold) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    content = if (attendance.overThreshold) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
            }
        }
    }
}
