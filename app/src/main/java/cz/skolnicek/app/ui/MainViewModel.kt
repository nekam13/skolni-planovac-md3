package cz.skolnicek.app.ui

import cz.skolnicek.app.R

import android.app.Application
import androidx.annotation.StringRes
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
import cz.skolnicek.app.data.model.HolidayCatalog
import cz.skolnicek.app.data.model.Holiday
import cz.skolnicek.app.data.model.Homework
import cz.skolnicek.app.data.model.Lesson
import cz.skolnicek.app.data.model.LessonChange
import cz.skolnicek.app.data.model.NotificationSettings
import cz.skolnicek.app.data.model.ReportGrade
import cz.skolnicek.app.data.model.ResolvedLesson
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.model.SchoolAction
import cz.skolnicek.app.data.model.SchoolPeriods
import cz.skolnicek.app.data.model.Subject
import cz.skolnicek.app.data.model.SubjectSort
import cz.skolnicek.app.data.prefs.AccentChoice
import cz.skolnicek.app.data.prefs.LanguagePreference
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
    val actionLabel: String? = null,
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

    private fun s(@StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)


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
        if (saved?.lessonId != null) s(R.string.pisemka_je_navazana_na_hodinu) else s(R.string.pisemka_ulozena_predmet_ten_den_nema_hodinu)
    }

    fun deleteExam(examId: String) = action {
        val exam = repository.state.value.exams.firstOrNull { it.id == examId }
        repository.deleteExam(examId)
        if (exam != null) {
            _undoEvents.emit(UndoEvent(s(R.string.pisemka_smazana)) { repository.saveExam(exam) })
            null
        } else {
            s(R.string.pisemka_smazana)
        }
    }

    fun finishExam(exam: Exam, grade: Grade) = action {
        repository.finishExam(exam.id, grade)
        s(R.string.pisemka_uzavrena_a_znamka_pripsana)
    }

    // ------------------------------------------------------------------ domácí úkoly

    fun saveHomework(homework: Homework) = action {
        repository.saveHomework(homework)
        if (homework.lessonId != null) s(R.string.domaci_ukol_je_navazany_na_hodinu) else s(R.string.domaci_ukol_ulozen)
    }

    fun toggleHomework(homeworkId: String) = action {
        repository.toggleHomework(homeworkId)
        s(R.string.domaci_ukol_upraven)
    }

    fun deleteHomework(homeworkId: String) = action {
        val homework = repository.state.value.homework.firstOrNull { it.id == homeworkId }
        repository.deleteHomework(homeworkId)
        if (homework != null) {
            _undoEvents.emit(UndoEvent(s(R.string.domaci_ukol_smazan)) { repository.saveHomework(homework) })
            null
        } else {
            s(R.string.domaci_ukol_smazan)
        }
    }

    // ------------------------------------------------------------------ známky a předměty

    fun saveGrade(grade: Grade) = action {
        repository.saveGrade(grade)
        s(R.string.znamka_pridana)
    }

    fun deleteGrade(gradeId: String) = action {
        val grade = repository.state.value.grades.firstOrNull { it.id == gradeId }
        repository.deleteGrade(gradeId)
        if (grade != null) {
            _undoEvents.emit(UndoEvent(s(R.string.znamka_smazana)) { repository.saveGrade(grade) })
            null
        } else {
            s(R.string.znamka_smazana)
        }
    }

    fun saveSubject(subject: Subject) = action {
        val exists = repository.state.value.subjects.any { it.id == subject.id }
        repository.saveSubject(subject)
        if (exists) s(R.string.predmet_upraven) else s(R.string.predmet_pridan)
    }

    fun deleteSubject(subject: Subject) = action {
        repository.deleteSubject(subject.id)
        s(R.string.predmet_a_jeho_data_byla_smazana)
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
        if (enabled) s(R.string.sledovani_absence_je_zapnute) else s(R.string.sledovani_absence_je_vypnute)
    }

    fun saveAttendance(record: AttendanceRecord) = action {
        repository.saveAttendance(record)
        s(R.string.dochazka_ulozena)
    }

    fun setLessonAttendance(date: LocalDate, lesson: ResolvedLesson, status: AttendanceStatus?) = action {
        repository.setLessonAttendance(date, lesson, status)
        if (status == null) s(R.string.zaznam_absence_odstranen) else s(R.string.dochazka_ulozena)
    }

    fun planAttendance(
        from: LocalDate,
        to: LocalDate,
        subjectId: String?,
        slot: Int?,
        note: String,
    ) = action {
        repository.planAttendance(from, to, subjectId, slot, note)
        s(R.string.planovana_absence_byla_zapsana_do_rozvrhu)
    }

    fun markDayPresent(date: LocalDate) = action {
        val count = repository.markDayPresent(date)
        if (count == 0) {
            s(R.string.dochazka_uz_byla_vyplnena)
        } else {
            s(
                R.string.pritomnost_potvrzena,
                count,
                cz.skolnicek.app.util.Plurals.lessons(appContext, count),
            )
        }
    }

    fun deleteAttendance(record: AttendanceRecord) = action {
        repository.deleteAttendance(record.id)
        _undoEvents.emit(UndoEvent(s(R.string.zaznam_absence_smazan)) { repository.saveAttendance(record) })
        null
    }

    fun saveReportGrade(report: ReportGrade) = action {
        repository.saveReportGrade(report)
        s(R.string.vysledna_znamka_z_vysvedceni_ulozena)
    }

    fun deleteReportGrade(id: String) = action {
        repository.deleteReportGrade(id)
        s(R.string.vysledna_znamka_odstranena)
    }

    // ------------------------------------------------------------------ rozvrh

    fun saveLessonChange(date: LocalDate, change: LessonChange, extra: Boolean) = action {
        repository.saveLessonChange(date, change, extra)
        if (extra) s(R.string.mimoradna_hodina_pridana) else s(R.string.zmena_plati_jen_pro_tento_den)
    }

    fun resetLessonChange(date: LocalDate, sourceId: String) = action {
        repository.resetLessonChange(date, sourceId)
        s(R.string.hodina_je_zpet_ve_vychozim_stavu)
    }

    fun deleteExtraLesson(date: LocalDate, extraId: String) = action {
        repository.deleteExtraLesson(date, extraId)
        s(R.string.mimoradna_hodina_smazana)
    }

    fun saveDefaultDay(weekday: Int, lessons: List<Lesson>) = action {
        repository.saveDefaultDay(weekday, lessons)
        s(R.string.vychozi_rozvrh_ulozen)
    }

    fun moveLesson(date: LocalDate, sourceId: String, targetId: String) = action {
        repository.moveLesson(date, sourceId, targetId)
        s(R.string.hodina_presunuta_jen_pro_tento_den)
    }

    // ------------------------------------------------------------------ aktivity

    fun saveActivity(activity: Activity) = action {
        val exists = repository.state.value.activities.any { it.id == activity.id }
        repository.saveActivity(activity)
        if (exists) "Aktivita upravena." else s(R.string.aktivita_pridana_do_rozvrhu)
    }

    fun deleteActivity(activity: Activity) = action {
        repository.deleteActivity(activity.id)
        _undoEvents.emit(UndoEvent(s(R.string.aktivita_smazana)) { repository.saveActivity(activity) })
        null
    }

    // ------------------------------------------------------------------ školní akce

    fun saveSchoolAction(action: SchoolAction) = action {
        val from = ScheduleEngine.parseDate(action.from)
        val to = ScheduleEngine.parseDate(action.to)
        val rangeValid = from != null && to != null && !to.isBefore(from)
        val fromSlot = action.fromSlot
        val toSlot = action.toSlot
        val slotsValid = action.allDay || (
            fromSlot != null && toSlot != null &&
                fromSlot in 0..9 && toSlot in 0..9 &&
                fromSlot <= toSlot && action.from == action.to
            )
        if (action.name.isBlank()) {
            s(R.string.skolni_akce_nazev_povinny)
        } else if (!rangeValid || !slotsValid) {
            s(R.string.skolni_akce_spatny_rozsah)
        } else {
            repository.saveSchoolAction(action)
            s(R.string.skolni_akce_ulozena)
        }
    }

    fun deleteSchoolAction(action: SchoolAction) = action {
        repository.deleteSchoolAction(action.id)
        _undoEvents.emit(UndoEvent(s(R.string.skolni_akce_smazana)) { repository.saveSchoolAction(action) })
        null
    }

    fun moveExam(examId: String, date: LocalDate, lessonKey: String? = null) = action {
        repository.moveExam(examId, date, lessonKey)
        val exam = repository.state.value.exams.firstOrNull { it.id == examId }
        if (exam?.lessonId != null) s(R.string.pisemka_presunuta_k_vyucovaci_hodine) else s(R.string.pisemka_presunuta_ale_predmet_ten_den_nema_hodin)
    }

    // ------------------------------------------------------------------ volno a nastavení

    fun addHoliday(holiday: Holiday) = action {
        if (holiday.from > holiday.to) {
            s(R.string.datum_od_nemuze_byt_po_datu_do)
        } else {
            repository.addHoliday(holiday)
            s(R.string.volno_pridano_do_kalendare)
        }
    }

    fun applyHolidayCalendar(countryId: String? = null, regionId: String? = null, turnus: Int? = null) {
        action {
            val state = repository.applyHolidayCalendar(countryId, regionId, turnus) ?: return@action null
            val country = HolidayCatalog.country(state.settings.country)
            val region = HolidayCatalog.regionLabel(country.id, state.settings.region).orEmpty()
            val generated = state.holidays.count { it.source == HolidayCatalog.SOURCE }
            s(R.string.svatky_a_prazdniny_pro_1_s_2_s_jsou_nac, s(country.labelRes), region, generated)
        }
    }

    fun applyCzechCalendar(regionId: String, turnus: Int? = null) = action {
        repository.applyCzechCalendar(regionId, turnus)
        val label = cz.skolnicek.app.data.model.CzechCalendar.regionLabel(regionId).orEmpty()
        val selectedTurnus = repository.state.value.settings.springTurnus
        val count = repository.state.value.holidays.count {
            it.source == cz.skolnicek.app.data.model.CzechCalendar.SOURCE
        }
        s(R.string.svatky_a_prazdniny_pro_1_s_turnus_2_s_jsou_nacte, label, selectedTurnus, count)
    }

    fun deleteHoliday(holiday: Holiday) = action {
        repository.deleteHoliday(holiday)
        s(R.string.volno_odstraneno)
    }

    fun saveSchoolSettings(
        schoolYearEnd: String,
        semesterBreak: String,
        bells: List<cz.skolnicek.app.data.model.Bell>,
    ) = action {
        repository.saveSchoolSettings(schoolYearEnd, semesterBreak, bells)
        s(R.string.nastaveni_zvoneni_a_pololeti_ulozeno)
    }

    fun switchSemester(semester: Int) = action {
        repository.switchSemester(semester)
        s(R.string.prepnuto_na_1_s_znamky_predchoziho_pololeti_zust, SchoolPeriods.semesterLabel(semester))
    }

    fun startNewSchoolYear(
        carrySubjects: Boolean,
        carryBells: Boolean,
        carrySchedule: Boolean,
    ) = action {
        repository.startNewSchoolYear(carrySubjects, carryBells, carrySchedule)
        s(R.string.novy_skolni_rok_zahajen_stare_znamky_zustaly_v_a)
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
            s(R.string.upozorneni_ulozena)
        } else {
            s(R.string.upozorneni_vypnuta)
        }
    }

    fun onNotificationPermission(granted: Boolean) {
        viewModelScope.launch {
            prefs.markNotificationsAsked()
            if (granted) {
                _messages.emit(s(R.string.upozorneni_jsou_povolena))
            } else {
                repository.saveNotifications(
                    repository.state.value.settings.notifications.copy(enabled = false),
                )
                _messages.emit(s(R.string.bez_povoleni_system_nedovoli_upozorneni_zobrazit))
            }
        }
    }

    fun testNotification() {
        if (!Notifications.hasPermission(appContext)) {
            requestNotificationPermission?.invoke()
            viewModelScope.launch { _messages.emit(s(R.string.nejprve_povol_upozorneni)) }
            return
        }
        Notifications.post(
            appContext,
            Notifications.CHANNEL_LESSONS,
            "test-${System.currentTimeMillis()}",
            appContext.getString(cz.skolnicek.app.R.string.notification_test_title),
            appContext.getString(cz.skolnicek.app.R.string.notification_test_body),
        )
        viewModelScope.launch { _messages.emit(s(R.string.zkusebni_upozorneni_odeslano)) }
    }

    // ------------------------------------------------------------------ vzorová data

    fun clearDemo() = action {
        repository.clearDemoData()
        s(R.string.vzorova_data_smazana_mas_cisty_prostor_pro_vlast)
    }

    fun resetAll() = action {
        repository.resetAll()
        s(R.string.vsechna_data_byla_smazana)
    }

    fun seedDemo() = action {
        repository.seedDemoData()
        s(R.string.ukazkova_data_jsou_pripravena)
    }

    // ------------------------------------------------------------------ vzhled

    fun setLanguage(language: cz.skolnicek.app.data.model.Language) {
        LanguagePreference.set(appContext, language)
        viewModelScope.launch { prefs.setLanguage(language) }
    }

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
        s(R.string.zaloha_ulozena)
    }

    fun exportSchedulePdf(uri: Uri, weekStart: LocalDate) = action {
        val bytes = SchedulePdfExporter.render(repository.state.value, weekStart)
        writeBytes(uri, bytes)
        s(R.string.rozvrh_ulozen_do_pdf)
    }

    /** Připraví PDF v cache a vrátí URI pro Androidí sdílení. */
    suspend fun prepareSchedulePdf(weekStart: LocalDate): Uri? = withContext(Dispatchers.IO) {
        try {
            val file = SchedulePdfExporter.writeToCache(appContext, repository.state.value, weekStart)
            SchedulePdfExporter.uriFor(appContext, file)
        } catch (error: Exception) {
            android.util.Log.e("Skolnicek", s(R.string.pdf_se_nepodarilo_vytvorit), error)
            _messages.emit(s(R.string.pdf_se_nepodarilo_vytvorit_2))
            null
        }
    }

    fun importBackup(uri: Uri) = action {
        val text = readText(uri)
        when (val result = BackupCodec.validate(text)) {
            is BackupValidation.Valid -> {
                repository.importState(result.state)
                s(R.string.zaloha_byla_uspesne_obnovena)
            }
            is BackupValidation.Invalid -> s(R.string.import_se_nezdaril_1_s, result.errors.first())
        }
    }

    /** Načte jen rozvrh a předměty; známky, písemky a pololetí zůstanou beze změny. */
    fun importSchedule(uri: Uri) = action {
        val text = readText(uri)
        when (val result = BackupCodec.validateSchedule(text)) {
            is BackupValidation.Valid -> {
                repository.importSchedule(result.state)
                val state = repository.state.value
                s(R.string.rozvrh_nacten_1_s_hodin_2_s_predmetu_znamky_a_pi, state.schedule.size, state.subjects.size)
            }
            is BackupValidation.Invalid -> s(R.string.import_rozvrhu_se_nezdaril_1_s, result.errors.first())
        }
    }

    fun exportPairing(uri: Uri, code: String) = action {
        writeText(uri, PairingFile.encode(repository.state.value, code))
        s(R.string.parovaci_soubor_ulozen)
    }

    fun importPairing(uri: Uri, code: String) = action {
        val text = readText(uri)
        when (val pairing = PairingFile.verify(text, code)) {
            PairingFile.Result.MissingCode -> s(R.string.vybrany_soubor_neobsahuje_parovaci_kod)
            PairingFile.Result.CodeMismatch -> s(R.string.parovaci_kod_nesouhlasi_s_vybranym_souborem)
            PairingFile.Result.Tampered ->
                s(R.string.obsah_parovaciho_souboru_byl_po_ulozeni_zmenen_s)
            PairingFile.Result.Invalid -> s(R.string.vybrany_soubor_neni_platny_parovaci_soubor)
            is PairingFile.Result.Valid -> when (val result = BackupCodec.validate(pairing.json)) {
                is BackupValidation.Valid -> {
                    repository.importState(result.state)
                    s(R.string.data_z_druheho_zarizeni_byla_nactena)
                }
                is BackupValidation.Invalid -> s(R.string.import_se_nezdaril_1_s, result.errors.first())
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
        s(R.string.synchronizace_odpojena_data_zustavaji_jen_v_tomt)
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
        SyncResult.WROTE_LOCAL -> s(R.string.data_z_tohoto_zarizeni_byla_zapsana_do_souboru)
        SyncResult.PULLED_REMOTE -> s(R.string.nactena_novejsi_data_ze_sdileneho_souboru)
        SyncResult.UP_TO_DATE -> s(R.string.data_jsou_synchronizovana)
        SyncResult.NO_FILE -> s(R.string.nejprve_vyber_soubor_nebo_slozku_pro_synchroniza)
        SyncResult.CONFLICT -> s(R.string.soubor_i_zarizeni_maji_novejsi_zmeny_vyber_ktero)
        SyncResult.ERROR -> status.message ?: s(R.string.se_souborem_se_nepodarilo_pracovat)
        null -> when (status.state) {
            cz.skolnicek.app.data.sync.SyncState.ERROR -> status.message ?: s(R.string.se_souborem_se_nepodarilo_pracovat)
            cz.skolnicek.app.data.sync.SyncState.CONFLICT -> s(R.string.soubor_i_zarizeni_maji_novejsi_zmeny_vyber_ktero)
            cz.skolnicek.app.data.sync.SyncState.LOCAL_ONLY -> s(R.string.nejprve_vyber_soubor_nebo_slozku_pro_synchroniza)
            else -> s(R.string.synchronizovano)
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
                        is FileTooLargeException -> s(R.string.soubor_je_prilis_velky)
                        is SecurityException -> s(R.string.k_souboru_nemam_potrebne_opravneni)
                        is java.io.IOException -> s(R.string.soubor_se_nepodarilo_precist_nebo_zapsat)
                        is IllegalArgumentException ->
                            error.message?.takeIf { it.isNotBlank() } ?: s(R.string.data_nejsou_platna)
                        else -> s(R.string.akci_se_nepodarilo_dokoncit_zkus_to_znovu)
                    },
                )
            }
        }
    }

    private suspend fun readText(uri: Uri): String = withContext(Dispatchers.IO) {
        appContext.contentResolver.openInputStream(uri)?.use { BoundedText.read(it) }
            ?: throw IllegalStateException(s(R.string.soubor_nelze_precist))
    }

    private suspend fun writeText(uri: Uri, text: String) = writeBytes(uri, text.toByteArray(Charsets.UTF_8))

    private suspend fun writeBytes(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val stream = appContext.contentResolver.openOutputStream(uri, "wt")
            ?: appContext.contentResolver.openOutputStream(uri, "w")
            ?: throw IllegalStateException(s(R.string.soubor_nelze_otevrit_pro_zapis))
        stream.use { it.write(bytes) }
    }

    fun newId(): String = UUID.randomUUID().toString()
}
