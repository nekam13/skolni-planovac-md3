package cz.skolnicek.app.data.model

import kotlinx.serialization.json.Json
import java.time.LocalDate

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
object BackupCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    private val compact = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(state: AppState): String = json.encodeToString(AppState.serializer(), state)

    fun encodeCompact(state: AppState): String = compact.encodeToString(AppState.serializer(), state)

    fun decode(text: String): AppState =
        compact.decodeFromString(AppState.serializer(), text.trim().removePrefix("\uFEFF"))

    fun validate(text: String): BackupValidation {
        val state = try {
            decode(text)
        } catch (error: Exception) {
            return BackupValidation.Invalid(listOf("Soubor není platný JSON ve formátu Školníčku."))
        }
        val errors = validateState(state)
        return if (errors.isEmpty()) BackupValidation.Valid(state) else BackupValidation.Invalid(errors)
    }

    fun validateState(state: AppState): List<String> {
        val errors = mutableListOf<String>()
        if (state.version != 1) errors += "Nepodporovaná verze dat (${state.version})."
        errors += uniqueErrors(state)
        if (state.subjects.any { it.id.isBlank() || it.name.isBlank() || it.abbr.isBlank() }) {
            errors += "Předmět musí mít ID, název i zkratku."
        }
        val subjectIds = state.subjects.map { it.id }.toSet()
        if (state.schedule.any { it.id.isBlank() }) errors += "Hodina v rozvrhu nemá ID."
        if (state.schedule.any { it.weekday !in 1..5 }) errors += "Výchozí rozvrh obsahuje neplatný den."
        if (state.schedule.any { it.slot !in 0..9 }) errors += "Výchozí rozvrh obsahuje neplatnou hodinu."
        if (state.schedule.any { it.subjectId !in subjectIds }) errors += "Hodina odkazuje na neexistující předmět."
        if (state.schedule.any { !isTime(it.start) || !isTime(it.end) || it.start >= it.end }) {
            errors += "Hodina v rozvrhu má neplatný čas."
        }
        if (state.grades.any { it.id.isBlank() || it.subjectId !in subjectIds }) {
            errors += "Známka odkazuje na neexistující předmět."
        }
        if (state.grades.any { it.value !in Grades.values }) errors += "Známka má neplatnou hodnotu."
        if (state.grades.any { it.weight !in 1..10 }) errors += "Váha známky musí být 1 až 10."
        if (state.attendance.any { it.id.isBlank() || it.subjectId !in subjectIds || !isIsoDate(it.date) }) {
            errors += "Absence musí mít ID, existující předmět a platné datum."
        }
        if (state.reportGrades.any {
                it.id.isBlank() || it.subjectId !in subjectIds || it.semester !in 1..2 ||
                    it.value !in Grades.values
            }
        ) {
            errors += "Výsledná známka musí mít existující předmět, pololetí 1 nebo 2 a platnou známku."
        }
        if (state.exams.any { it.id.isBlank() || it.title.isBlank() || it.subjectId !in subjectIds }) {
            errors += "Písemka musí mít název a existující předmět."
        }
        if (state.exams.any { !isIsoDate(it.date) }) errors += "Písemka má neplatné datum."
        if (state.homework.any { it.id.isBlank() || it.title.isBlank() || it.subjectId !in subjectIds }) {
            errors += "Domácí úkol musí mít název a existující předmět."
        }
        if (state.homework.any { !isIsoDate(it.date) }) errors += "Domácí úkol má neplatné datum."
        if (state.settings.bells.any { it.slot !in 0..9 || !isTime(it.start) || !isTime(it.end) || it.start >= it.end }) {
            errors += "Zvonění obsahuje neplatný čas."
        }
        if (state.settings.semester !in 1..2) errors += "Pololetí musí být 1 nebo 2."
        if (state.settings.schoolYear.isNotBlank() && !Regex("^\\d{4}/\\d{4}$").matches(state.settings.schoolYear)) {
            errors += "Školní rok musí mít tvar 2025/2026."
        }
        if (state.settings.semesterBreak.isNotBlank() && !isIsoDate(state.settings.semesterBreak)) {
            errors += "Konec 1. pololetí není platné datum."
        }
        val notifications = state.settings.notifications
        if (notifications.lessonLead !in 0..60) errors += "Předstih upozornění musí být 0 až 60 minut."
        if (notifications.testReminderHour !in 0..23) errors += "Hodina upozornění musí být 0 až 23."
        if (state.settings.attendance.thresholdPercent !in 0..100) {
            errors += "Práh absence musí být 0 až 100 procent."
        }
        if (state.settings.springTurnus !in 0..6) {
            errors += "Turnus jarních prázdnin musí být 0 až 6."
        }
        if (state.holidays.any { it.name.isBlank() || !isIsoDate(it.from) || !isIsoDate(it.to) || it.from > it.to }) {
            errors += "Volno má neplatné datum nebo název."
        }
        if (state.activities.any {
                it.id.isBlank() || it.name.isBlank() || it.weekday !in 1..7 ||
                    !isTime(it.start) || !isTime(it.end) || it.start >= it.end ||
                    (it.date.isNotBlank() && !isIsoDate(it.date))
            }
        ) {
            errors += "Mimoškolní aktivita musí mít název, platný den a čas začátku před koncem."
        }
        state.schoolActions.forEach { action ->
            if (action.id.isBlank() || action.name.isBlank()) {
                errors += "Školní akce musí mít ID a název."
            }
            if (action.name.length > 80 || action.note.length > 200) {
                errors += "Školní akce má příliš dlouhý název nebo poznámku."
            }
            if (!isIsoDate(action.from) || !isIsoDate(action.to) || action.from > action.to) {
                errors += "Školní akce má neplatné datum nebo konec před začátkem."
            }
            val fromSlot = action.fromSlot
            val toSlot = action.toSlot
            if ((fromSlot == null) != (toSlot == null)) {
                errors += "Školní akce musí mít vyplněné obě hranice hodin, nebo žádnou."
            }
            if (fromSlot != null && toSlot != null) {
                if (fromSlot !in 0..9 || toSlot !in 0..9 || fromSlot > toSlot) {
                    errors += "Školní akce má neplatný rozsah hodin."
                }
                if (action.from != action.to) {
                    errors += "Školní akce v konkrétních hodinách musí být v jednom dni."
                }
            }
            if (action.schoolYear.isNotBlank() && !Regex("^\\d{4}/\\d{4}$").matches(action.schoolYear)) {
                errors += "Školní akce má neplatný školní rok."
            }
        }
        state.exceptions.forEach { exception ->
            if (!isIsoDate(exception.date)) errors += "Suplování má neplatné datum."
            exception.lessons.forEach { change ->
                if (change.extra && change.id.isNullOrBlank()) errors += "Mimořádná hodina nemá ID."
                if (!change.extra && change.sourceId.isNullOrBlank()) errors += "Změna hodiny nemá vazbu na rozvrh."
                if (change.start != null && !isTime(change.start)) errors += "Změna hodiny má neplatný začátek."
                if (change.end != null && !isTime(change.end)) errors += "Změna hodiny má neplatný konec."
                if (change.slot != null && change.slot !in 0..9) errors += "Změna hodiny má neplatnou hodinu."
                if (change.subjectId != null && change.subjectId !in subjectIds) {
                    errors += "Změna hodiny odkazuje na neexistující předmět."
                }
            }
        }
        if (!isIsoDate(state.settings.schoolYearEnd)) errors += "Konec školního roku není platné datum."
        return errors
    }

    /** Duplicitní ID a klíče, které by při REPLACE zápisu tiše přepsaly data. */
    fun uniqueErrors(state: AppState): List<String> {
        val errors = mutableListOf<String>()
        fun duplicates(label: String, keys: List<Any>) {
            if (keys.toSet().size != keys.size) errors += "$label mají stejné ID."
        }
        duplicates("Některé předměty", state.subjects.map { it.id })
        duplicates("Některé hodiny rozvrhu", state.schedule.map { it.id })
        if (state.schedule.map { it.weekday to it.slot }.toSet().size != state.schedule.size) {
            errors += "Dvě hodiny mají stejný den a slot."
        }
        duplicates("Některé známky", state.grades.map { it.id })
        duplicates("Některé písemky", state.exams.map { it.id })
        duplicates("Některé domácí úkoly", state.homework.map { it.id })
        duplicates("Některé absence", state.attendance.map { it.id })
        duplicates("Některé výsledné známky", state.reportGrades.map { it.id })
        if (state.reportGrades.map { it.subjectId to it.semester }.toSet().size != state.reportGrades.size) {
            errors += "Předmět má více výsledných známek ve stejném pololetí."
        }
        duplicates("Některé aktivity", state.activities.map { it.id })
        duplicates("Některé školní akce", state.schoolActions.map { it.id })
        duplicates("Některá zvonění", state.settings.bells.map { it.slot })
        duplicates("Některá suplování", state.exceptions.map { it.date })
        return errors
    }

    /** Validace souboru, který má obnovit jen rozvrh; známky a písemky se ignorují. */
    fun validateSchedule(text: String): BackupValidation {
        val state = try {
            decode(text)
        } catch (_: Exception) {
            return BackupValidation.Invalid(listOf("Soubor není platný JSON ve formátu Školníčku."))
        }
        val errors = validateScheduleState(state)
        return if (errors.isEmpty()) BackupValidation.Valid(state) else BackupValidation.Invalid(errors)
    }

    fun validateScheduleState(state: AppState): List<String> {
        val errors = mutableListOf<String>()
        if (state.version != 1) errors += "Nepodporovaná verze dat (${state.version})."
        if (state.subjects.isEmpty()) errors += "Soubor neobsahuje žádné předměty."
        if (state.schedule.isEmpty()) errors += "Soubor neobsahuje žádné hodiny rozvrhu."
        errors += uniqueErrors(state)
        if (state.subjects.any { it.id.isBlank() || it.name.isBlank() || it.abbr.isBlank() }) {
            errors += "Předmět musí mít ID, název i zkratku."
        }
        val subjectIds = state.subjects.map { it.id }.toSet()
        if (state.schedule.any { it.id.isBlank() }) errors += "Hodina v rozvrhu nemá ID."
        if (state.schedule.any { it.weekday !in 1..5 }) errors += "Výchozí rozvrh obsahuje neplatný den."
        if (state.schedule.any { it.slot !in 0..9 }) errors += "Výchozí rozvrh obsahuje neplatnou hodinu."
        if (state.schedule.any { it.subjectId !in subjectIds }) errors += "Hodina odkazuje na neexistující předmět."
        if (state.schedule.any { !isTime(it.start) || !isTime(it.end) || it.start >= it.end }) {
            errors += "Hodina v rozvrhu má neplatný čas."
        }
        state.exceptions.forEach { exception ->
            if (!isIsoDate(exception.date)) errors += "Suplování má neplatné datum."
            exception.lessons.forEach { change ->
                if (change.extra && change.id.isNullOrBlank()) errors += "Mimořádná hodina nemá ID."
                if (!change.extra && change.sourceId.isNullOrBlank()) errors += "Změna hodiny nemá vazbu na rozvrh."
                if (change.start != null && !isTime(change.start)) errors += "Změna hodiny má neplatný začátek."
                if (change.end != null && !isTime(change.end)) errors += "Změna hodiny má neplatný konec."
                if (change.slot != null && change.slot !in 0..9) errors += "Změna hodiny má neplatnou hodinu."
                if (change.subjectId != null && change.subjectId !in subjectIds) {
                    errors += "Změna hodiny odkazuje na neexistující předmět."
                }
            }
        }
        if (state.holidays.any { it.name.isBlank() || !isIsoDate(it.from) || !isIsoDate(it.to) || it.from > it.to }) {
            errors += "Volno má neplatné datum nebo název."
        }
        if (state.settings.bells.any { it.slot !in 0..9 || !isTime(it.start) || !isTime(it.end) || it.start >= it.end }) {
            errors += "Zvonění má neplatný čas."
        }
        return errors
    }

    fun isIsoDate(value: String): Boolean {
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(value)) return false
        return try {
            LocalDate.parse(value)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isTime(value: String): Boolean =
        Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(value)
}

sealed interface BackupValidation {
    data class Valid(val state: AppState) : BackupValidation
    data class Invalid(val errors: List<String>) : BackupValidation
}
