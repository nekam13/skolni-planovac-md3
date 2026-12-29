/* Demo data and calculations. Mirrors the rules described in the Android app. */
window.SK_DATA = (function () {
  const STORAGE_KEY = "skolnicek-demo-state-v1";
  const SCHEMA = 1;

  const SUBJECTS = [
    { id: "mat", name: "Matematika", nameEn: "Mathematics", abbr: "M" },
    { id: "ces", name: "Český jazyk", nameEn: "Czech", abbr: "ČJ" },
    { id: "ang", name: "Anglický jazyk", nameEn: "English", abbr: "AJ" },
    { id: "inf", name: "Informatika", nameEn: "Computer science", abbr: "INF" },
    { id: "dej", name: "Dějepis", nameEn: "History", abbr: "D" },
    { id: "fyz", name: "Fyzika", nameEn: "Physics", abbr: "F" },
  ];

  const TEACHER_ROOM = [
    ["mat", "Nováková", "204"],
    ["ces", "Svoboda", "108"],
    ["ang", "Dvořák", "305"],
    ["inf", "Král", "PC 2"],
    ["fyz", "Beneš", "212"],
    ["dej", "Černá", "107"],
  ];

  const WEEK_PATTERN = {
    1: [0, 1, 2, 3, 0],
    2: [2, 0, 4, 1, 5],
    3: [1, 3, 0, 0, 2],
    4: [0, 4, 2, 3, 5],
    5: [5, 1, 0, 2],
  };

  const QUOTES = [
    { cs: ["Tajemství, jak se posouvat dál, je začít.", "Mark Twain"], en: ["The secret of getting ahead is getting started.", "Mark Twain"] },
    { cs: ["Úspěch je součet malých snah opakovaných den za dnem.", "Robert Collier"], en: ["Success is the sum of small efforts repeated day in and day out.", "Robert Collier"] },
    { cs: ["Vzdělání je nejmocnější zbraň, kterou můžeš použít ke změně světa.", "Nelson Mandela"], en: ["Education is the most powerful weapon which you can use to change the world.", "Nelson Mandela"] },
    { cs: ["Nikdy nepřekonáš oceán, když se budeš bát, že ztratíš břeh z dohledu.", "Kryštof Kolumbus"], en: ["You will never cross the ocean unless you have the courage to lose sight of the shore.", "Christopher Columbus"] },
    { cs: ["Jediný způsob, jak odvést skvělou práci, je milovat to, co děláš.", "Steve Jobs"], en: ["The only way to do great work is to love what you do.", "Steve Jobs"] },
    { cs: ["Padni sedmkrát, postav se osmkrát.", "japonské přísloví"], en: ["Fall seven times, stand up eight.", "Japanese proverb"] },
    { cs: ["Nejdůležitější je nepřestat se ptát.", "Albert Einstein"], en: ["The important thing is not to stop questioning.", "Albert Einstein"] },
    { cs: ["Dokonalost není čin, ale zvyk.", "Will Durant"], en: ["We are what we repeatedly do. Excellence, then, is not an act, but a habit.", "Will Durant"] },
    { cs: ["Budoucnost patří těm, kdo věří v krásu svých snů.", "Eleanor Roosevelt"], en: ["The future belongs to those who believe in the beauty of their dreams.", "Eleanor Roosevelt"] },
    { cs: ["Začni tam, kde jsi. Použij to, co máš. Udělej to, co můžeš.", "Arthur Ashe"], en: ["Start where you are. Use what you have. Do what you can.", "Arthur Ashe"] },
  ];

  function pad(n) {
    return String(n).padStart(2, "0");
  }

  function toISO(date) {
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
  }

  function parseISO(value) {
    if (!value) return null;
    const parts = String(value).split("-").map(Number);
    if (parts.length !== 3 || parts.some((n) => !Number.isFinite(n))) return null;
    return new Date(parts[0], parts[1] - 1, parts[2], 12, 0, 0, 0);
  }

  function addDays(date, days) {
    const next = new Date(date.getTime());
    next.setDate(next.getDate() + days);
    return next;
  }

  function startOfWeek(date) {
    const d = new Date(date.getFullYear(), date.getMonth(), date.getDate(), 12);
    const day = d.getDay() || 7;
    return addDays(d, 1 - day);
  }

  function isWeekend(date) {
    const day = date.getDay();
    return day === 0 || day === 6;
  }

  function nextSchoolDay(date, includeToday = true) {
    let d = includeToday ? new Date(date.getTime()) : addDays(date, 1);
    while (isWeekend(d)) d = addDays(d, 1);
    return d;
  }

  function weekday(date) {
    return date.getDay() || 7;
  }

  function sameDay(a, b) {
    return toISO(a) === toISO(b);
  }

  function schoolYearEnd(today) {
    const year = today.getFullYear() + (today.getMonth() + 1 >= 7 ? 1 : 0);
    return `${year}-06-30`;
  }

  function schoolYearFor(end) {
    const date = parseISO(end);
    return `${date.getFullYear() - 1}/${date.getFullYear()}`;
  }

  function semesterBreakFor(end) {
    const date = parseISO(end);
    return `${date.getFullYear()}-01-31`;
  }

  function semesterFor(end, today) {
    return today > parseISO(semesterBreakFor(end)) ? 2 : 1;
  }

  function periodId(state) {
    return `${state.settings.schoolYear}-${state.settings.semester}`;
  }

  function currentGrades(state) {
    const id = periodId(state);
    return state.grades.filter((g) => !g.periodId || g.periodId === id);
  }

  function currentExams(state) {
    const id = periodId(state);
    return state.exams.filter((e) => !e.periodId || e.periodId === id);
  }

  function currentHomework(state) {
    const id = periodId(state);
    return state.homework.filter((h) => !h.periodId || h.periodId === id);
  }

  function currentAttendance(state) {
    return state.attendance.filter((a) => !a.schoolYear || a.schoolYear === state.settings.schoolYear);
  }

  function currentReportGrades(state) {
    return state.reportGrades.filter((r) => !r.schoolYear || r.schoolYear === state.settings.schoolYear);
  }

  function uid(prefix) {
    return `${prefix}-${Math.random().toString(36).slice(2, 9)}`;
  }

  function defaultBells() {
    return Array.from({ length: 10 }, (_, index) => ({
      slot: index,
      start: `${pad(7 + index)}:00`,
      end: `${pad(7 + index)}:45`,
    }));
  }

  function hasSubjectOn(schedule, subjectId, date) {
    return schedule.some((lesson) => lesson.weekday === weekday(date) && lesson.subjectId === subjectId);
  }

  function nextExamDate(schedule, today) {
    const sundayBased = today.getDay();
    const raw = (8 - sundayBased) % 7;
    let offset = raw === 0 ? 2 : raw;
    let date = addDays(today, offset);
    for (let i = 0; i < 14; i += 1) {
      if (!isWeekend(date) && hasSubjectOn(schedule, "mat", date)) return date;
      date = addDays(date, 1);
    }
    return nextSchoolDay(today, false);
  }

  function createDemoState(today = new Date()) {
    const end = schoolYearEnd(today);
    const semester = semesterFor(end, today);
    const selected = nextSchoolDay(today, true);
    const settings = {
      schoolYearEnd: end,
      schoolYear: schoolYearFor(end),
      semester,
      semesterBreak: semesterBreakFor(end),
      bells: defaultBells(),
      notifications: { enabled: false, lessonLead: 5, testReminderHour: 18 },
      attendance: { enabled: true, scope: "SCHOOL_YEAR", thresholdPercent: 20 },
      country: "CZ",
      region: "JHM",
      springTurnus: 0,
    };

    const schedule = [];
    Object.entries(WEEK_PATTERN).forEach(([day, pattern]) => {
      pattern.forEach((subjectIndex, index) => {
        const [subjectId, teacher, room] = TEACHER_ROOM[subjectIndex];
        schedule.push({
          id: `d-${day}-${index}`,
          weekday: Number(day),
          slot: index + 1,
          subjectId,
          teacher,
          room,
          start: `${pad(8 + index)}:00`,
          end: `${pad(8 + index)}:45`,
        });
      });
    });

    const examDate = nextExamDate(schedule, today);
    const examLesson = schedule.find((lesson) => lesson.weekday === weekday(examDate) && lesson.subjectId === "mat");

    const selectedLessons = schedule.filter((lesson) => lesson.weekday === weekday(selected));
    const changed = selectedLessons[0];
    const exceptions = changed
      ? [
          {
            date: toISO(selected),
            lessons: [
              {
                sourceId: changed.id,
                teacher: "Novotný",
                room: "204",
                note: "Suplování",
              },
            ],
          },
        ]
      : [];

    const state = {
      version: SCHEMA,
      subjects: SUBJECTS.map((s) => ({ ...s })),
      schedule,
      exceptions,
      holidays: [],
      grades: [
        { id: uid("g"), subjectId: "mat", value: "1", weight: 2, star: false, date: toISO(addDays(today, -110)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Ústní zkoušení" },
        { id: uid("g"), subjectId: "mat", value: "2", weight: 3, star: false, date: toISO(addDays(today, -75)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Test" },
        { id: uid("g"), subjectId: "mat", value: "1-", weight: 2, star: false, date: toISO(addDays(today, -40)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Domácí úkol" },
        { id: uid("g"), subjectId: "mat", value: "2", weight: 3, star: false, date: toISO(addDays(today, -2)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Ústní zkoušení" },
        { id: uid("g"), subjectId: "mat", value: "1-", weight: 2, star: true, date: toISO(addDays(today, -1)), periodId: `${schoolYearFor(end)}-${semester}`, note: "" },
        { id: uid("g"), subjectId: "ces", value: "2", weight: 2, star: false, date: toISO(addDays(today, -100)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Slohová práce" },
        { id: uid("g"), subjectId: "ces", value: "3", weight: 1, star: false, date: toISO(addDays(today, -60)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Diktát" },
        { id: uid("g"), subjectId: "ces", value: "2-", weight: 2, star: false, date: toISO(addDays(today, -4)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Slohová práce" },
        { id: uid("g"), subjectId: "ang", value: "1", weight: 1, star: false, date: toISO(addDays(today, -95)), periodId: `${schoolYearFor(end)}-${semester}`, note: "" },
        { id: uid("g"), subjectId: "ang", value: "1-", weight: 2, star: false, date: toISO(addDays(today, -50)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Test" },
        { id: uid("g"), subjectId: "ang", value: "1", weight: 1, star: false, date: toISO(addDays(today, -3)), periodId: `${schoolYearFor(end)}-${semester}`, note: "" },
        { id: uid("g"), subjectId: "inf", value: "1", weight: 2, star: false, date: toISO(addDays(today, -85)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Projekt" },
        { id: uid("g"), subjectId: "inf", value: "1", weight: 1, star: false, date: toISO(addDays(today, -20)), periodId: `${schoolYearFor(end)}-${semester}`, note: "" },
        { id: uid("g"), subjectId: "dej", value: "1", weight: 2, star: false, date: toISO(addDays(today, -70)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Referát" },
        { id: uid("g"), subjectId: "dej", value: "2", weight: 1, star: false, date: toISO(addDays(today, -15)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Test" },
        { id: uid("g"), subjectId: "fyz", value: "2", weight: 2, star: false, date: toISO(addDays(today, -80)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Laboratorní práce" },
        { id: uid("g"), subjectId: "fyz", value: "1-", weight: 2, star: false, date: toISO(addDays(today, -30)), periodId: `${schoolYearFor(end)}-${semester}`, note: "Test" },
        { id: uid("g"), subjectId: "fyz", value: "2", weight: 1, star: false, date: toISO(addDays(today, -10)), periodId: `${schoolYearFor(end)}-${semester}`, note: "" },
      ],
      exams: [
        {
          id: uid("e"),
          title: "Písemka z matematiky",
          description: "Kapitola: lineární rovnice",
          subjectId: "mat",
          date: toISO(examDate),
          lessonId: examLesson ? examLesson.id : null,
          gradeId: null,
          periodId: `${schoolYearFor(end)}-${semester}`,
        },
      ],
      homework: [
        {
          id: uid("h"),
          title: "Pracovní list – lineární rovnice",
          description: "Dopočítat příklady 1–5 a připravit si sešit.",
          subjectId: "mat",
          date: toISO(examDate),
          lessonId: examLesson ? examLesson.id : null,
          done: false,
          periodId: `${schoolYearFor(end)}-${semester}`,
        },
      ],
      attendance: [],
      reportGrades: [
        { id: uid("r"), subjectId: "mat", semester: 1, value: "1", note: "Vysvědčení", schoolYear: schoolYearFor(end) },
        { id: uid("r"), subjectId: "ces", semester: 2, value: "2", note: "Vysvědčení", schoolYear: schoolYearFor(end) },
      ],
      activities: [
        { id: "act-fotbal", name: "Fotbal", nameEn: "Football", weekday: 2, start: "17:00", end: "18:30", place: "Hřiště u školy", placeEn: "School pitch", note: "Trénink", noteEn: "Training", icon: "SPORT" },
        { id: "act-zus", name: "ZUŠ · klavír", nameEn: "Music school · piano", weekday: 3, start: "15:00", end: "15:45", place: "ZUŠ", placeEn: "Music school", note: "", icon: "MUSIC" },
        { id: "act-robot", name: "Kroužek robotiky", nameEn: "Robotics club", weekday: 5, start: "15:00", end: "16:00", place: "Dílna", placeEn: "Workshop", note: "", icon: "CLUB" },
      ],
      schoolActions: [],
      settings,
      revision: 1,
      updatedAt: new Date().toISOString(),
    };

    // Five sample attendance records from the last school days.
    const attendance = [];
    let cursor = addDays(today, -1);
    let absentDays = 0;
    let lateDays = 0;
    while (attendance.length < 5 && absentDays + lateDays < 12) {
      if (!isWeekend(cursor)) {
        const lessons = lessonsForDate(state, cursor).filter((lesson) => !lesson.dropped);
        if (lessons.length && absentDays < 3) {
          attendance.push({
            id: uid("a"),
            date: toISO(cursor),
            subjectId: lessons[0].subjectId,
            lessonId: lessons[0].sourceId,
            slot: lessons[0].slot,
            status: "ABSENT",
            planned: false,
            note: "Nemoc",
            schoolYear: settings.schoolYear,
          });
          absentDays += 1;
        } else if (lessons.length > 1 && lateDays < 2) {
          attendance.push({
            id: uid("a"),
            date: toISO(cursor),
            subjectId: lessons[1].subjectId,
            lessonId: lessons[1].sourceId,
            slot: lessons[1].slot,
            status: "LATE",
            planned: false,
            note: "Autobus",
            schoolYear: settings.schoolYear,
          });
          lateDays += 1;
        }
      }
      cursor = addDays(cursor, -1);
      if (cursor < addDays(today, -20)) break;
    }
    state.attendance = attendance;
    return state;
  }

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        if (parsed && parsed.version === SCHEMA && Array.isArray(parsed.subjects) && parsed.subjects.length) {
          return parsed;
        }
      }
    } catch (_) {
      /* Corrupt storage should not block the demo. */
    }
    const state = createDemoState(new Date());
    saveState(state);
    return state;
  }

  function saveState(state) {
    state.revision = (state.revision || 0) + 1;
    state.updatedAt = new Date().toISOString();
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (_) {
      /* Private mode can block storage; the demo still works for this visit. */
    }
    return state;
  }

  function resetState() {
    const state = createDemoState(new Date());
    saveState(state);
    return state;
  }

  function subject(state, id) {
    return state.subjects.find((s) => s.id === id) || { id, name: "Neznámý předmět", nameEn: "Unknown subject", abbr: "?" };
  }

  function subjectName(subjectValue) {
    if (SK.getLang() === "en") {
      return subjectValue.nameEn || SUBJECTS.find((item) => item.id === subjectValue.id)?.nameEn || subjectValue.name;
    }
    return subjectValue.name;
  }

  function lessonsForDate(state, date) {
    if (isWeekend(date)) return [];
    const iso = toISO(date);
    const lessons = state.schedule
      .filter((lesson) => lesson.weekday === weekday(date))
      .map((lesson) => ({
        ...lesson,
        sourceId: lesson.id,
        changed: false,
        dropped: false,
        extra: false,
        note: "",
        schoolActionName: "",
      }));
    const exception = state.exceptions.find((item) => item.date === iso);
    if (exception) {
      exception.lessons.forEach((change) => {
        if (change.extra) {
          const id = change.id || uid("x");
          lessons.push({
            id,
            sourceId: id,
            weekday: weekday(date),
            slot: change.slot || 0,
            subjectId: change.subjectId || "",
            teacher: change.teacher || "",
            room: change.room || "",
            start: change.start || "",
            end: change.end || "",
            note: change.note || "",
            dropped: Boolean(change.dropped),
            changed: true,
            extra: true,
            schoolActionName: "",
          });
        } else {
          const index = lessons.findIndex((lesson) => lesson.sourceId === change.sourceId);
          if (index >= 0) {
            lessons[index] = {
              ...lessons[index],
              subjectId: change.subjectId || lessons[index].subjectId,
              slot: change.slot ?? lessons[index].slot,
              teacher: change.teacher ?? lessons[index].teacher,
              room: change.room ?? lessons[index].room,
              start: change.start ?? lessons[index].start,
              end: change.end ?? lessons[index].end,
              note: change.note ?? lessons[index].note,
              dropped: Boolean(change.dropped),
              changed: true,
            };
          }
        }
      });
    }
    return lessons.sort((a, b) => a.start.localeCompare(b.start) || a.slot - b.slot);
  }

  function groupLessons(lessons) {
    const groups = [];
    let index = 0;
    while (index < lessons.length) {
      const first = lessons[index];
      const second = lessons[index + 1];
      const combines =
        second &&
        !first.dropped &&
        !second.dropped &&
        first.slot + 1 === second.slot &&
        first.subjectId === second.subjectId &&
        first.teacher === second.teacher &&
        first.room === second.room &&
        first.end <= second.start;
      if (combines) {
        groups.push({
          lesson: first,
          end: second.end,
          combined: true,
          combinedIds: [first.sourceId, second.sourceId],
          secondSlot: second.slot,
        });
        index += 2;
      } else {
        groups.push({
          lesson: first,
          end: first.end,
          combined: false,
          combinedIds: [first.sourceId],
          secondSlot: null,
        });
        index += 1;
      }
    }
    return groups;
  }

  function activitiesForDate(state, date) {
    return state.activities
      .filter((activity) => activity.weekday === weekday(date))
      .sort((a, b) => a.start.localeCompare(b.start));
  }

  function attachExam(state, exam, date) {
    const lessons = lessonsForDate(state, date).filter((lesson) => !lesson.dropped);
    return (
      (exam.lessonId && lessons.find((lesson) => lesson.id === exam.lessonId || lesson.sourceId === exam.lessonId)) ||
      lessons.find((lesson) => lesson.subjectId === exam.subjectId) ||
      null
    );
  }

  function attachHomework(state, homework, date) {
    const lessons = lessonsForDate(state, date).filter((lesson) => !lesson.dropped);
    return (
      (homework.lessonId && lessons.find((lesson) => lesson.id === homework.lessonId || lesson.sourceId === homework.lessonId)) ||
      lessons.find((lesson) => lesson.subjectId === homework.subjectId) ||
      null
    );
  }

  function lessonRange(state, date, lesson) {
    if (!lesson) return "";
    const group = groupLessons(lessonsForDate(state, date)).find(
      (item) => lesson.id === item.lesson.id || lesson.sourceId === item.lesson.sourceId || item.combinedIds.includes(lesson.sourceId),
    );
    return group ? `${group.lesson.start}–${group.end}` : `${lesson.start}–${lesson.end}`;
  }

  function lessonChoices(state, date, subjectId) {
    const lessons = lessonsForDate(state, date).filter((lesson) => !lesson.dropped && lesson.subjectId === subjectId);
    return groupLessons(lessons).map((group) => ({
      lessonId: group.lesson.sourceId,
      label: `${group.combined ? `H${group.lesson.slot}–H${group.secondSlot}` : `H${group.lesson.slot}`} · ${group.lesson.start}–${group.end}`,
    }));
  }

  function gradeNumber(value) {
    const base = parseInt(String(value).split("-")[0], 10);
    if (!Number.isFinite(base)) return 0;
    return base + (String(value).endsWith("-") ? 0.5 : 0);
  }

  function weightedAverage(grades) {
    const counted = grades.filter((grade) => !grade.star);
    if (!counted.length) return null;
    const weight = counted.reduce((sum, grade) => sum + Number(grade.weight || 0), 0);
    if (weight <= 0) return null;
    const total = counted.reduce((sum, grade) => sum + gradeNumber(grade.value) * Number(grade.weight || 0), 0);
    return Math.round((total / weight) * 100) / 100;
  }

  function averageOf(entries) {
    if (!entries.length) return null;
    const weight = entries.reduce((sum, entry) => sum + Number(entry.weight || 0), 0);
    if (weight <= 0) return null;
    const total = entries.reduce((sum, entry) => sum + gradeNumber(entry.value) * Number(entry.weight || 0), 0);
    return Math.round((total / weight) * 100) / 100;
  }

  function simulatedAverage(real, simulated) {
    return averageOf([
      ...real.filter((grade) => !grade.star).map((grade) => ({ value: grade.value, weight: grade.weight })),
      ...simulated.map((grade) => ({ value: grade.value, weight: grade.weight })),
    ]);
  }

  function subjectAverage(state, subjectId) {
    return weightedAverage(currentGrades(state).filter((grade) => grade.subjectId === subjectId));
  }

  function overallAverage(state) {
    return weightedAverage(currentGrades(state));
  }

  function gradeTrend(state, period, subjectId, today = new Date()) {
    const grades = currentGrades(state)
      .filter((grade) => !subjectId || grade.subjectId === subjectId)
      .map((grade) => ({ grade, date: parseISO(grade.date) }))
      .filter((item) => item.date);
    if (period === "week") {
      const thisMonday = startOfWeek(today);
      return Array.from({ length: 8 }, (_, index) => {
        const start = addDays(thisMonday, -7 * (7 - index));
        const end = addDays(start, 6);
        const inWeek = grades.filter((item) => item.date >= start && item.date <= end).map((item) => item.grade);
        return {
          label: `${start.getDate()}. ${start.getMonth() + 1}.`,
          average: weightedAverage(inWeek),
          count: inWeek.length,
        };
      });
    }
    const monthStart = new Date(today.getFullYear(), today.getMonth(), 1, 12);
    return Array.from({ length: 6 }, (_, index) => {
      const month = new Date(monthStart.getFullYear(), monthStart.getMonth() - (5 - index), 1, 12);
      const next = new Date(month.getFullYear(), month.getMonth() + 1, 1, 12);
      const inMonth = grades.filter((item) => item.date >= month && item.date < next).map((item) => item.grade);
      return {
        label: new Intl.DateTimeFormat(SK.getLang() === "cs" ? "cs-CZ" : "en-GB", { month: "short" }).format(month),
        average: weightedAverage(inMonth),
        count: inMonth.length,
      };
    });
  }

  function schoolYearRange(state) {
    const end = parseISO(state.settings.schoolYearEnd);
    return [new Date(end.getFullYear() - 1, 8, 1, 12), end];
  }

  function semesterRange(state) {
    const [start, end] = schoolYearRange(state);
    const breakDate = parseISO(state.settings.semesterBreak);
    if (state.settings.semester === 1) {
      return [start, breakDate < end ? breakDate : end];
    }
    return [addDays(breakDate, 1), end];
  }

  function fullRangeFor(state, scope) {
    return scope === "SEMESTER" ? semesterRange(state) : schoolYearRange(state);
  }

  function rangeFor(state, scope, today) {
    const [start, end] = fullRangeFor(state, scope);
    return [start, end < today ? end : today];
  }

  function attendanceOccurrences(state, subjectId, from, to) {
    if (to < from) return [];
    const result = [];
    let date = new Date(from.getTime());
    while (date <= to) {
      lessonsForDate(state, date)
        .filter((lesson) => !lesson.dropped)
        .filter((lesson) => !subjectId || lesson.subjectId === subjectId)
        .forEach((lesson) => result.push({ date: new Date(date.getTime()), lesson }));
      date = addDays(date, 1);
    }
    return result;
  }

  function recordFor(records, date, lesson) {
    return records.find(
      (record) =>
        record.date === toISO(date) &&
        ((record.lessonId && (record.lessonId === lesson.id || record.lessonId === lesson.sourceId)) ||
          (!record.lessonId && record.slot === lesson.slot && record.subjectId === lesson.subjectId)),
    );
  }

  function attendanceSummary(state, subjectId, scope, today = new Date()) {
    const activeScope = scope || state.settings.attendance.scope;
    const [from, to] = rangeFor(state, activeScope, today);
    const occurrences = attendanceOccurrences(state, subjectId, from, to);
    const records = currentAttendance(state).filter((record) => {
      const date = parseISO(record.date);
      if (!date || date < from || date > to) return false;
      return !subjectId || record.subjectId === subjectId;
    });
    let missed = 0;
    let late = 0;
    let early = 0;
    occurrences.forEach((occurrence) => {
      const record = recordFor(records, occurrence.date, occurrence.lesson);
      if (!record) return;
      if (record.planned && occurrence.date > today) return;
      if (record.status === "ABSENT") missed += 1;
      if (record.status === "LATE") late += 1;
      if (record.status === "EARLY") early += 1;
    });
    const planned = currentAttendance(state).filter((record) => {
      const date = parseISO(record.date);
      if (!date || !record.planned || date <= today) return false;
      return !subjectId || record.subjectId === subjectId;
    }).length;
    const percent = occurrences.length ? Math.round((missed / occurrences.length) * 1000) / 10 : 0;
    return {
      totalLessons: occurrences.length,
      missed,
      late,
      early,
      planned,
      percent,
      thresholdPercent: state.settings.attendance.thresholdPercent,
      records,
    };
  }

  function lastDays(state, subjectId, today = new Date(), days = 30) {
    const start = addDays(today, -(days - 1));
    const records = currentAttendance(state);
    const cells = [];
    let date = new Date(start.getTime());
    while (date <= today) {
      const lessons = lessonsForDate(state, date)
        .filter((lesson) => !lesson.dropped)
        .filter((lesson) => !subjectId || lesson.subjectId === subjectId);
      let status = "NO_SCHOOL";
      if (lessons.length) {
        status = "OK";
        let absent = false;
        let deviation = false;
        let planned = false;
        lessons.forEach((lesson) => {
          const record = recordFor(records, date, lesson);
          if (!record) return;
          if (record.status === "ABSENT") absent = true;
          if (record.status === "LATE" || record.status === "EARLY") deviation = true;
          if (record.planned) planned = true;
        });
        if (absent) status = "ABSENT";
        else if (deviation) status = "DEVIATION";
        else if (planned) status = "PLANNED";
      }
      cells.push({ date: new Date(date.getTime()), status, lessons: lessons.length });
      date = addDays(date, 1);
    }
    return cells;
  }

  function markDayPresent(state, date, now = new Date()) {
    const ended = lessonsForDate(state, date).filter((lesson) => !lesson.dropped && lessonHasEnded(date, lesson, now));
    const records = currentAttendance(state);
    const added = [];
    ended.forEach((lesson) => {
      if (recordFor(records, date, lesson)) return;
      added.push({
        id: uid("a"),
        date: toISO(date),
        subjectId: lesson.subjectId,
        lessonId: lesson.sourceId,
        slot: lesson.slot,
        status: "PRESENT",
        planned: false,
        note: "",
        schoolYear: state.settings.schoolYear,
      });
    });
    state.attendance = [...state.attendance, ...added];
    return added;
  }

  function lessonHasEnded(date, lesson, now = new Date()) {
    if (toISO(date) < toISO(now)) return true;
    if (toISO(date) > toISO(now)) return false;
    const [hours, minutes] = String(lesson.end).split(":").map(Number);
    return now.getHours() * 60 + now.getMinutes() >= hours * 60 + minutes;
  }

  function isCurrentLesson(date, lesson, now = new Date()) {
    if (toISO(date) !== toISO(now)) return false;
    const [sh, sm] = String(lesson.start).split(":").map(Number);
    const [eh, em] = String(lesson.end).split(":").map(Number);
    const minutes = now.getHours() * 60 + now.getMinutes();
    return minutes >= sh * 60 + sm && minutes <= eh * 60 + em;
  }

  function quoteFor(date) {
    const start = new Date(date.getFullYear(), 0, 0, 12);
    const day = Math.floor((date - start) / 86400000);
    const quote = QUOTES[Math.abs(day) % QUOTES.length];
    const lang = SK.getLang();
    const pair = quote[lang] || quote.cs;
    return { text: pair[0], author: pair[1] };
  }

  function hueFor(name) {
    let hash = 5381;
    for (let i = 0; i < name.length; i += 1) {
      hash = ((hash * 33) ^ name.charCodeAt(i)) >>> 0;
    }
    return hash % 360;
  }

  function hsl(hue, saturation, lightness) {
    return `hsl(${hue} ${Math.round(saturation * 100)}% ${Math.round(lightness * 100)}%)`;
  }

  function palette(name, dark) {
    const hue = hueFor(name);
    if (dark) {
      return {
        container: hsl(hue, 0.32, 0.24),
        content: hsl(hue, 0.6, 0.86),
        accent: hsl(hue, 0.58, 0.8),
        onAccent: hsl(hue, 0.6, 0.12),
      };
    }
    return {
      container: hsl(hue, 0.55, 0.9),
      content: hsl(hue, 0.5, 0.24),
      accent: hsl(hue, 0.52, 0.3),
      onAccent: "#ffffff",
    };
  }

  function shapeFor(name) {
    return hueFor(name) % 8;
  }

  function nextSchoolDayAfter(state, date) {
    let d = addDays(date, 1);
    for (let i = 0; i < 30; i += 1) {
      if (!isWeekend(d) && lessonsForDate(state, d).length) return d;
      d = addDays(d, 1);
    }
    return null;
  }

  return {
    SCHEMA,
    STORAGE_KEY,
    SUBJECTS,
    toISO,
    parseISO,
    addDays,
    startOfWeek,
    isWeekend,
    nextSchoolDay,
    nextSchoolDayAfter,
    weekday,
    sameDay,
    schoolYearEnd,
    schoolYearFor,
    semesterBreakFor,
    semesterFor,
    periodId,
    currentGrades,
    currentExams,
    currentHomework,
    currentAttendance,
    currentReportGrades,
    uid,
    createDemoState,
    loadState,
    saveState,
    resetState,
    subject,
    subjectName,
    lessonsForDate,
    groupLessons,
    activitiesForDate,
    attachExam,
    attachHomework,
    lessonRange,
    lessonChoices,
    gradeNumber,
    weightedAverage,
    averageOf,
    simulatedAverage,
    subjectAverage,
    overallAverage,
    gradeTrend,
    schoolYearRange,
    semesterRange,
    fullRangeFor,
    rangeFor,
    attendanceSummary,
    lastDays,
    markDayPresent,
    lessonHasEnded,
    isCurrentLesson,
    quoteFor,
    hueFor,
    palette,
    shapeFor,
  };
})();
