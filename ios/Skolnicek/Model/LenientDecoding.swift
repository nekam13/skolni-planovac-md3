import Foundation

/// Starší zálohy a webový prototyp neobsahují všechna později přidaná pole.
/// Dekodér proto u chybějících hodnot použije výchozí hodnotu modelu.
private struct AnyCodingKey: CodingKey {
    var stringValue: String
    var intValue: Int?

    init(_ value: String) {
        stringValue = value
        intValue = nil
    }

    init?(stringValue: String) {
        self.stringValue = stringValue
        intValue = nil
    }

    init?(intValue: Int) {
        stringValue = String(intValue)
        self.intValue = intValue
    }
}

private extension KeyedDecodingContainer where K == AnyCodingKey {
    func value<T: Decodable>(_ key: String, _ fallback: T) -> T {
        (try? decodeIfPresent(T.self, forKey: AnyCodingKey(key))) ?? fallback
    }

    func optional<T: Decodable>(_ key: String) -> T? {
        try? decodeIfPresent(T.self, forKey: AnyCodingKey(key))
    }
}

extension Subject {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            id: container.value("id", UUID().uuidString),
            name: container.value("name", ""),
            abbr: container.value("abbr", "")
        )
    }
}

extension Lesson {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            id: container.value("id", UUID().uuidString),
            weekday: container.value("weekday", 1),
            slot: container.value("slot", 0),
            subjectId: container.value("subjectId", ""),
            teacher: container.value("teacher", ""),
            room: container.value("room", ""),
            start: container.value("start", ""),
            end: container.value("end", "")
        )
    }
}

extension LessonChange {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init()
        id = container.optional("id")
        sourceId = container.optional("sourceId")
        extra = container.value("extra", false)
        subjectId = container.optional("subjectId")
        slot = container.optional("slot")
        teacher = container.optional("teacher")
        room = container.optional("room")
        start = container.optional("start")
        end = container.optional("end")
        note = container.optional("note")
        dropped = container.value("dropped", false)
    }
}

extension DayException {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            date: container.value("date", ""),
            lessons: container.value("lessons", [])
        )
    }
}

extension Holiday {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            name: container.value("name", ""),
            from: container.value("from", ""),
            to: container.value("to", ""),
            source: container.value("source", "")
        )
    }
}

extension Activity {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            id: container.value("id", UUID().uuidString),
            name: container.value("name", ""),
            weekday: container.value("weekday", 1),
            start: container.value("start", ""),
            end: container.value("end", ""),
            place: container.value("place", ""),
            note: container.value("note", ""),
            color: container.value("color", 210),
            icon: container.value("icon", .sport),
            date: container.value("date", "")
        )
    }
}

extension Grade {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            id: container.value("id", UUID().uuidString),
            subjectId: container.value("subjectId", ""),
            value: container.value("value", ""),
            weight: container.value("weight", 1),
            star: container.value("star", false),
            date: container.value("date", ""),
            periodId: container.value("periodId", ""),
            note: container.value("note", "")
        )
    }
}

extension Exam {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            id: container.value("id", UUID().uuidString),
            title: container.value("title", ""),
            description: container.value("description", ""),
            subjectId: container.value("subjectId", ""),
            date: container.value("date", ""),
            lessonId: container.optional("lessonId"),
            gradeId: container.optional("gradeId"),
            periodId: container.value("periodId", "")
        )
    }
}

extension Homework {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            id: container.value("id", UUID().uuidString),
            title: container.value("title", ""),
            description: container.value("description", ""),
            subjectId: container.value("subjectId", ""),
            date: container.value("date", ""),
            lessonId: container.optional("lessonId"),
            done: container.value("done", false),
            periodId: container.value("periodId", "")
        )
    }
}

extension AttendanceRecord {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            id: container.value("id", UUID().uuidString),
            date: container.value("date", ""),
            subjectId: container.value("subjectId", ""),
            lessonId: container.optional("lessonId"),
            slot: container.optional("slot"),
            status: container.value("status", .absent),
            planned: container.value("planned", false),
            note: container.value("note", ""),
            schoolYear: container.value("schoolYear", "")
        )
    }
}

extension ReportGrade {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            id: container.value("id", UUID().uuidString),
            subjectId: container.value("subjectId", ""),
            semester: container.value("semester", 1),
            value: container.value("value", ""),
            note: container.value("note", ""),
            schoolYear: container.value("schoolYear", "")
        )
    }
}

extension Bell {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            slot: container.value("slot", 0),
            start: container.value("start", ""),
            end: container.value("end", "")
        )
    }
}

extension AttendanceSettings {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            enabled: container.value("enabled", false),
            scope: container.value("scope", .semester),
            thresholdPercent: container.value("thresholdPercent", 25)
        )
    }
}

extension NotificationSettings {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            enabled: container.value("enabled", false),
            lessonLead: container.value("lessonLead", 5),
            testReminderHour: container.value("testReminderHour", 18)
        )
    }
}

extension AppSettings {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init()
        schoolYearEnd = container.value("schoolYearEnd", "")
        schoolYear = container.value("schoolYear", "")
        semester = container.value("semester", 1)
        semesterBreak = container.value("semesterBreak", "")
        bells = container.value("bells", [])
        notifications = container.value("notifications", NotificationSettings())
        attendance = container.value("attendance", AttendanceSettings())
        country = container.value("country", "")
        region = container.value("region", "")
        springTurnus = container.value("springTurnus", 0)
    }
}

extension SchoolAction {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init(
            id: container.value("id", UUID().uuidString),
            name: container.value("name", ""),
            from: container.value("from", ""),
            to: container.value("to", ""),
            fromSlot: container.optional("fromSlot"),
            toSlot: container.optional("toSlot"),
            note: container.value("note", ""),
            schoolYear: container.value("schoolYear", "")
        )
    }
}

extension AppState {
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: AnyCodingKey.self)
        self.init()
        version = container.value("version", 1)
        subjects = container.value("subjects", [])
        schedule = container.value("schedule", [])
        exceptions = container.value("exceptions", [])
        holidays = container.value("holidays", [])
        grades = container.value("grades", [])
        exams = container.value("exams", [])
        homework = container.value("homework", [])
        attendance = container.value("attendance", [])
        reportGrades = container.value("reportGrades", [])
        activities = container.value("activities", [])
        schoolActions = container.value("schoolActions", [])
        settings = container.value("settings", AppSettings())
        updatedAt = container.optional("updatedAt")
        revision = container.value("revision", 0)
    }
}
