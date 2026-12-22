import Foundation

/// Doménový model. Klíče JSONu jsou shodné s Androidem (`cz.skolnicek.app`),
/// takže záloha, párovací soubor i synchronizace fungují mezi platformami.

struct Subject: Codable, Identifiable, Hashable {
    var id: String
    var name: String
    var abbr: String

    init(id: String = UUID().uuidString, name: String, abbr: String) {
        self.id = id
        self.name = name
        self.abbr = abbr
    }
}

struct Lesson: Codable, Identifiable, Hashable {
    var id: String
    var weekday: Int
    var slot: Int
    var subjectId: String
    var teacher: String = ""
    var room: String = ""
    var start: String
    var end: String
}

struct LessonChange: Codable, Hashable {
    var id: String?
    var sourceId: String?
    var extra: Bool = false
    var subjectId: String?
    var slot: Int?
    var teacher: String?
    var room: String?
    var start: String?
    var end: String?
    var note: String?
    var dropped: Bool = false
}

struct DayException: Codable, Hashable {
    var date: String
    var lessons: [LessonChange] = []
}

struct Holiday: Codable, Hashable, Identifiable {
    var name: String
    var from: String
    var to: String
    /// Prázdné u ručně zadaného volna, `HolidayCatalog.source` u dat z kalendáře země.
    var source: String = ""

    var id: String { "\(name)|\(from)|\(to)" }

    init(name: String, from: String, to: String, source: String = "") {
        self.name = name
        self.from = from
        self.to = to
        self.source = source
    }
}

enum ActivityIcon: String, Codable, CaseIterable {
    case sport = "SPORT"
    case music = "MUSIC"
    case art = "ART"
    case club = "CLUB"
    case school = "SCHOOL"
    case other = "OTHER"
}

struct Activity: Codable, Identifiable, Hashable {
    var id: String
    var name: String
    var weekday: Int
    var start: String
    var end: String
    var place: String = ""
    var note: String = ""
    var color: Int = 210
    var icon: ActivityIcon = .sport
    /// Prázdné datum znamená opakování každý týden ve `weekday`.
    var date: String = ""

    func occursOn(_ day: Day) -> Bool {
        date.isEmpty ? weekday == day.weekday : date == day.iso
    }
}

struct Grade: Codable, Identifiable, Hashable {
    var id: String
    var subjectId: String
    var value: String
    var weight: Int
    var star: Bool = false
    var date: String = ""
    var periodId: String = ""
    var note: String = ""

    init(
        id: String = UUID().uuidString,
        subjectId: String,
        value: String,
        weight: Int = 1,
        star: Bool = false,
        date: String = "",
        periodId: String = "",
        note: String = ""
    ) {
        self.id = id
        self.subjectId = subjectId
        self.value = value
        self.weight = weight
        self.star = star
        self.date = date
        self.periodId = periodId
        self.note = note
    }
}

struct Exam: Codable, Identifiable, Hashable {
    var id: String
    var title: String
    var description: String = ""
    var subjectId: String
    var date: String
    var lessonId: String?
    var gradeId: String?
    var periodId: String = ""
}

struct Homework: Codable, Identifiable, Hashable {
    var id: String
    var title: String
    var description: String = ""
    var subjectId: String
    var date: String
    var lessonId: String?
    var done: Bool = false
    var periodId: String = ""
}

enum AttendanceStatus: String, Codable, CaseIterable {
    case present = "PRESENT"
    case absent = "ABSENT"
    case late = "LATE"
    case early = "EARLY"
}

struct AttendanceRecord: Codable, Identifiable, Hashable {
    var id: String
    var date: String
    var subjectId: String
    var lessonId: String?
    var slot: Int?
    var status: AttendanceStatus = .absent
    var planned: Bool = false
    var note: String = ""
    var schoolYear: String = ""
}

struct ReportGrade: Codable, Identifiable, Hashable {
    var id: String
    var subjectId: String
    var semester: Int
    var value: String
    var note: String = ""
    var schoolYear: String = ""
}

enum AttendanceScope: String, Codable, CaseIterable {
    case semester = "SEMESTER"
    case schoolYear = "SCHOOL_YEAR"
}

struct AttendanceSettings: Codable, Hashable {
    var enabled: Bool = false
    var scope: AttendanceScope = .semester
    var thresholdPercent: Int = 25
}

struct Bell: Codable, Hashable, Identifiable {
    var slot: Int
    var start: String
    var end: String

    var id: Int { slot }
}

struct NotificationSettings: Codable, Hashable {
    var enabled: Bool = false
    var lessonLead: Int = 5
    var testReminderHour: Int = 18
}

struct AppSettings: Codable, Hashable {
    var schoolYearEnd: String = ""
    var schoolYear: String = ""
    var semester: Int = 1
    var semesterBreak: String = ""
    var bells: [Bell] = []
    var notifications: NotificationSettings = NotificationSettings()
    var attendance: AttendanceSettings = AttendanceSettings()
    /// Kód země, pro kterou se počítají svátky a prázdniny (`CZ`, `SK`, `PL`, `DE`, `AT`, `US`, `UK`).
    var country: String = ""
    /// Kód regionu v rámci země (kraj, spolková země, stát USA, část UK).
    var region: String = ""
    /// Vybraný turnus jarních prázdnin 1–6; 0 znamená výchozí turnus kraje.
    var springTurnus: Int = 0
}

struct AppState: Codable, Hashable {
    var version: Int = 1
    var subjects: [Subject] = []
    var schedule: [Lesson] = []
    var exceptions: [DayException] = []
    var holidays: [Holiday] = []
    var grades: [Grade] = []
    var exams: [Exam] = []
    var homework: [Homework] = []
    var attendance: [AttendanceRecord] = []
    var reportGrades: [ReportGrade] = []
    var activities: [Activity] = []
    var schoolActions: [SchoolAction] = []
    var settings: AppSettings = AppSettings()
    var updatedAt: String?
    var revision: Int = 0

    var isEmpty: Bool {
        subjects.isEmpty && schedule.isEmpty && grades.isEmpty && exams.isEmpty &&
            homework.isEmpty && attendance.isEmpty && reportGrades.isEmpty &&
            holidays.isEmpty && exceptions.isEmpty && activities.isEmpty && schoolActions.isEmpty
    }

    var periodId: String { SchoolPeriods.periodId(settings: settings) }

    var currentGrades: [Grade] {
        grades.filter { $0.periodId.isEmpty || $0.periodId == periodId }
    }

    var currentExams: [Exam] {
        exams.filter { $0.periodId.isEmpty || $0.periodId == periodId }
    }

    var currentHomework: [Homework] {
        homework.filter { $0.periodId.isEmpty || $0.periodId == periodId }
    }

    var currentAttendance: [AttendanceRecord] {
        attendance.filter { $0.schoolYear.isEmpty || $0.schoolYear == settings.schoolYear }
    }

    var currentReportGrades: [ReportGrade] {
        reportGrades.filter { $0.schoolYear.isEmpty || $0.schoolYear == settings.schoolYear }
    }

    var currentSchoolActions: [SchoolAction] {
        schoolActions
            .filter { $0.schoolYear.isEmpty || $0.schoolYear == settings.schoolYear }
            .sorted { ($0.from, $0.to, $0.name) < ($1.from, $1.to, $1.name) }
    }

    func subject(_ subjectId: String) -> Subject {
        subjects.first { $0.id == subjectId } ?? Subject(id: subjectId, name: L10n.t("subject.unknown"), abbr: "?")
    }

    func subjectName(_ subjectId: String) -> String { subject(subjectId).name }

    func normalized(today: Day = .today) -> AppState {
        let normalizedSettings = SchoolPeriods.normalize(settings: settings, today: today)
        let period = SchoolPeriods.periodId(settings: normalizedSettings)
        var copy = self
        copy.settings = normalizedSettings
        copy.grades = grades.map { grade in
            var grade = grade
            if grade.periodId.isEmpty { grade.periodId = period }
            return grade
        }
        copy.exams = exams.map { exam in
            var exam = exam
            if exam.periodId.isEmpty { exam.periodId = period }
            return exam
        }
        copy.homework = homework.map { item in
            var item = item
            if item.periodId.isEmpty { item.periodId = period }
            return item
        }
        copy.attendance = attendance.map { record in
            var record = record
            if record.schoolYear.isEmpty { record.schoolYear = normalizedSettings.schoolYear }
            return record
        }
        copy.reportGrades = reportGrades.map { grade in
            var grade = grade
            if grade.schoolYear.isEmpty { grade.schoolYear = normalizedSettings.schoolYear }
            return grade
        }
        copy.schoolActions = schoolActions.map { action in
            var action = action
            if action.schoolYear.isEmpty { action.schoolYear = normalizedSettings.schoolYear }
            return action
        }
        return copy
    }
}

/// Hodina po složení výchozího rozvrhu, suplování a mimořádných hodin.
struct ResolvedLesson: Identifiable, Hashable {
    var id: String
    var sourceId: String
    var subjectId: String
    var slot: Int
    var teacher: String
    var room: String
    var start: String
    var end: String
    var note: String = ""
    var dropped: Bool = false
    var changed: Bool = false
    var extra: Bool = false
    var schoolActionName: String = ""

    var isPractice: Bool { !note.isEmpty }
    var excused: Bool { !schoolActionName.isEmpty }
    var detail: String { [teacher, room].filter { !$0.isEmpty }.joined(separator: " · ") }
}

struct DaySchedule: Hashable {
    var holiday: Holiday?
    var lessons: [ResolvedLesson]
    var schoolActions: [SchoolAction] = []
}

struct LessonGroup: Identifiable, Hashable {
    var lesson: ResolvedLesson
    var end: String
    var combined: Bool
    var combinedIds: [String]
    var secondSlot: Int?

    var id: String { lesson.id }
}

struct AttachedExam: Identifiable, Hashable {
    var exam: Exam
    var lesson: ResolvedLesson?
    var id: String { exam.id }
}

struct AttachedHomework: Identifiable, Hashable {
    var homework: Homework
    var lesson: ResolvedLesson?
    var id: String { homework.id }
}
