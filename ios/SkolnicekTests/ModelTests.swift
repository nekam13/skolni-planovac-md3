import XCTest
@testable import SkolnicekModel

final class ModelTests: XCTestCase {

    override func setUp() {
        super.setUp()
        Day.timeZone = TimeZone(identifier: "Europe/Prague")!
        L10n.language = .cs
    }

    func testDayArithmetic() {
        let monday = Day(year: 2026, month: 3, day: 2)
        XCTAssertEqual(monday.weekday, 1)
        XCTAssertEqual(monday.weekStart, monday)
        XCTAssertEqual(monday.adding(days: 4).iso, "2026-03-06")
        XCTAssertEqual(monday.adding(weeks: 1).iso, "2026-03-09")
        XCTAssertEqual(monday.adding(days: 4).weekday, 5)
        XCTAssertTrue(monday.adding(days: 5).isWeekend)
        XCTAssertEqual(Day(iso: "2026-03-02"), monday)
        XCTAssertNil(Day(iso: "2026-02-30"))
    }

    func testEasterSunday() {
        XCTAssertEqual(Easter.sunday(year: 2026).iso, "2026-04-05")
        XCTAssertEqual(Easter.sunday(year: 2025).iso, "2025-04-20")
        XCTAssertEqual(Easter.sunday(year: 2024).iso, "2024-03-31")
    }

    func testCzechPublicHolidays() {
        let holidays = CzechHolidays().publicHolidays(year: 2026).map { $0.from }
        XCTAssertTrue(holidays.contains("2026-01-01"))
        XCTAssertTrue(holidays.contains("2026-04-03"))
        XCTAssertTrue(holidays.contains("2026-04-06"))
        XCTAssertTrue(holidays.contains("2026-05-01"))
        XCTAssertTrue(holidays.contains("2026-05-08"))
        XCTAssertTrue(holidays.contains("2026-07-05"))
        XCTAssertTrue(holidays.contains("2026-07-06"))
        XCTAssertTrue(holidays.contains("2026-09-28"))
        XCTAssertTrue(holidays.contains("2026-10-28"))
        XCTAssertTrue(holidays.contains("2026-11-17"))
        XCTAssertTrue(holidays.contains("2026-12-24"))
        XCTAssertTrue(holidays.contains("2026-12-25"))
        XCTAssertTrue(holidays.contains("2026-12-26"))
        XCTAssertEqual(holidays.count, 13)
    }

    func testCzechSpringBreakFollowsTurnus() {
        let turnusOne = CzechHolidays.springBreak(year: 2026, turnus: 1)
        XCTAssertEqual(turnusOne.from.weekday, 1)
        XCTAssertEqual(turnusOne.to, turnusOne.from.adding(days: 6))
        let turnusThree = CzechHolidays.springBreak(year: 2026, turnus: 3)
        XCTAssertEqual(turnusThree.from, turnusOne.from.adding(weeks: 2))
    }

    func testSchoolYearNormalization() {
        var settings = AppSettings()
        settings.schoolYearEnd = ""
        let normalized = SchoolPeriods.normalize(settings: settings, today: Day(year: 2026, month: 3, day: 2))
        XCTAssertEqual(normalized.schoolYearEnd, "2026-06-30")
        XCTAssertEqual(normalized.schoolYear, "2025/2026")
        XCTAssertEqual(normalized.semester, 1)
        XCTAssertEqual(SchoolPeriods.periodId(settings: normalized), "2025/2026-1")
        XCTAssertEqual(SchoolPeriods.semesterFor(end: Day(iso: normalized.schoolYearEnd)!, today: Day(year: 2026, month: 3, day: 2)), 2)
    }

    func testGradeAverage() {
        XCTAssertEqual(Grades.gradeNumber("2-"), 2.5)
        let grades = [
            Grade(subjectId: "a", value: "1", weight: 2),
            Grade(subjectId: "a", value: "2-", weight: 1),
            Grade(subjectId: "a", value: "5", weight: 5, star: true),
        ]
        XCTAssertEqual(Grades.weightedAverage(grades), 1.5)
        XCTAssertNil(Grades.weightedAverage([Grade(subjectId: "a", value: "1", weight: 1, star: true)]))
    }

    func testDoubleLessonGroupsOnlyMatchingLessons() {
        let state = DemoData.create(week: Day(year: 2026, month: 3, day: 2))
        let wednesday = Day(year: 2026, month: 3, day: 4)
        let groups = ScheduleEngine.groupLessons(ScheduleEngine.lessonsForDate(state, day: wednesday))
        let double = groups.first { $0.combined }
        XCTAssertNotNil(double)
        XCTAssertEqual(double?.lesson.subjectId, "demo-mat")
        XCTAssertEqual(double?.secondSlot, 2)
    }

    func testHolidayBlocksLessons() {
        var state = DemoData.create(week: Day(year: 2026, month: 3, day: 2))
        state.holidays = [Holiday(name: "Podzimní prázdniny", from: "2026-03-02", to: "2026-03-02")]
        let schedule = ScheduleEngine.scheduleForDate(state, day: Day(year: 2026, month: 3, day: 2))
        XCTAssertEqual(schedule.holiday?.name, "Podzimní prázdniny")
        XCTAssertTrue(schedule.lessons.isEmpty)
    }

    func testAttendanceCountsOnlyPastLessons() {
        var state = DemoData.create(week: Day(year: 2026, month: 3, day: 2))
        let monday = Day(year: 2026, month: 3, day: 2)
        state.attendance = [
            AttendanceRecord(
                id: "a1",
                date: monday.iso,
                subjectId: "demo-mat",
                lessonId: nil,
                slot: 1,
                status: .absent,
                schoolYear: state.settings.schoolYear
            )
        ]
        let summary = AttendanceEngine.summary(state, subjectId: "demo-mat", scope: .semester, today: monday)
        XCTAssertEqual(summary.missed, 1)
        XCTAssertGreaterThan(summary.totalLessons, 1)
        XCTAssertEqual(summary.percent, 100 / Double(summary.totalLessons), accuracy: 0.001)

        let noRecords = AttendanceEngine.summary(state, subjectId: "demo-mat", scope: .semester, today: monday.adding(days: -30))
        XCTAssertEqual(noRecords.missed, 0)
    }

    func testBackupRoundTrip() throws {
        let state = DemoData.create(week: Day(year: 2026, month: 3, day: 2))
        let text = BackupCodec.encode(state)
        let decoded = try BackupCodec.decode(text)
        XCTAssertEqual(decoded.subjects.count, state.subjects.count)
        XCTAssertEqual(decoded.schedule.count, state.schedule.count)
        guard case .valid = BackupCodec.validate(text) else {
            return XCTFail("Záloha musí projít validací.")
        }
    }

    func testInvalidBackupIsRejected() {
        guard case .invalid = BackupCodec.validate("{not json") else {
            return XCTFail("Neplatný JSON musí být odmítnut.")
        }
    }

    func testUnknownCountryFallsBackToCzechia() {
        XCTAssertEqual(HolidayCatalog.country("XX").id, "CZ")
        let holidays = HolidayCatalog.holidays(
            schoolYearEnd: Day(year: 2026, month: 6, day: 30),
            countryId: "XX",
            regionId: nil
        )
        XCTAssertTrue(holidays.contains { $0.name == "Den vzniku samostatného československého státu" })
    }

    func testOtherCountriesHaveHolidays() {
        let end = Day(year: 2026, month: 6, day: 30)
        for id in ["SK", "PL", "DE", "AT", "US", "UK"] {
            let holidays = HolidayCatalog.holidays(schoolYearEnd: end, countryId: id, regionId: nil)
            XCTAssertGreaterThan(holidays.count, 5, "Země \(id) musí mít svátky")
        }
    }

    func testDemoDataClearKeepsUserData() {
        var state = DemoData.create(week: Day(year: 2026, month: 3, day: 2))
        state.subjects.append(Subject(id: "user-1", name: "Volitelný seminář", abbr: "VS"))
        let cleared = DemoData.clear(state)
        XCTAssertEqual(cleared.subjects.map { $0.id }, ["user-1"])
        XCTAssertTrue(cleared.grades.isEmpty)
    }

    func testClockParsingAcceptsLooseInput() {
        XCTAssertEqual(Day.clock("7:55")?.hour, 7)
        XCTAssertEqual(Day.clock("7:55")?.minute, 55)
        XCTAssertEqual(Day.clock("07.55")?.minute, 55)
        XCTAssertEqual(Day.clock(" 8:05 ")?.hour, 8)
        XCTAssertNil(Day.clock("24:00"))
        XCTAssertNil(Day.clock("7:60"))
        XCTAssertNil(Day.clock("hodina"))
        XCTAssertTrue(Day.isClock("13:30"))
        XCTAssertFalse(Day.isClock("13"))
    }

    func testClockRoundTripThroughDate() {
        let day = Day(year: 2026, month: 3, day: 2)
        guard let date = Day.time("9:05", on: day) else {
            return XCTFail("Čas se nepodařilo převést")
        }
        XCTAssertEqual(Day.clockString(date), "09:05")
        XCTAssertEqual(Day(date: date), day)
    }

    func testBellsSortBySlotAndKeepTimes() {
        var settings = AppSettings()
        settings.bells = [
            Bell(slot: 2, start: "08:55", end: "09:40"),
            Bell(slot: 1, start: "07:55", end: "08:40"),
        ]
        let sorted = settings.bells.sorted { $0.slot < $1.slot }
        XCTAssertEqual(sorted.map(\.slot), [1, 2])
        XCTAssertEqual(sorted.first?.start, "07:55")
    }

    func testMissingKeyFallsBackToCzech() {
        L10n.language = .en
        XCTAssertEqual(L10n.t("tab.schedule"), "Timetable")
        XCTAssertEqual(L10n.t("unit.percent"), "%")
        XCTAssertEqual(L10n.t("neexistuje"), "neexistuje")
        L10n.language = .cs
    }
    func testSchoolActionExcusesAttendanceButKeepsSchedule() {
        var settings = AppSettings()
        settings.schoolYearEnd = "2026-06-30"
        settings.schoolYear = "2025/2026"
        settings.semester = 2
        settings.semesterBreak = "2026-01-31"
        settings.attendance = AttendanceSettings(enabled: true, scope: .semester, thresholdPercent: 25)
        let subject = Subject(id: "mat", name: "Matematika", abbr: "MAT")
        let lesson = Lesson(
            id: "mat-1",
            weekday: 1,
            slot: 1,
            subjectId: "mat",
            teacher: "Novák",
            room: "101",
            start: "08:00",
            end: "08:45"
        )
        var state = AppState(subjects: [subject], schedule: [lesson], settings: settings)
        state.schoolActions = [
            SchoolAction(
                id: "trip",
                name: "Výlet",
                from: "2026-02-01",
                to: "2026-03-09",
                fromSlot: 1,
                toSlot: 1,
                note: "",
                schoolYear: "2025/2026"
            ),
        ]
        let day = Day(year: 2026, month: 3, day: 2)
        let resolved = ScheduleEngine.lessonsForDate(state, day: day)
        XCTAssertEqual(resolved.count, 1)
        XCTAssertEqual(resolved.first?.subjectId, "mat")
        XCTAssertTrue(resolved.first?.excused == true)
        XCTAssertEqual(state.schedule.count, 1)
        XCTAssertEqual(state.schedule.first?.subjectId, "mat")
        let summary = AttendanceEngine.summary(
            state,
            subjectId: "mat",
            scope: .semester,
            today: day
        )
        XCTAssertEqual(summary.totalLessons, 0)
        XCTAssertEqual(summary.excused, 5)
        XCTAssertEqual(summary.missed, 0)
        XCTAssertEqual(summary.percent, 0)
    }

    func testSchoolActionBackupRoundTripAndOldBackup() throws {
        var state = DemoData.create(week: Day(year: 2026, month: 3, day: 2))
        state.schoolActions = [
            SchoolAction(
                id: "trip",
                name: "Lyžák",
                from: "2026-03-02",
                to: "2026-03-06",
                fromSlot: nil,
                toSlot: nil,
                note: "Hory",
                schoolYear: state.settings.schoolYear
            ),
        ]
        let text = BackupCodec.encode(state)
        let decoded = try BackupCodec.decode(text)
        XCTAssertEqual(decoded.schoolActions, state.schoolActions)

        guard let data = text.data(using: .utf8),
              var object = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return XCTFail("Zálohu nelze přečíst")
        }
        object.removeValue(forKey: "schoolActions")
        let oldData = try JSONSerialization.data(withJSONObject: object)
        let old = try JSONDecoder().decode(AppState.self, from: oldData)
        XCTAssertTrue(old.schoolActions.isEmpty)
        XCTAssertEqual(old.subjects.count, state.subjects.count)
    }

    func testDuplicateBackupIdsAreRejected() {
        var state = DemoData.create(week: Day(year: 2026, month: 3, day: 2))
        state.schoolActions = [
            SchoolAction(id: "same", name: "A", from: "2026-03-02", to: "2026-03-02"),
            SchoolAction(id: "same", name: "B", from: "2026-03-03", to: "2026-03-03"),
        ]
        let text = BackupCodec.encode(state)
        guard case .invalid = BackupCodec.validate(text) else {
            return XCTFail("Duplicitní ID musí být odmítnuto.")
        }
    }

}
