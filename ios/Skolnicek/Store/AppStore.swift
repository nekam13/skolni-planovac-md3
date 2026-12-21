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

    func deleteSubject(_ subject: Subject) {
        persist { state in
            state.subjects.removeAll { $0.id == subject.id }
            state.grades.removeAll { $0.subjectId == subject.id }
            state.exams.removeAll { $0.subjectId == subject.id }
            state.homework.removeAll { $0.subjectId == subject.id }
            state.attendance.removeAll { $0.subjectId == subject.id }
            state.reportGrades.removeAll { $0.subjectId == subject.id }
            state.schedule.removeAll { $0.subjectId == subject.id }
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

    func deleteGrade(_ grade: Grade) {
        persist { state in state.grades.removeAll { $0.id == grade.id } }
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

    func deleteHomework(_ homework: Homework) {
        persist { state in state.homework.removeAll { $0.id == homework.id } }
    }

    // ------------------------------------------------------------------ docházka

    /// Potvrzená přítomnost jen u hodin, které už skončily a nemají záznam.
    func markDayPresent(_ day: Day) {
        let lessons = ScheduleEngine.lessonsForDate(state, day: day).filter { !$0.dropped }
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
        persist { state in
            state.attendance.removeAll {
                $0.date == day.iso && $0.subjectId == lesson.subjectId && $0.lessonId == lesson.sourceId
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

    func attendanceRecord(_ day: Day, lesson: ResolvedLesson) -> AttendanceRecord? {
        AttendanceEngine.recordFor(state.currentAttendance, day: day, lesson: lesson)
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
            var copy = imported.normalized()
            copy.updatedAt = ISO8601DateFormatter().string(from: Date())
            copy.revision = max(copy.revision, state.revision) + 1
            state = copy
            applyTimeZone()
            save()
            return true
        case .invalid:
            return false
        }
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
