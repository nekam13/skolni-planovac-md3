package cz.skolnicek.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.documentfile.provider.DocumentFile
import cz.skolnicek.app.SkolnicekApp
import cz.skolnicek.app.data.model.Activity
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.AttendanceRecord
import cz.skolnicek.app.data.model.AttendanceScope
import cz.skolnicek.app.data.model.AttendanceSettings
import cz.skolnicek.app.data.model.AttendanceStatus
import cz.skolnicek.app.data.model.BackupCodec
import cz.skolnicek.app.data.model.BackupValidation
import cz.skolnicek.app.data.model.Exam
import cz.skolnicek.app.data.model.Grade
import cz.skolnicek.app.data.model.Holiday
import cz.skolnicek.app.data.model.Homework
import cz.skolnicek.app.data.model.Lesson
import cz.skolnicek.app.data.model.LessonChange
import cz.skolnicek.app.data.model.NotificationSettings
import cz.skolnicek.app.data.model.ReportGrade
import cz.skolnicek.app.data.model.ResolvedLesson
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.model.SchoolPeriods
import cz.skolnicek.app.data.model.Subject
import cz.skolnicek.app.data.model.SubjectSort
import cz.skolnicek.app.data.prefs.AccentChoice
import cz.skolnicek.app.data.prefs.ThemeMode
import cz.skolnicek.app.data.prefs.UserSettings
import cz.skolnicek.app.data.sync.PairingFile
import cz.skolnicek.app.data.sync.SyncResult
import cz.skolnicek.app.data.sync.SyncStatus
import cz.skolnicek.app.notify.Notifications
import cz.skolnicek.app.pdf.SchedulePdfExporter
import cz.skolnicek.app.util.BoundedText
import cz.skolnicek.app.util.FileTooLargeException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.random.Random

data class UndoEvent(
    val message: String,
    val actionLabel: String = "Zpět",
    val onUndo: suspend () -> Unit,
)

data class UiState(
    val state: AppState = AppState(),
    val demoPresent: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val syncStatus: SyncStatus = SyncStatus(),
    val selectedDate: LocalDate = LocalDate.now(),
    val weekStart: LocalDate = ScheduleEngine.weekStart(LocalDate.now()),
    val showHolidaySchedule: Boolean = false,
    val onboardingDone: Boolean = true,
    val loaded: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as SkolnicekApp).container
    private val repository = container.repository
    private val prefs = container.prefs
    private val syncManager = container.syncManager
    private val appContext = application.applicationContext

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _weekStart = MutableStateFlow(ScheduleEngine.weekStart(LocalDate.now()))
    private val _showHolidaySchedule = MutableStateFlow(false)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    private val _undoEvents = MutableSharedFlow<UndoEvent>(extraBufferCapacity = 8)

    val messages: SharedFlow<String> = _messages.asSharedFlow()
    val undoEvents: SharedFlow<UndoEvent> = _undoEvents.asSharedFlow()

    var requestNotificationPermission: (() -> Unit)? = null

    val uiState: StateFlow<UiState> = combine(
        repository.state,
        repository.demoPresent,
        prefs.settings,
        syncManager.status,
        combine(_selectedDate, _weekStart, _showHolidaySchedule) { date, week, show ->
            Triple(date, week, show)
        },
    ) { state, demo, settings, sync, (date, week, show) ->
        UiState(
            state = state,
            demoPresent = demo,
            settings = settings,
            syncStatus = sync,
            selectedDate = date,
            weekStart = week,
            showHolidaySchedule = show,
            onboardingDone = settings.onboardingDone,
            loaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(state = repository.state.value),
    )

    // ------------------------------------------------------------------ navigace v kalendáři

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        _showHolidaySchedule.value = false
    }

    fun today() {
        val now = LocalDate.now()
        _selectedDate.value = now
        _weekStart.value = ScheduleEngine.weekStart(now)
        _showHolidaySchedule.value = false
    }

    fun previousWeek() = shiftWeek(-7)

    fun nextWeek() = shiftWeek(7)

    private fun shiftWeek(days: Long) {
        val newStart = _weekStart.value.plusDays(days)
        val offset = ChronoUnit.DAYS.between(newStart, _selectedDate.value).coerceAtLeast(0)
        _weekStart.value = newStart
        _selectedDate.value = newStart.plusDays(offset)
        _showHolidaySchedule.value = false
    }

    fun showNormalSchedule() {
        _showHolidaySchedule.value = true
    }

    // ------------------------------------------------------------------ písemky

    fun saveExam(exam: Exam) = action {
        repository.saveExam(exam)
        val saved = repository.state.value.exams.firstOrNull { it.id == exam.id }
        if (saved?.lessonId != null) "Písemka je navázaná na hodinu." else "Písemka uložena · předmět ten den nemá hodinu."
    }

    fun deleteExam(examId: String) = action {
        val exam = repository.state.value.exams.firstOrNull { it.id == examId }
        repository.deleteExam(examId)
        if (exam != null) {
            _undoEvents.emit(UndoEvent("Písemka smazána.") { repository.saveExam(exam) })
            null
        } else {
            "Písemka smazána."
        }
    }

    fun finishExam(exam: Exam, grade: Grade) = action {
        repository.finishExam(exam.id, grade)
        "Písemka uzavřena a známka připsána."
    }

    // ------------------------------------------------------------------ domácí úkoly

    fun saveHomework(homework: Homework) = action {
        repository.saveHomework(homework)
        if (homework.lessonId != null) "Domácí úkol je navázaný na hodinu." else "Domácí úkol uložen."
    }

    fun toggleHomework(homeworkId: String) = action {
        repository.toggleHomework(homeworkId)
        "Domácí úkol upraven."
    }

    fun deleteHomework(homeworkId: String) = action {
        val homework = repository.state.value.homework.firstOrNull { it.id == homeworkId }
        repository.deleteHomework(homeworkId)
        if (homework != null) {
            _undoEvents.emit(UndoEvent("Domácí úkol smazán.") { repository.saveHomework(homework) })
            null
        } else {
            "Domácí úkol smazán."
        }
    }

    // ------------------------------------------------------------------ známky a předměty

    fun saveGrade(grade: Grade) = action {
        repository.saveGrade(grade)
        "Známka přidána."
    }

    fun deleteGrade(gradeId: String) = action {
        val grade = repository.state.value.grades.firstOrNull { it.id == gradeId }
        repository.deleteGrade(gradeId)
        if (grade != null) {
            _undoEvents.emit(UndoEvent("Známka smazána.") { repository.saveGrade(grade) })
            null
        } else {
            "Známka smazána."
        }
    }

    fun saveSubject(subject: Subject) = action {
        val exists = repository.state.value.subjects.any { it.id == subject.id }
        repository.saveSubject(subject)
        if (exists) "Předmět upraven." else "Předmět přidán."
    }

    fun deleteSubject(subject: Subject) = action {
        repository.deleteSubject(subject.id)
        "Předmět a jeho data byla smazána."
    }

    // ------------------------------------------------------------------ absence a vysvědčení

    fun saveAttendanceSettings(enabled: Boolean, scope: AttendanceScope, threshold: Int) = action {
        repository.saveAttendanceSettings(
            AttendanceSettings(
                enabled = enabled,
                scope = scope,
                thresholdPercent = threshold.coerceIn(0, 100),
            ),
        )
        if (enabled) "Sledování absence je zapnuté." else "Sledování absence je vypnuté."
    }

    fun saveAttendance(record: AttendanceRecord) = action {
        repository.saveAttendance(record)
        "Docházka uložena."
    }

    fun setLessonAttendance(date: LocalDate, lesson: ResolvedLesson, status: AttendanceStatus?) = action {
        repository.setLessonAttendance(date, lesson, status)
        if (status == null) "Záznam absence odstraněn." else "Docházka uložena."
    }

    fun planAttendance(
        from: LocalDate,
        to: LocalDate,
        subjectId: String?,
        slot: Int?,
        note: String,
    ) = action {
        repository.planAttendance(from, to, subjectId, slot, note)
        "Plánovaná absence byla zapsána do rozvrhu."
    }

    fun markDayPresent(date: LocalDate) = action {
        val count = repository.markDayPresent(date)
        if (count == 0) {
            "Docházka už byla vyplněná."
        } else {
            "Přítomnost potvrzena u $count ${if (count == 1) "hodiny" else "hodin"}."
        }
    }

    fun deleteAttendance(record: AttendanceRecord) = action {
        repository.deleteAttendance(record.id)
        _undoEvents.emit(UndoEvent("Záznam absence smazán.") { repository.saveAttendance(record) })
        null
    }

    fun saveReportGrade(report: ReportGrade) = action {
        repository.saveReportGrade(report)
        "Výsledná známka z vysvědčení uložena."
    }

    fun deleteReportGrade(id: String) = action {
        repository.deleteReportGrade(id)
        "Výsledná známka odstraněna."
    }

    // ------------------------------------------------------------------ rozvrh

    fun saveLessonChange(date: LocalDate, change: LessonChange, extra: Boolean) = action {
        repository.saveLessonChange(date, change, extra)
        if (extra) "Mimořádná hodina přidána." else "Změna platí jen pro tento den."
    }

    fun resetLessonChange(date: LocalDate, sourceId: String) = action {
        repository.resetLessonChange(date, sourceId)
        "Hodina je zpět ve výchozím stavu."
    }

    fun deleteExtraLesson(date: LocalDate, extraId: String) = action {
        repository.deleteExtraLesson(date, extraId)
        "Mimořádná hodina smazána."
    }

    fun saveDefaultDay(weekday: Int, lessons: List<Lesson>) = action {
        repository.saveDefaultDay(weekday, lessons)
        "Výchozí rozvrh uložen."
    }

    fun moveLesson(date: LocalDate, sourceId: String, targetId: String) = action {
        repository.moveLesson(date, sourceId, targetId)
        "Hodina přesunuta jen pro tento den."
    }

    // ------------------------------------------------------------------ aktivity

    fun saveActivity(activity: Activity) = action {
        val exists = repository.state.value.activities.any { it.id == activity.id }
        repository.saveActivity(activity)
        if (exists) "Aktivita upravena." else "Aktivita přidána do rozvrhu."
    }

    fun deleteActivity(activity: Activity) = action {
        repository.deleteActivity(activity.id)
        _undoEvents.emit(UndoEvent("Aktivita smazána.") { repository.saveActivity(activity) })
        null
    }

    fun moveExam(examId: String, date: LocalDate, lessonKey: String? = null) = action {
        repository.moveExam(examId, date, lessonKey)
        val exam = repository.state.value.exams.firstOrNull { it.id == examId }
        if (exam?.lessonId != null) "Písemka přesunuta k vyučovací hodině." else "Písemka přesunuta, ale předmět ten den nemá hodinu."
    }

    // ------------------------------------------------------------------ volno a nastavení

    fun addHoliday(holiday: Holiday) = action {
        if (holiday.from > holiday.to) {
            "Datum „od“ nemůže být po datu „do“."
        } else {
            repository.addHoliday(holiday)
            "Volno přidáno do kalendáře."
        }
    }

    fun applyCzechCalendar(regionId: String, turnus: Int? = null) = action {
        repository.applyCzechCalendar(regionId, turnus)
        val label = cz.skolnicek.app.data.model.CzechCalendar.regionLabel(regionId).orEmpty()
        val selectedTurnus = repository.state.value.settings.springTurnus
        val count = repository.state.value.holidays.count {
            it.source == cz.skolnicek.app.data.model.CzechCalendar.SOURCE
        }
        "Svátky a prázdniny pro $label, turnus $selectedTurnus, jsou načtené offline ($count záznamů)."
    }

    fun deleteHoliday(holiday: Holiday) = action {
        repository.deleteHoliday(holiday)
        "Volno odstraněno."
    }

    fun saveSchoolSettings(
        schoolYearEnd: String,
        semesterBreak: String,
        bells: List<cz.skolnicek.app.data.model.Bell>,
    ) = action {
        repository.saveSchoolSettings(schoolYearEnd, semesterBreak, bells)
        "Nastavení zvonění a pololetí uloženo."
    }

    fun switchSemester(semester: Int) = action {
        repository.switchSemester(semester)
        "Přepnuto na ${SchoolPeriods.semesterLabel(semester)}. Známky předchozího pololetí zůstaly v archivu."
    }

    fun startNewSchoolYear(
        carrySubjects: Boolean,
        carryBells: Boolean,
        carrySchedule: Boolean,
    ) = action {
        repository.startNewSchoolYear(carrySubjects, carryBells, carrySchedule)
        "Nový školní rok zahájen. Staré známky zůstaly v archivu."
    }

    fun setNotifications(enabled: Boolean, lead: Int, hour: Int) = action {
        repository.saveNotifications(
            NotificationSettings(
                enabled = enabled,
                lessonLead = lead.coerceIn(0, 60),
                testReminderHour = hour.coerceIn(0, 23),
            ),
        )
        if (enabled) {
            if (!Notifications.hasPermission(appContext)) requestNotificationPermission?.invoke()
            "Upozornění uložena."
        } else {
            "Upozornění vypnuta."
        }
    }

    fun onNotificationPermission(granted: Boolean) {
        viewModelScope.launch {
            prefs.markNotificationsAsked()
            if (granted) {
                _messages.emit("Upozornění jsou povolena.")
            } else {
                repository.saveNotifications(
                    repository.state.value.settings.notifications.copy(enabled = false),
                )
                _messages.emit("Bez povolení systém nedovolí upozornění zobrazit.")
            }
        }
    }

    fun testNotification() {
        if (!Notifications.hasPermission(appContext)) {
            requestNotificationPermission?.invoke()
            viewModelScope.launch { _messages.emit("Nejprve povol upozornění.") }
            return
        }
        Notifications.post(
            appContext,
            Notifications.CHANNEL_LESSONS,
            "test-${System.currentTimeMillis()}",
            appContext.getString(cz.skolnicek.app.R.string.notification_test_title),
            appContext.getString(cz.skolnicek.app.R.string.notification_test_body),
        )
        viewModelScope.launch { _messages.emit("Zkušební upozornění odesláno.") }
    }

    // ------------------------------------------------------------------ vzorová data

    fun clearDemo() = action {
        repository.clearDemoData()
        "Vzorová data smazána. Máš čistý prostor pro vlastní rozvrh."
    }

    fun resetAll() = action {
        repository.resetAll()
        "Všechna data byla smazána."
    }

    fun seedDemo() = action {
        repository.seedDemoData()
        "Ukázková data jsou připravena."
    }

    // ------------------------------------------------------------------ vzhled

    fun setSubjectSort(sort: SubjectSort) {
        viewModelScope.launch { prefs.setSubjectSort(sort) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setAccent(accent: AccentChoice) {
        viewModelScope.launch {
            prefs.setDynamicColor(accent == AccentChoice.DYNAMIC)
            prefs.setAccent(accent)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            val wasDynamic = prefs.current().accent == AccentChoice.DYNAMIC
            prefs.setDynamicColor(enabled)
            if (enabled) {
                prefs.setAccent(AccentChoice.DYNAMIC)
            } else if (wasDynamic) {
                prefs.setAccent(AccentChoice.TEAL)
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { prefs.setOnboardingDone(true) }
    }

    fun restartOnboarding() {
        viewModelScope.launch { prefs.setOnboardingDone(false) }
    }

    // ------------------------------------------------------------------ soubory

    fun exportBackup(uri: Uri) = action {
        val text = BackupCodec.encode(repository.state.value)
        writeText(uri, text)
        "Záloha uložena."
    }

    fun exportSchedulePdf(uri: Uri, weekStart: LocalDate) = action {
        val bytes = SchedulePdfExporter.render(repository.state.value, weekStart)
        writeBytes(uri, bytes)
        "Rozvrh uložen do PDF."
    }

    /** Připraví PDF v cache a vrátí URI pro Androidí sdílení. */
    suspend fun prepareSchedulePdf(weekStart: LocalDate): Uri? = withContext(Dispatchers.IO) {
        try {
            val file = SchedulePdfExporter.writeToCache(appContext, repository.state.value, weekStart)
            SchedulePdfExporter.uriFor(appContext, file)
        } catch (error: Exception) {
            android.util.Log.e("Skolnicek", "PDF se nepodařilo vytvořit", error)
            _messages.emit("PDF se nepodařilo vytvořit.")
            null
        }
    }

    fun importBackup(uri: Uri) = action {
        val text = readText(uri)
        when (val result = BackupCodec.validate(text)) {
            is BackupValidation.Valid -> {
                repository.importState(result.state)
                "Záloha byla úspěšně obnovena."
            }
            is BackupValidation.Invalid -> "Import se nezdařil: ${result.errors.first()}"
        }
    }

    /** Načte jen rozvrh a předměty; známky, písemky a pololetí zůstanou beze změny. */
    fun importSchedule(uri: Uri) = action {
        val text = readText(uri)
        when (val result = BackupCodec.validateSchedule(text)) {
            is BackupValidation.Valid -> {
                repository.importSchedule(result.state)
                val state = repository.state.value
                "Rozvrh načten: ${state.schedule.size} hodin, ${state.subjects.size} předmětů. Známky a písemky zůstaly zachované."
            }
            is BackupValidation.Invalid -> "Import rozvrhu se nezdařil: ${result.errors.first()}"
        }
    }

    fun exportPairing(uri: Uri, code: String) = action {
        writeText(uri, PairingFile.encode(repository.state.value, code))
        "Párovací soubor uložen."
    }

    fun importPairing(uri: Uri, code: String) = action {
        val text = readText(uri)
        when (val pairing = PairingFile.verify(text, code)) {
            PairingFile.Result.MissingCode -> "Vybraný soubor neobsahuje párovací kód."
            PairingFile.Result.CodeMismatch -> "Párovací kód nesouhlasí s vybraným souborem."
            PairingFile.Result.Tampered ->
                "Obsah párovacího souboru byl po uložení změněn. Soubor nepoužívej a vytvoř nový."
            PairingFile.Result.Invalid -> "Vybraný soubor není platný párovací soubor."
            is PairingFile.Result.Valid -> when (val result = BackupCodec.validate(pairing.json)) {
                is BackupValidation.Valid -> {
                    repository.importState(result.state)
                    "Data z druhého zařízení byla načtena."
                }
                is BackupValidation.Invalid -> "Import se nezdařil: ${result.errors.first()}"
            }
        }
    }

    fun newPairingCode(): String = Random.nextInt(100_000, 1_000_000).toString()

    // ------------------------------------------------------------------ synchronizace

    fun attachSyncDocument(uri: Uri) = action {
        val name = DocumentFile.fromSingleUri(appContext, uri)?.name ?: uri.lastPathSegment
        syncManager.attachDocument(uri, name)
        syncMessage(syncManager.status.value)
    }

    fun attachSyncFolder(uri: Uri) = action {
        syncManager.attachFolder(uri)
        syncMessage(syncManager.status.value)
    }

    fun disconnectSync() = action {
        syncManager.disconnect()
        "Synchronizace odpojena. Data zůstávají jen v tomto zařízení."
    }

    fun syncNow() = action {
        val result = syncManager.sync()
        syncMessage(syncManager.status.value, result)
    }

    fun keepLocal() = action {
        val result = syncManager.sync(preferLocal = true)
        syncMessage(syncManager.status.value, result)
    }

    fun loadRemote() = action {
        val result = syncManager.applyRemoteManually()
        syncMessage(syncManager.status.value, result)
    }

    private fun syncMessage(status: SyncStatus, result: SyncResult? = null): String = when (result) {
        SyncResult.WROTE_LOCAL -> "Data z tohoto zařízení byla zapsána do souboru."
        SyncResult.PULLED_REMOTE -> "Načtena novější data ze sdíleného souboru."
        SyncResult.UP_TO_DATE -> "Data jsou synchronizovaná."
        SyncResult.NO_FILE -> "Nejprve vyber soubor nebo složku pro synchronizaci."
        SyncResult.CONFLICT -> "Soubor i zařízení mají novější změny. Vyber, kterou verzi ponechat."
        SyncResult.ERROR -> status.message ?: "Se souborem se nepodařilo pracovat."
        null -> when (status.state) {
            cz.skolnicek.app.data.sync.SyncState.ERROR -> status.message ?: "Se souborem se nepodařilo pracovat."
            cz.skolnicek.app.data.sync.SyncState.CONFLICT -> "Soubor i zařízení mají novější změny. Vyber, kterou verzi ponechat."
            cz.skolnicek.app.data.sync.SyncState.LOCAL_ONLY -> "Nejprve vyber soubor nebo složku pro synchronizaci."
            else -> "Synchronizováno."
        }
    }

    // ------------------------------------------------------------------ pomocné

    private fun action(block: suspend () -> String?) {
        viewModelScope.launch {
            try {
                block()?.let { _messages.emit(it) }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.e("Skolnicek", "Akce selhala", error)
                _messages.emit(
                    when (error) {
                        is FileTooLargeException -> error.message ?: "Soubor je příliš velký."
                        is SecurityException -> "K souboru nemám potřebné oprávnění."
                        is java.io.IOException -> "Soubor se nepodařilo přečíst nebo zapsat."
                        is IllegalArgumentException ->
                            error.message?.takeIf { it.isNotBlank() } ?: "Data nejsou platná."
                        else -> "Akci se nepodařilo dokončit. Zkus to znovu."
                    },
                )
            }
        }
    }

    private suspend fun readText(uri: Uri): String = withContext(Dispatchers.IO) {
        appContext.contentResolver.openInputStream(uri)?.use { BoundedText.read(it) }
            ?: throw IllegalStateException("Soubor nelze přečíst.")
    }

    private suspend fun writeText(uri: Uri, text: String) = writeBytes(uri, text.toByteArray(Charsets.UTF_8))

    private suspend fun writeBytes(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val stream = appContext.contentResolver.openOutputStream(uri, "wt")
            ?: appContext.contentResolver.openOutputStream(uri, "w")
            ?: throw IllegalStateException("Soubor nelze otevřít pro zápis.")
        stream.use { it.write(bytes) }
    }

    fun newId(): String = UUID.randomUUID().toString()
}
