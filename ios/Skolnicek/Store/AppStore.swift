import Foundation
import SwiftUI

enum ThemeChoice: String, CaseIterable, Identifiable {
    case system
    case light
    case dark

    var id: String { rawValue }

    var label: String {
        switch self {
        case .system: return L10n.t("settings.theme.system")
        case .light: return L10n.t("settings.theme.light")
        case .dark: return L10n.t("settings.theme.dark")
        }
    }

    var colorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}

enum SubjectSortChoice: String, CaseIterable, Identifiable {
    case name
    case average
    case absence

    var id: String { rawValue }

    var label: String {
        switch self {
        case .name: return L10n.t("subjects.sort.name")
        case .average: return L10n.t("subjects.sort.average")
        case .absence: return L10n.t("subjects.sort.absence")
        }
    }
}

/// Porovnání názvů bez ohledu na diakritiku a velikost písmen, podle zvoleného jazyka.
enum Sorting {
    static func compare(_ first: String, _ second: String) -> ComparisonResult {
        first.compare(second, options: [.caseInsensitive, .diacriticInsensitive], range: nil, locale: L10n.locale)
    }

    static func isBefore(_ first: String, _ second: String) -> Bool {
        compare(first, second) == .orderedAscending
    }
}

/// Jediný zdroj pravdy pro obrazovky. Každá změna se hned uloží do JSONu
/// ve složce Documents, takže data přežijí ukončení aplikace.
@MainActor
final class AppStore: ObservableObject {

    @Published private(set) var state: AppState
    @Published var selectedDay: Day = .today
    @Published var language: AppLanguage {
        didSet {
            L10n.language = language
            defaults.set(language.rawValue, forKey: Keys.language)
        }
    }
    @Published var theme: ThemeChoice {
        didSet { defaults.set(theme.rawValue, forKey: Keys.theme) }
    }
    @Published var subjectSort: SubjectSortChoice {
        didSet { defaults.set(subjectSort.rawValue, forKey: Keys.subjectSort) }
    }
    @Published var onboardingDone: Bool {
        didSet { defaults.set(onboardingDone, forKey: Keys.onboarding) }
    }
    @Published var message: String?

    /// Synchronizace přes soubor JSON; obrazovka nastavení ji pozoruje přímo.
    let sync = SyncManager()

    private let defaults = UserDefaults.standard
    private var fileURL: URL { Self.storeURL }

    private enum Keys {
        static let language = "skolnicek.language"
        static let theme = "skolnicek.theme"
        static let subjectSort = "skolnicek.subjectSort"
        static let onboarding = "skolnicek.onboardingDone"
    }

    static var storeURL: URL {
        let directory = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first
            ?? URL(fileURLWithPath: NSTemporaryDirectory())
        return directory.appendingPathComponent("skolnicek.json")
    }

    init() {
        let storedLanguage = UserDefaults.standard.string(forKey: Keys.language)
            .flatMap(AppLanguage.init(rawValue:))
        let language = storedLanguage ?? AppLanguage.fromDevice()
        L10n.language = language
        self.language = language
        self.theme = UserDefaults.standard.string(forKey: Keys.theme)
            .flatMap(ThemeChoice.init(rawValue:)) ?? .system
        self.subjectSort = UserDefaults.standard.string(forKey: Keys.subjectSort)
            .flatMap(SubjectSortChoice.init(rawValue:)) ?? .name
        self.onboardingDone = UserDefaults.standard.bool(forKey: Keys.onboarding)

        let loaded = Self.load()
        var initialState = loaded ?? DemoData.create()
        initialState = initialState.normalized()
        self.state = initialState
        applyTimeZone()
        if loaded == nil { save() }
        sync.attach(
            localText: { [weak self] in self?.exportBackup() ?? "" },
            localUpdatedAt: { [weak self] in self?.state.updatedAt ?? "" },
            applyRemote: { [weak self] text in self?.importBackup(text) ?? false }
        )
        ReminderScheduler.reschedule(state: state)
    }

    // ------------------------------------------------------------------ perzistence

    private static func load() -> AppState? {
        guard let data = try? Data(contentsOf: storeURL) else { return nil }
        return try? JSONDecoder().decode(AppState.self, from: data)
    }

    func save() {
        do {
            let encoder = BackupCodec.encoder(pretty: true)
            let data = try encoder.encode(state)
            try data.write(to: fileURL, options: .atomic)
            sync.schedulePush()
        } catch {
            message = L10n.t("settings.importFailed")
        }
    }

    private func persist(_ mutate: (inout AppState) -> Void) {
        var copy = state
        mutate(&copy)
        copy.updatedAt = ISO8601DateFormatter().string(from: Date())
        copy.revision += 1
        state = copy.normalized()
        save()
    }

    private func applyTimeZone() {
        Day.timeZone = HolidayCatalog.country(state.settings.country).timeZone
    }

    // ------------------------------------------------------------------ předměty a známky

    func addSubject(name: String, abbr: String) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let short = abbr.trimmingCharacters(in: .whitespacesAndNewlines)
        persist { state in
            state.subjects.append(
                Subject(name: trimmed, abbr: short.isEmpty ? String(trimmed.prefix(2)).uppercased() : short)
            )
        }
    }

    func updateSubject(_ subject: Subject, name: String, abbr: String) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let short = abbr.trimmingCharacters(in: .whitespacesAndNewlines)
        persist { state in
            guard let index = state.subjects.firstIndex(where: { $0.id == subject.id }) else { return }
            state.subjects[index].name = trimmed
            state.subjects[index].abbr = short.isEmpty ? String(trimmed.prefix(2)).uppercased() : short
        }
    }

    func deleteSubject(_ subject: Subject) {
        persist { state in
            state.subjects.removeAll { $0.id == subject.id }
            state.grades.removeAll { $0.subjectId == subject.id }
            state.exams.removeAll { $0.subjectId == subject.id }
            state.homework.removeAll { $0.subjectId == subject.id }
            state.attendance.removeAll { $0.subjectId == subject.id }
            state.reportGrades.removeAll { $0.subjectId == subject.id }
            state.schedule.removeAll { $0.subjectId == subject.id }
            state.exceptions = state.exceptions.compactMap { exception in
                let kept = exception.lessons.filter { $0.subjectId != subject.id }
                return kept.isEmpty ? nil : DayException(date: exception.date, lessons: kept)
            }
        }
    }

    func addGrade(subjectId: String, value: String, weight: Int, star: Bool, note: String) {
        persist { state in
            state.grades.append(
                Grade(
                    subjectId: subjectId,
                    value: value,
                    weight: min(max(weight, 1), 10),
                    star: star,
                    date: Day.today.iso,
                    periodId: state.periodId,
                    note: note
                )
            )
        }
    }

    func updateGrade(_ grade: Grade, value: String, weight: Int, star: Bool, note: String) {
        persist { state in
            guard let index = state.grades.firstIndex(where: { $0.id == grade.id }) else { return }
            state.grades[index].value = value
            state.grades[index].weight = min(max(weight, 1), 10)
            state.grades[index].star = star
            state.grades[index].note = note
        }
    }

    func deleteGrade(_ grade: Grade) {
        persist { state in
            state.grades.removeAll { $0.id == grade.id }
            state.exams = state.exams.map {
                $0.gradeId == grade.id ? Exam(
                    id: $0.id,
                    title: $0.title,
                    description: $0.description,
                    subjectId: $0.subjectId,
                    date: $0.date,
                    lessonId: $0.lessonId,
                    gradeId: nil,
                    periodId: $0.periodId
                ) : $0
            }
        }
    }

    func setReportGrade(subjectId: String, semester: Int, value: String) {
        persist { state in
            state.reportGrades.removeAll { $0.subjectId == subjectId && $0.semester == semester }
            if !value.isEmpty {
                state.reportGrades.append(
                    ReportGrade(
                        id: UUID().uuidString,
                        subjectId: subjectId,
                        semester: semester,
                        value: value,
                        note: "",
                        schoolYear: state.settings.schoolYear
                    )
                )
            }
        }
    }

    func reportGrade(subjectId: String, semester: Int) -> String {
        state.currentReportGrades
            .first { $0.subjectId == subjectId && $0.semester == semester }?.value ?? ""
    }

    func grades(for subjectId: String) -> [Grade] {
        state.currentGrades.filter { $0.subjectId == subjectId }.sorted { $0.date > $1.date }
    }

    func average(for subjectId: String) -> Double? {
        Grades.weightedAverage(grades(for: subjectId))
    }

    func sortedSubjects() -> [Subject] {
        switch subjectSort {
        case .name:
            return state.subjects.sorted { Sorting.isBefore($0.name, $1.name) }
        case .average:
            return state.subjects.sorted { first, second in
                let firstAverage = average(for: first.id)
                let secondAverage = average(for: second.id)
                switch (firstAverage, secondAverage) {
                case let (firstValue?, secondValue?):
                    if firstValue == secondValue {
                        return Sorting.isBefore(first.name, second.name)
                    }
                    return firstValue < secondValue
                case (nil, _?):
                    return false
                case (_?, nil):
                    return true
                default:
                    return Sorting.isBefore(first.name, second.name)
                }
            }
        case .absence:
            return state.subjects.sorted { first, second in
                let firstPercent = AttendanceEngine.summary(state, subjectId: first.id).percent
                let secondPercent = AttendanceEngine.summary(state, subjectId: second.id).percent
                if firstPercent == secondPercent {
                    return Sorting.isBefore(first.name, second.name)
                }
                return firstPercent > secondPercent
            }
        }
    }

    // ------------------------------------------------------------------ písemky a úkoly

    func addExam(title: String, subjectId: String, date: Day, note: String) {
        let trimmed = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        persist { state in
            let lessonId = ScheduleEngine.lessonsForDate(state, day: date)
                .first { $0.subjectId == subjectId }?.sourceId
            state.exams.append(
                Exam(
                    id: UUID().uuidString,
                    title: trimmed,
                    description: note,
                    subjectId: subjectId,
                    date: date.iso,
                    lessonId: lessonId,
                    gradeId: nil,
                    periodId: state.periodId
                )
            )
        }
    }

    func updateExam(_ exam: Exam, title: String, subjectId: String, date: Day, note: String) {
        let trimmed = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        persist { state in
            guard let index = state.exams.firstIndex(where: { $0.id == exam.id }) else { return }
            state.exams[index].title = trimmed
            state.exams[index].description = note
            state.exams[index].subjectId = subjectId
            state.exams[index].date = date.iso
            state.exams[index].lessonId = ScheduleEngine.lessonsForDate(state, day: date)
                .first { $0.subjectId == subjectId }?.sourceId
        }
    }

    func deleteExam(_ exam: Exam) {
        persist { state in state.exams.removeAll { $0.id == exam.id } }
    }

    /// Po vložení známky písemka zmizí z aktivních a nese `gradeId`.
    func finishExam(_ exam: Exam, value: String, weight: Int) {
        persist { state in
            let grade = Grade(
                id: UUID().uuidString,
                subjectId: exam.subjectId,
                value: value,
                weight: weight,
                star: false,
                date: exam.date,
                periodId: exam.periodId.isEmpty ? state.periodId : exam.periodId,
                note: exam.title
            )
            state.grades.append(grade)
            if let index = state.exams.firstIndex(where: { $0.id == exam.id }) {
                state.exams[index].gradeId = grade.id
            }
        }
    }

    func addHomework(title: String, subjectId: String, date: Day, note: String) {
        let trimmed = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        persist { state in
            let lessonId = ScheduleEngine.lessonsForDate(state, day: date)
                .first { $0.subjectId == subjectId }?.sourceId
            state.homework.append(
                Homework(
                    id: UUID().uuidString,
                    title: trimmed,
                    description: note,
                    subjectId: subjectId,
                    date: date.iso,
                    lessonId: lessonId,
                    done: false,
                    periodId: state.periodId
                )
            )
        }
    }

    func toggleHomework(_ homework: Homework) {
        persist { state in
            if let index = state.homework.firstIndex(where: { $0.id == homework.id }) {
                state.homework[index].done.toggle()
            }
        }
    }

    func updateHomework(_ homework: Homework, title: String, subjectId: String, date: Day, note: String) {
        let trimmed = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        persist { state in
            guard let index = state.homework.firstIndex(where: { $0.id == homework.id }) else { return }
            state.homework[index].title = trimmed
            state.homework[index].description = note
            state.homework[index].subjectId = subjectId
            state.homework[index].date = date.iso
            state.homework[index].lessonId = ScheduleEngine.lessonsForDate(state, day: date)
                .first { $0.subjectId == subjectId }?.sourceId
        }
    }

    func deleteHomework(_ homework: Homework) {
        persist { state in state.homework.removeAll { $0.id == homework.id } }
    }

    // ------------------------------------------------------------------ suplování a změny

    func lessonChanges(for day: Day) -> [LessonChange] {
        state.exceptions.first { $0.date == day.iso }?.lessons ?? []
    }

    /// Změna se váže na datum, takže výchozí rozvrh zůstává beze změny.
    func saveLessonChange(_ day: Day, change: LessonChange) {
        persist { state in
            var changes = state.exceptions.first { $0.date == day.iso }?.lessons ?? []
            let matches: (LessonChange) -> Bool = { item in
                if change.extra { return item.extra && item.id == change.id }
                return !item.extra && item.sourceId == change.sourceId
            }
            if let index = changes.firstIndex(where: matches) {
                changes[index] = change
            } else {
                changes.append(change)
            }
            state.exceptions.removeAll { $0.date == day.iso }
            state.exceptions.append(DayException(date: day.iso, lessons: changes))
        }
    }

    func removeLessonChange(_ day: Day, change: LessonChange) {
        persist { state in
            guard let index = state.exceptions.firstIndex(where: { $0.date == day.iso }) else { return }
            state.exceptions[index].lessons.removeAll { item in
                change.extra ? (item.extra && item.id == change.id) : (!item.extra && item.sourceId == change.sourceId)
            }
            if state.exceptions[index].lessons.isEmpty {
                state.exceptions.remove(at: index)
            }
        }
    }

    func clearLessonChanges(_ day: Day) {
        persist { state in state.exceptions.removeAll { $0.date == day.iso } }
    }

    // ------------------------------------------------------------------ školní akce

    func saveSchoolAction(_ action: SchoolAction) {
        let trimmed = action.name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, let from = Day(iso: action.from), let to = Day(iso: action.to), from <= to else {
            return
        }
        guard (action.fromSlot == nil) == (action.toSlot == nil) else { return }
        if let fromSlot = action.fromSlot, let toSlot = action.toSlot {
            guard (0...9).contains(fromSlot), (0...9).contains(toSlot), fromSlot <= toSlot, from == to else {
                return
            }
        }
        persist { state in
            var copy = action
            copy.name = trimmed
            copy.note = action.note.trimmingCharacters(in: .whitespacesAndNewlines)
            copy.schoolYear = action.schoolYear.isEmpty ? state.settings.schoolYear : action.schoolYear
            if let index = state.schoolActions.firstIndex(where: { $0.id == copy.id }) {
                state.schoolActions[index] = copy
            } else {
                state.schoolActions.append(copy)
            }
        }
    }

    func deleteSchoolAction(_ action: SchoolAction) {
        persist { state in state.schoolActions.removeAll { $0.id == action.id } }
    }

    func schoolActions(for day: Day) -> [SchoolAction] {
        SchoolActions.forDay(state, day: day)
    }

    // ------------------------------------------------------------------ docházka

    /// Potvrzená přítomnost jen u hodin, které už skončily a nemají záznam.
    func markDayPresent(_ day: Day) {
        let lessons = ScheduleEngine.lessonsForDate(state, day: day).filter { !$0.dropped && !$0.excused }
        persist { state in
            for lesson in lessons {
                let exists = state.attendance.contains {
                    $0.date == day.iso && $0.subjectId == lesson.subjectId &&
                        ($0.lessonId == lesson.sourceId || $0.lessonId == lesson.id)
                }
                guard !exists, AttendanceEngine.hasEnded(day: day, end: lesson.end) else { continue }
                state.attendance.append(
                    AttendanceRecord(
                        id: UUID().uuidString,
                        date: day.iso,
                        subjectId: lesson.subjectId,
                        lessonId: lesson.sourceId,
                        slot: lesson.slot,
                        status: .present,
                        planned: false,
                        note: "",
                        schoolYear: state.settings.schoolYear
                    )
                )
            }
        }
    }

    func markAbsence(_ day: Day, lesson: ResolvedLesson, status: AttendanceStatus) {
        guard !lesson.excused else { return }
        persist { state in
            state.attendance.removeAll {
                $0.date == day.iso && $0.subjectId == lesson.subjectId &&
                    ($0.lessonId == lesson.sourceId || $0.lessonId == lesson.id)
            }
            state.attendance.append(
                AttendanceRecord(
                    id: UUID().uuidString,
                    date: day.iso,
                    subjectId: lesson.subjectId,
                    lessonId: lesson.sourceId,
                    slot: lesson.slot,
                    status: status,
                    planned: day > Day.today,
                    note: "",
                    schoolYear: state.settings.schoolYear
                )
            )
        }
    }

    func clearAttendance(_ day: Day, lesson: ResolvedLesson) {
        guard !lesson.excused else { return }
        persist { state in
            state.attendance.removeAll {
                $0.date == day.iso && $0.subjectId == lesson.subjectId &&
                    ($0.lessonId == lesson.sourceId || $0.lessonId == lesson.id)
            }
        }
    }

    func attendanceRecord(_ day: Day, lesson: ResolvedLesson) -> AttendanceRecord? {
        AttendanceEngine.recordFor(state.currentAttendance, day: day, lesson: lesson)
    }

    func saveAttendance(_ record: AttendanceRecord) {
        var copy = record
        copy.note = record.note.trimmingCharacters(in: .whitespacesAndNewlines)
        if copy.schoolYear.isEmpty { copy.schoolYear = state.settings.schoolYear }
        persist { state in
            state.attendance.removeAll { existing in
                existing.id != copy.id && existing.date == copy.date &&
                    existing.subjectId == copy.subjectId &&
                    (copy.lessonId.map { existing.lessonId == $0 } ?? (existing.slot == copy.slot))
            }
            if let index = state.attendance.firstIndex(where: { $0.id == copy.id }) {
                state.attendance[index] = copy
            } else {
                state.attendance.append(copy)
            }
        }
    }

    func deleteAttendance(_ record: AttendanceRecord) {
        persist { state in state.attendance.removeAll { $0.id == record.id } }
    }

    func setAttendanceEnabled(_ enabled: Bool) {
        persist { state in state.settings.attendance.enabled = enabled }
    }

    func setAttendanceScope(_ scope: AttendanceScope) {
        persist { state in state.settings.attendance.scope = scope }
    }

    // ------------------------------------------------------------------ nastavení

    func setCountry(_ countryId: String) {
        persist { state in
            state.settings.country = countryId
            state.settings.region = ""
            state.settings.springTurnus = 0
        }
        applyTimeZone()
        reloadHolidays()
    }

    func setRegion(_ regionId: String) {
        persist { state in state.settings.region = regionId }
        reloadHolidays()
    }

    func setSemester(_ semester: Int) {
        persist { state in state.settings.semester = min(max(semester, 1), 2) }
    }

    func setSchoolYearEnd(_ day: Day) {
        persist { state in
            state.settings.schoolYearEnd = day.iso
            state.settings.schoolYear = SchoolPeriods.schoolYearFor(end: day)
            state.settings.semesterBreak = SchoolPeriods.semesterBreakFor(end: day).iso
        }
    }

    /// Přepočítá svátky a prázdniny pro zvolenou zemi a oblast. Ruční volno zůstává.
    func reloadHolidays() {
        persist { state in
            let end = Day(iso: state.settings.schoolYearEnd) ?? SchoolPeriods.schoolYearEnd(today: .today)
            let generated = HolidayCatalog.holidays(
                schoolYearEnd: end,
                countryId: state.settings.country,
                regionId: state.settings.region,
                springTurnus: state.settings.springTurnus
            )
            state.holidays = state.holidays.filter { $0.source.isEmpty } + generated
        }
    }

    func fillDemoData() {
        let demo = DemoData.create(week: selectedDay)
        persist { state in
            state.subjects += demo.subjects.filter { subject in
                !state.subjects.contains { $0.id == subject.id }
            }
            state.schedule += demo.schedule.filter { lesson in
                !state.schedule.contains { $0.id == lesson.id }
            }
            state.grades += demo.grades.filter { grade in
                !state.grades.contains { $0.id == grade.id }
            }
            state.exams += demo.exams.filter { exam in
                !state.exams.contains { $0.id == exam.id }
            }
            state.homework += demo.homework.filter { item in
                !state.homework.contains { $0.id == item.id }
            }
            state.activities += demo.activities.filter { item in
                !state.activities.contains { $0.id == item.id }
            }
        }
    }

    func clearDemoData() {
        persist { state in state = DemoData.clear(state) }
    }

    var demoPresent: Bool { DemoData.present(state) }

    func exportBackup() -> String {
        BackupCodec.encode(state)
    }

    func importBackup(_ text: String) -> Bool {
        switch BackupCodec.validate(text) {
        case let .valid(imported):
            return importValidated(imported)
        case .invalid:
            return false
        }
    }

    @discardableResult
    func importValidated(_ imported: AppState) -> Bool {
        var copy = imported.normalized()
        copy.updatedAt = ISO8601DateFormatter().string(from: Date())
        copy.revision = max(copy.revision, state.revision) + 1
        state = copy
        applyTimeZone()
        save()
        return true
    }

    // ------------------------------------------------------------------ výchozí rozvrh a zvonění

    func bell(slot: Int) -> Bell? {
        state.settings.bells.first { $0.slot == slot }
    }

    /// Časy zvonění se ukládají jako `HH:mm`; neplatný zápis se ignoruje.
    func saveBell(slot: Int, start: String, end: String) {
        guard slot > 0, Day.isClock(start), Day.isClock(end) else { return }
        persist { state in
            if let index = state.settings.bells.firstIndex(where: { $0.slot == slot }) {
                state.settings.bells[index].start = start
                state.settings.bells[index].end = end
            } else {
                state.settings.bells.append(Bell(slot: slot, start: start, end: end))
            }
            state.settings.bells.sort { $0.slot < $1.slot }
        }
    }

    func removeBell(slot: Int) {
        persist { state in state.settings.bells.removeAll { $0.slot == slot } }
    }

    func addLesson(
        weekday: Int,
        slot: Int,
        subjectId: String,
        teacher: String,
        room: String,
        start: String,
        end: String
    ) {
        guard !subjectId.isEmpty, Day.isClock(start), Day.isClock(end) else { return }
        persist { state in
            state.schedule.append(
                Lesson(
                    id: UUID().uuidString,
                    weekday: min(max(weekday, 1), 7),
                    slot: max(slot, 0),
                    subjectId: subjectId,
                    teacher: teacher.trimmingCharacters(in: .whitespacesAndNewlines),
                    room: room.trimmingCharacters(in: .whitespacesAndNewlines),
                    start: start,
                    end: end
                )
            )
        }
    }

    func updateLesson(
        _ lesson: Lesson,
        weekday: Int,
        slot: Int,
        subjectId: String,
        teacher: String,
        room: String,
        start: String,
        end: String
    ) {
        guard !subjectId.isEmpty, Day.isClock(start), Day.isClock(end) else { return }
        persist { state in
            guard let index = state.schedule.firstIndex(where: { $0.id == lesson.id }) else { return }
            state.schedule[index].weekday = min(max(weekday, 1), 7)
            state.schedule[index].slot = max(slot, 0)
            state.schedule[index].subjectId = subjectId
            state.schedule[index].teacher = teacher.trimmingCharacters(in: .whitespacesAndNewlines)
            state.schedule[index].room = room.trimmingCharacters(in: .whitespacesAndNewlines)
            state.schedule[index].start = start
            state.schedule[index].end = end
        }
    }

    func deleteLesson(_ lesson: Lesson) {
        persist { state in state.schedule.removeAll { $0.id == lesson.id } }
    }

    func lessons(weekday: Int) -> [Lesson] {
        state.schedule
            .filter { $0.weekday == weekday }
            .sorted { ($0.slot, $0.start) < ($1.slot, $1.start) }
    }

    // ------------------------------------------------------------------ prázdniny

    /// Ruční volno má prázdný `source`, takže ho obnovení kalendáře nesmaže.
    func addHoliday(name: String, from: Day, to: Day) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, from <= to else { return }
        persist { state in
            state.holidays.removeAll {
                $0.source.isEmpty && $0.name == trimmed && $0.from == from.iso && $0.to == to.iso
            }
            state.holidays.append(Holiday(name: trimmed, from: from.iso, to: to.iso))
            state.holidays.sort { $0.from < $1.from }
        }
    }

    func deleteHoliday(_ holiday: Holiday) {
        persist { state in state.holidays.removeAll { $0.id == holiday.id } }
    }

    func setSpringTurnus(_ turnus: Int) {
        persist { state in state.settings.springTurnus = min(max(turnus, 0), 6) }
        reloadHolidays()
    }

    // ------------------------------------------------------------------ absence a oznámení

    func setAttendanceThreshold(_ percent: Int) {
        persist { state in state.settings.attendance.thresholdPercent = min(max(percent, 0), 100) }
    }

    func setNotifications(enabled: Bool, lessonLead: Int, testReminderHour: Int) {
        persist { state in
            state.settings.notifications.enabled = enabled
            state.settings.notifications.lessonLead = min(max(lessonLead, 0), 60)
            state.settings.notifications.testReminderHour = min(max(testReminderHour, 0), 23)
        }
    }

    // ------------------------------------------------------------------ školní rok

    /// Archivuje známky a písemky tím, že je nechá v původním pololetí a posune školní rok.
    func startNextSchoolYear(keepSubjects: Bool) {
        persist { state in
            let end = Day(iso: state.settings.schoolYearEnd) ?? SchoolPeriods.schoolYearEnd(today: .today)
            let next = SchoolPeriods.nextSchoolYearEnd(end: end)
            state.settings.schoolYearEnd = next.iso
            state.settings.schoolYear = SchoolPeriods.schoolYearFor(end: next)
            state.settings.semesterBreak = SchoolPeriods.semesterBreakFor(end: next).iso
            state.settings.semester = 1
            if !keepSubjects {
                let archivedSubjects = Set(state.grades.map(\.subjectId)).union(state.exams.map(\.subjectId))
                let scheduled = Set(state.schedule.map(\.subjectId))
                state.subjects.removeAll { subject in
                    !archivedSubjects.contains(subject.id) && !scheduled.contains(subject.id)
                }
            }
        }
        reloadHolidays()
    }

    // ------------------------------------------------------------------ odvozené hodnoty

    func schedule(for day: Day) -> DaySchedule {
        ScheduleEngine.scheduleForDate(state, day: day)
    }

    func lessons(for day: Day) -> [LessonGroup] {
        ScheduleEngine.groupLessons(ScheduleEngine.lessonsForDate(state, day: day))
    }

    func activities(for day: Day) -> [Activity] {
        ScheduleEngine.activitiesForDate(state, day: day)
    }

    func nextSchoolDay(after day: Day) -> Day? {
        var candidate = day.adding(days: 1)
        for _ in 0..<370 {
            let schedule = ScheduleEngine.scheduleForDate(state, day: candidate)
            let hasLessons = schedule.lessons.contains { !$0.dropped }
            if schedule.holiday == nil && !candidate.isWeekend && hasLessons {
                return candidate
            }
            candidate = candidate.adding(days: 1)
        }
        return nil
    }

    func activeExams() -> [Exam] {
        state.currentExams.filter { $0.gradeId == nil }.sorted { $0.date < $1.date }
    }

    func finishedExams() -> [Exam] {
        state.currentExams.filter { $0.gradeId != nil }.sorted { $0.date > $1.date }
    }

    func openHomework() -> [Homework] {
        state.currentHomework.filter { !$0.done }.sorted { $0.date < $1.date }
    }

    func finishedHomework() -> [Homework] {
        state.currentHomework.filter { $0.done }.sorted { $0.date > $1.date }
    }

    func overallAverage() -> Double? {
        Grades.weightedAverage(state.currentGrades)
    }

    func attendanceSummary(subjectId: String? = nil) -> AttendanceSummary {
        AttendanceEngine.summary(state, subjectId: subjectId)
    }
}
