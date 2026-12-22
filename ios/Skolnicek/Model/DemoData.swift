import Foundation

/// Vzorová data pro první spuštění a zkoušení aplikace. Označená jsou
/// jednoznačnými ID (`demo-`), takže je jde zase smazat bez ztráty vlastních dat.
enum DemoData {

    static let marker = "demo-"

    static let bells: [(slot: Int, start: String, end: String)] = [
        (0, "07:10", "07:55"),
        (1, "08:00", "08:45"),
        (2, "08:55", "09:40"),
        (3, "09:50", "10:35"),
        (4, "10:45", "11:30"),
        (5, "11:40", "12:25"),
        (6, "12:35", "13:20"),
        (7, "13:30", "14:15"),
    ]

    static func create(week: Day = .today) -> AppState {
        let monday = week.weekStart
        let subjects = [
            Subject(id: "demo-mat", name: "Matematika", abbr: "M"),
            Subject(id: "demo-ces", name: "Český jazyk", abbr: "ČJ"),
            Subject(id: "demo-ang", name: "Anglický jazyk", abbr: "AJ"),
            Subject(id: "demo-inf", name: "Informatika", abbr: "INF"),
            Subject(id: "demo-dej", name: "Dějepis", abbr: "D"),
            Subject(id: "demo-fyz", name: "Fyzika", abbr: "F"),
            Subject(id: "demo-tsv", name: "Tělesná výchova", abbr: "TV"),
        ]

        let plan: [(weekday: Int, slot: Int, subject: String, teacher: String, room: String)] = [
            (1, 1, "demo-mat", "Nováková", "204"),
            (1, 2, "demo-ces", "Dvořáková", "101"),
            (1, 3, "demo-ang", "Smith", "305"),
            (1, 4, "demo-inf", "Havlík", "PC1"),
            (1, 5, "demo-dej", "Kratochvíl", "112"),
            (2, 1, "demo-fyz", "Beneš", "207"),
            (2, 2, "demo-mat", "Nováková", "204"),
            (2, 3, "demo-ces", "Dvořáková", "101"),
            (2, 4, "demo-ang", "Smith", "305"),
            (2, 5, "demo-tsv", "Pokorná", "Tělocvična"),
            (3, 1, "demo-mat", "Nováková", "204"),
            (3, 2, "demo-mat", "Nováková", "204"),
            (3, 3, "demo-inf", "Havlík", "PC1"),
            (3, 4, "demo-dej", "Kratochvíl", "112"),
            (3, 5, "demo-ces", "Dvořáková", "101"),
            (4, 1, "demo-ang", "Smith", "305"),
            (4, 2, "demo-fyz", "Beneš", "207"),
            (4, 3, "demo-mat", "Nováková", "204"),
            (4, 4, "demo-tsv", "Pokorná", "Tělocvična"),
            (4, 5, "demo-inf", "Havlík", "PC1"),
            (5, 1, "demo-ces", "Dvořáková", "101"),
            (5, 2, "demo-dej", "Kratochvíl", "112"),
            (5, 3, "demo-ang", "Smith", "305"),
            (5, 4, "demo-mat", "Nováková", "204"),
        ]

        let lessons = plan.enumerated().map { index, item -> Lesson in
            let bell = bells.first { $0.slot == item.slot } ?? bells[1]
            return Lesson(
                id: "demo-l-\(index)",
                weekday: item.weekday,
                slot: item.slot,
                subjectId: item.subject,
                teacher: item.teacher,
                room: item.room,
                start: bell.start,
                end: bell.end
            )
        }

        let period = SchoolPeriods.periodId(settings: settings(today: week))
        let grades = [
            Grade(id: "demo-g1", subjectId: "demo-mat", value: "1", weight: 2, date: monday.iso, periodId: period),
            Grade(id: "demo-g2", subjectId: "demo-mat", value: "2-", weight: 1, date: monday.adding(days: 1).iso, periodId: period),
            Grade(id: "demo-g3", subjectId: "demo-ces", value: "1", weight: 1, date: monday.iso, periodId: period),
            Grade(id: "demo-g4", subjectId: "demo-ang", value: "2", weight: 2, date: monday.adding(days: 2).iso, periodId: period),
            Grade(id: "demo-g5", subjectId: "demo-fyz", value: "3", weight: 1, date: monday.adding(days: 1).iso, periodId: period),
            Grade(id: "demo-g6", subjectId: "demo-dej", value: "1", weight: 1, star: true, date: monday.iso, periodId: period),
        ]

        let exams = [
            Exam(
                id: "demo-e1",
                title: "Čtvrtletní písemka",
                description: "Kapitoly 1–4",
                subjectId: "demo-mat",
                date: monday.adding(days: 2).iso,
                lessonId: nil,
                gradeId: nil,
                periodId: period
            ),
            Exam(
                id: "demo-e2",
                title: "Slohová práce",
                description: "",
                subjectId: "demo-ces",
                date: monday.adding(days: 3).iso,
                lessonId: nil,
                gradeId: nil,
                periodId: period
            ),
        ]

        let homework = [
            Homework(
                id: "demo-h1",
                title: "Cvičení 12/5",
                description: "",
                subjectId: "demo-mat",
                date: monday.adding(days: 1).iso,
                lessonId: nil,
                done: false,
                periodId: period
            ),
            Homework(
                id: "demo-h2",
                title: "Přečíst kapitolu 3",
                description: "",
                subjectId: "demo-ces",
                date: monday.adding(days: 2).iso,
                lessonId: nil,
                done: false,
                periodId: period
            ),
        ]

        let activities = [
            Activity(
                id: "demo-a1",
                name: "Fotbal",
                weekday: 1,
                start: "16:00",
                end: "17:30",
                place: "Hřiště",
                note: "",
                color: 140,
                icon: .sport
            ),
            Activity(
                id: "demo-a2",
                name: "Kytara",
                weekday: 3,
                start: "15:00",
                end: "16:00",
                place: "ZUŠ",
                note: "",
                color: 260,
                icon: .music
            ),
        ]

        return AppState(
            subjects: subjects,
            schedule: lessons,
            holidays: HolidayCatalog.holidays(
                schoolYearEnd: SchoolPeriods.schoolYearEnd(today: week),
                countryId: "CZ",
                regionId: "JHM"
            ),
            grades: grades,
            exams: exams,
            homework: homework,
            attendance: [],
            reportGrades: [],
            activities: activities,
            settings: settings(today: week)
        ).normalized(today: week)
    }

    static func settings(today: Day = .today) -> AppSettings {
        var settings = AppSettings()
        settings.schoolYearEnd = SchoolPeriods.schoolYearEnd(today: today).iso
        settings.schoolYear = SchoolPeriods.schoolYearFor(end: SchoolPeriods.schoolYearEnd(today: today))
        settings.semester = SchoolPeriods.semesterFor(end: SchoolPeriods.schoolYearEnd(today: today), today: today)
        settings.semesterBreak = SchoolPeriods.semesterBreakFor(end: SchoolPeriods.schoolYearEnd(today: today)).iso
        settings.bells = bells.map { Bell(slot: $0.slot, start: $0.start, end: $0.end) }
        settings.attendance = AttendanceSettings(enabled: true, scope: .semester, thresholdPercent: 25)
        settings.country = "CZ"
        settings.region = "JHM"
        return settings
    }

    /// Smaže jen vzorová data, uživatelská zůstanou.
    static func clear(_ state: AppState) -> AppState {
        var copy = state
        copy.subjects = state.subjects.filter { !$0.id.hasPrefix(marker) }
        copy.schedule = state.schedule.filter { !$0.id.hasPrefix(marker) }
        copy.grades = state.grades.filter { !$0.id.hasPrefix(marker) }
        copy.exams = state.exams.filter { !$0.id.hasPrefix(marker) }
        copy.homework = state.homework.filter { !$0.id.hasPrefix(marker) }
        copy.activities = state.activities.filter { !$0.id.hasPrefix(marker) }
        copy.attendance = state.attendance.filter { !$0.id.hasPrefix(marker) }
        copy.schoolActions = state.schoolActions.filter { !$0.id.hasPrefix(marker) }
        return copy
    }

    static func present(_ state: AppState) -> Bool {
        state.subjects.contains { $0.id.hasPrefix(marker) } ||
            state.schedule.contains { $0.id.hasPrefix(marker) } ||
            state.grades.contains { $0.id.hasPrefix(marker) } ||
            state.exams.contains { $0.id.hasPrefix(marker) } ||
            state.homework.contains { $0.id.hasPrefix(marker) } ||
            state.schoolActions.contains { $0.id.hasPrefix(marker) }
    }
}

/// Barva předmětu je stabilní hash názvu, ne náhoda.
enum SubjectPalette {

    static func hue(_ name: String) -> Int {
        var hash: UInt32 = 2_166_136_261
        for scalar in name.unicodeScalars {
            hash = (hash ^ scalar.value) &* 16_777_619
        }
        return Int(hash % 360)
    }

    /// Barva pro SwiftUI je v UI vrstvě; tady zůstává jen čistý výpočet.
    static func saturation(_ name: String) -> Double {
        let hue = hue(name)
        return hue % 2 == 0 ? 0.42 : 0.36
    }
}
