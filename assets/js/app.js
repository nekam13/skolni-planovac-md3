/* Web demo app. Rendering, interactions and local persistence. */
(function () {
  const D = window.SK_DATA;
  const t = (key, vars) => window.SK.t(key, vars);
  const esc = (value) =>
    String(value == null ? "" : value).replace(/[&<>"']/g, (char) => {
      if (char === "&") return "&amp;";
      if (char === "<") return "&lt;";
      if (char === ">") return "&gt;";
      if (char === '"') return "&quot;";
      return "&#39;";
    });

  const EN_MAP = {
    "Matematika": "Mathematics",
    "Český jazyk": "Czech",
    "Anglický jazyk": "English",
    "Informatika": "Computer science",
    "Dějepis": "History",
    "Fyzika": "Physics",
    "Neznámý předmět": "Unknown subject",
    "Písemka z matematiky": "Maths exam",
    "Kapitola: lineární rovnice": "Chapter: linear equations",
    "Pracovní list – lineární rovnice": "Worksheet – linear equations",
    "Dopočítat příklady 1–5 a připravit si sešit.": "Finish exercises 1–5 and bring your notebook.",
    "Ústní zkoušení": "Oral exam",
    "Slohová práce": "Essay",
    "Nemoc": "Illness",
    "Autobus": "Bus",
    "Praktické cvičení": "Practical class",
    "Suplování": "Substitution",
    "Diktát": "Dictation",
    "Projekt": "Project",
    "Referát": "Presentation",
    "Laboratorní práce": "Lab work",
    "Domácí úkol": "Homework",
    "Vysvědčení": "Report card",
    "Fotbal": "Football",
    "ZUŠ · klavír": "Music school · piano",
    "Kroužek robotiky": "Robotics club",
    "Hřiště u školy": "School pitch",
    "Dílna": "Workshop",
    "Trénink": "Training",
    "ZUŠ": "Music school",
    "Laboratoř": "Laboratory",
  };

  let state = D.loadState();
  const ui = {
    screen: "schedule",
    selectedDate: D.nextSchoolDay(new Date(), true),
    selectedSubjectId: null,
    subjectCard: 0,
    trendPeriod: "semester",
    trendSubject: "",
    sort: "name",
    simulated: {},
    installPrompt: null,
  };

  function loc(value) {
    if (window.SK.getLang() !== "en") return value || "";
    return EN_MAP[value] || value || "";
  }

  function isDark() {
    return document.documentElement.dataset.theme === "dark";
  }

  function locale() {
    return window.SK.getLang() === "cs" ? "cs-CZ" : "en-GB";
  }

  function icon(name, cls) {
    return `<svg class="icon ${cls || ""}" aria-hidden="true"><use href="assets/icons.svg#i-${name}"></use></svg>`;
  }

  function tag(text, variant) {
    return `<span class="app-tag ${variant ? `app-tag--${variant}` : ""}">${esc(text)}</span>`;
  }

  function subjectMark(subject, large) {
    const palette = D.palette(subject.name, isDark());
    return `<span class="subject-mark subject-shape ${large ? "subject-mark--large" : ""}" data-shape="${D.shapeFor(subject.name)}" style="--subject-accent:${palette.accent};--subject-on-accent:${palette.onAccent}" aria-hidden="true">${esc(subject.abbr)}</span>`;
  }

  function fmtAvg(value) {
    return value == null ? "—" : window.SK.formatNumber(value, 2);
  }

  function pct(value) {
    const separator = window.SK.getLang() === "cs" ? "\u00a0" : "";
    return `${window.SK.formatNumber(value, 1)}${separator}%`;
  }

  function fmtLong(date) {
    return window.SK.formatDate(date, null, "long");
  }

  function fmtDayMonth(date) {
    return window.SK.formatDate(date, null, "dayMonth");
  }

  function fmtShort(date) {
    return window.SK.formatDate(date, null, "short");
  }

  function shortWeekday(date) {
    const value = new Intl.DateTimeFormat(locale(), { weekday: "short" }).format(date);
    return value.charAt(0).toUpperCase() + value.slice(1);
  }

  function shortMonth(date) {
    return new Intl.DateTimeFormat(locale(), { month: "short" }).format(date);
  }

  function monthYear(date) {
    return new Intl.DateTimeFormat(locale(), { month: "long", year: "numeric" }).format(date);
  }

  function gradeCount(count) {
    if (window.SK.getLang() === "cs") return `${count} ${window.SK.pluralCs(count, "známka", "známky", "známek")}`;
    return `${count} ${window.SK.pluralEn(count, "grade", "grades")}`;
  }

  function subjectCount(count) {
    if (window.SK.getLang() === "cs") return `${count} ${window.SK.pluralCs(count, "předmět", "předměty", "předmětů")}`;
    return `${count} ${window.SK.pluralEn(count, "subject", "subjects")}`;
  }

  function countWord(count, csOne, csFew, csMany, enOne, enMany) {
    if (window.SK.getLang() === "cs") return window.SK.pluralCs(count, csOne, csFew, csMany);
    return count === 1 ? enOne : enMany;
  }

  function examCount(count) {
    if (window.SK.getLang() === "cs") return `${count} ${window.SK.pluralCs(count, "písemka", "písemky", "písemek")}`;
    return `${count} ${window.SK.pluralEn(count, "exam", "exams")}`;
  }

  function homeworkCount(count) {
    if (window.SK.getLang() === "cs") return `${count} ${window.SK.pluralCs(count, "úkol", "úkoly", "úkolů")}`;
    return `${count} ${window.SK.pluralEn(count, "homework", "homework")}`;
  }

  function hourCount(count) {
    return `${count} ${window.SK.countLabel(count)}`;
  }

  function currentTheme() {
    try {
      return localStorage.getItem("skolnicek-theme") || "system";
    } catch (_) {
      return "system";
    }
  }

  function currentAccent() {
    try {
      return localStorage.getItem("skolnicek-accent") || "teal";
    } catch (_) {
      return "teal";
    }
  }

  function themeLabel(value) {
    if (value === "light") return t("app.settings.themeLight");
    if (value === "dark") return t("app.settings.themeDark");
    return t("app.settings.themeSystem");
  }

  function accentLabel(value) {
    if (value === "blue") return t("app.settings.accentBlue");
    if (value === "violet") return t("app.settings.accentViolet");
    return t("app.settings.accentTeal");
  }

  function renderQuote() {
    const quote = D.quoteFor(new Date());
    return `<footer class="app-quote">
      <h2>${esc(t("app.quote"))}</h2>
      <blockquote>„${esc(quote.text)}“<cite>— ${esc(quote.author)}</cite></blockquote>
    </footer>`;
  }

  function emptyState(iconName, title, text, action) {
    return `<div class="app-card app-empty">
      <span class="app-empty__icon">${icon(iconName)}</span>
      <h3>${esc(title)}</h3>
      <p>${esc(text)}</p>
      ${action || ""}
    </div>`;
  }

  function chip(label, selected, action, value, extra) {
    return `<button class="md-chip ${selected ? "is-selected" : ""}" type="button" data-action="${action}" data-value="${esc(value)}" aria-pressed="${selected}" ${extra || ""}>${esc(label)}</button>`;
  }

  function renderSchedule() {
    const date = ui.selectedDate;
    const iso = D.toISO(date);
    const allLessons = D.lessonsForDate(state, date);
    const lessons = allLessons.filter((lesson) => !lesson.dropped);
    const groups = D.groupLessons(allLessons);
    const exams = D.currentExams(state).filter((exam) => exam.date === iso && !exam.gradeId);
    const homework = D.currentHomework(state).filter((item) => item.date === iso && !item.done);
    const activities = D.activitiesForDate(state, date);
    const weekStart = D.startOfWeek(date);
    const weekDates = Array.from({ length: 7 }, (_, index) => D.addDays(weekStart, index));
    const today = new Date();
    const isToday = D.sameDay(date, today);
    const hasSchool = lessons.length > 0;
    const future = iso > D.toISO(today);
    const subtitle = hasSchool
      ? t("app.schedule.subtitle", { date: fmtLong(date), count: lessons.length, hours: window.SK.countLabel(lessons.length) })
      : D.isWeekend(date)
        ? t("app.schedule.weekend")
        : t("app.schedule.noSchool");

    const days = weekDates
      .map((day) => {
        const classes = ["app-day"];
        if (D.sameDay(day, today)) classes.push("is-today");
        if (D.sameDay(day, date)) classes.push("is-selected");
        if (D.isWeekend(day)) classes.push("is-weekend");
        return `<button class="${classes.join(" ")}" type="button" data-action="select-date" data-date="${D.toISO(day)}" aria-pressed="${D.sameDay(day, date)}">
          <span>${esc(shortWeekday(day))}</span><strong>${day.getDate()}</strong>
        </button>`;
      })
      .join("");

    const lessonsHtml = hasSchool
      ? groups
          .map((group) => renderLessonGroup(group, date, exams, homework, future))
          .join("")
      : emptyState(
          D.isWeekend(date) ? "beach" : "calendar",
          D.isWeekend(date) ? t("app.schedule.weekend") : t("app.schedule.noSchool"),
          (() => {
            const next = D.nextSchoolDayAfter(state, date);
            return next ? t("app.schedule.nextSchoolDay", { date: fmtLong(next) }) : t("app.schedule.noLessonsToday");
          })(),
          `<button class="md-button md-button--tonal md-button--small" type="button" data-action="today" style="margin-top:14px">${esc(t("app.schedule.today"))}</button>`,
        );

    const activitiesHtml = activities.length
      ? `<section class="app-section">
          <div class="app-section-title"><h2>${esc(t("app.schedule.activities"))}</h2><span>${activities.length}</span></div>
          <div class="app-stack">${activities.map(renderActivity).join("")}</div>
        </section>`
      : "";

    const markPresent = state.settings.attendance.enabled && lessons.length && iso <= D.toISO(today)
      ? `<button class="md-button md-button--tonal md-button--small" type="button" data-action="mark-present" style="margin-top:4px">${icon("check-circle", "icon--sm")}${esc(t("app.schedule.markPresent"))}</button>`
      : "";

    return `<div class="app-hero">
        <span class="app-hero__eyebrow">${esc(t("app.schedule.eyebrow"))}</span>
        <h1>${esc(t("app.schedule.title"))}</h1>
        <p>${esc(subtitle)}</p>
      </div>

      <section class="app-section app-card app-calendar">
        <div class="app-calendar__head">
          <div class="app-calendar__title"><strong>${esc(monthYear(D.addDays(weekStart, 3)))}</strong><span>${esc(t("app.schedule.week", { from: weekStart.getDate(), to: D.addDays(weekStart, 6).getDate() }))}</span></div>
          <button class="md-icon-button" type="button" data-action="prev-week" aria-label="${esc(t("app.schedule.prevWeek"))}">${icon("chevron-left")}</button>
          <button class="md-button md-button--text md-button--small" type="button" data-action="today">${esc(t("app.schedule.today"))}</button>
          <button class="md-icon-button" type="button" data-action="next-week" aria-label="${esc(t("app.schedule.nextWeek"))}">${icon("chevron-right")}</button>
        </div>
        <div class="app-calendar__days">${days}</div>
      </section>

      <div class="app-stat-grid">
        <div class="app-stat">${icon("clock")}<strong>${lessons.length}</strong><span>${esc(countWord(lessons.length, "hodina", "hodiny", "hodin", t("app.common.lesson"), t("app.schedule.hoursLabel")))}</span></div>
        <div class="app-stat">${icon("edit-note")}<strong>${exams.length}</strong><span>${esc(countWord(exams.length, "písemka", "písemky", "písemek", t("app.common.exam"), t("app.schedule.examsLabel")))}</span></div>
        <div class="app-stat">${icon("clipboard")}<strong>${homework.length}</strong><span>${esc(countWord(homework.length, "úkol", "úkoly", "úkolů", t("app.schedule.homeworkLabel"), t("app.schedule.homeworkLabel")))}</span></div>
      </div>

      <section class="app-section">
        <div class="app-section-title"><h2>${esc(t("app.schedule.lessons"))}</h2><span>${esc(hourCount(lessons.length))}</span></div>
        <div class="app-stack">${lessonsHtml}</div>
        ${markPresent}
      </section>

      ${activitiesHtml}
      ${renderQuote()}`;
  }

  function renderLessonGroup(group, date, exams, homework, future) {
    const lesson = group.lesson;
    const subject = D.subject(state, lesson.subjectId);
    const palette = D.palette(subject.name, isDark());
    const iso = D.toISO(date);
    const current = D.isCurrentLesson(date, lesson);
    const ended = D.lessonHasEnded(date, lesson);
    const record = D.currentAttendance(state).find(
      (item) =>
        item.date === iso &&
        ((item.lessonId && (item.lessonId === lesson.id || item.lessonId === lesson.sourceId)) ||
          (!item.lessonId && item.slot === lesson.slot && item.subjectId === lesson.subjectId)),
    );
    const attachedExams = exams.filter((exam) => {
      const attached = D.attachExam(state, exam, date);
      return attached && (attached.id === lesson.id || attached.sourceId === lesson.sourceId);
    });
    const attachedHomework = homework.filter((item) => {
      const attached = D.attachHomework(state, item, date);
      return attached && (attached.id === lesson.id || attached.sourceId === lesson.sourceId);
    });

    const tags = [];
    if (current) tags.push(tag(t("app.schedule.current"), "primary"));
    if (group.combined) tags.push(tag(t("app.schedule.combined")));
    if (lesson.changed && !lesson.dropped) tags.push(tag(t("app.schedule.changed")));
    if (lesson.note) tags.push(tag(loc(lesson.note)));
    if (lesson.dropped) tags.push(tag(t("app.schedule.dropped"), "error"));

    const attached = [
      ...attachedExams.map((exam) => `<div class="app-attached">${icon("edit-note")}${esc(t("app.schedule.attachedExam", { title: loc(exam.title) }))}</div>`),
      ...attachedHomework.map((item) => `<div class="app-attached">${icon("clipboard")}${esc(t("app.schedule.attachedHomework", { title: loc(item.title) }))}</div>`),
    ].join("");

    let attendance = "";
    if (state.settings.attendance.enabled && !lesson.dropped) {
      if (ended || future) {
        const buttons = [
          ["PRESENT", "check", t("app.attendance.present")],
          ["ABSENT", "x", t("app.attendance.absent")],
          ["LATE", "clock", t("app.attendance.late")],
          ["EARLY", "arrow-left", t("app.attendance.early")],
        ]
          .map(([status, iconName, label]) => {
            const on = record && record.status === status;
            return `<button type="button" class="${on ? "is-on" : ""}" data-action="attendance" data-date="${iso}" data-lesson="${esc(lesson.sourceId)}" data-status="${status}" aria-pressed="${Boolean(on)}" title="${esc(label)}" aria-label="${esc(label)}">${icon(iconName)}</button>`;
          })
          .join("");
        const clear = record
          ? `<button type="button" data-action="attendance" data-date="${iso}" data-lesson="${esc(lesson.sourceId)}" data-status="" title="${esc(t("app.schedule.attendanceClear"))}" aria-label="${esc(t("app.schedule.attendanceClear"))}">${icon("trash")}</button>`
          : "";
        attendance = `<div class="app-attendance" role="group" aria-label="${esc(t("app.schedule.attendance"))}">${buttons}${clear}<span class="app-attendance__label">${esc(future ? t("app.schedule.attendancePlanned") : t("app.schedule.attendance"))}</span></div>`;
      } else {
        attendance = `<div class="app-attendance"><span class="app-attendance__label">${esc(t("app.schedule.attendanceHint"))}</span></div>`;
      }
    }

    return `<article class="app-lesson ${current ? "is-current" : ""}" style="--subject-container:${palette.container};--subject-content:${palette.content}">
      <div class="app-lesson__time"><span>${esc(lesson.start)}</span><span>${esc(group.end)}</span></div>
      ${subjectMark(subject)}
      <div class="app-lesson__body">
        <div class="app-lesson__title">${esc(D.subjectName(subject))}${tags.join("")}</div>
        <div class="app-lesson__meta">${esc(lesson.teacher || "—")} · H${lesson.slot}${group.combined ? `–H${group.secondSlot}` : ""} · ${esc(lesson.room || t("app.schedule.noRoom"))}</div>
        ${attached}
        ${attendance}
      </div>
    </article>`;
  }

  function renderActivity(activity) {
    const iconMap = { SPORT: "users", MUSIC: "sparkles", ART: "palette", CLUB: "grid", SCHOOL: "school", OTHER: "event" };
    const name = window.SK.getLang() === "en" ? activity.nameEn || loc(activity.name) : activity.name;
    const place = window.SK.getLang() === "en" ? activity.placeEn || loc(activity.place) : activity.place;
    const note = window.SK.getLang() === "en" ? activity.noteEn || loc(activity.note) : activity.note;
    return `<div class="app-activity">
      <span class="app-activity__icon">${icon(iconMap[activity.icon] || "event")}</span>
      <div style="flex:1;min-width:0"><strong>${esc(name)}</strong><span>${esc(activity.start)}–${esc(activity.end)}${place ? ` · ${esc(place)}` : ""}${note ? ` · ${esc(note)}` : ""}</span></div>
      <button class="md-icon-button" type="button" data-action="delete-activity" data-id="${esc(activity.id)}" aria-label="${esc(t("app.common.delete"))}">${icon("trash", "icon--sm")}</button>
    </div>`;
  }

  function renderExams() {
    const active = D.currentExams(state).filter((exam) => !exam.gradeId).sort((a, b) => a.date.localeCompare(b.date));
    const done = D.currentExams(state).filter((exam) => exam.gradeId).sort((a, b) => b.date.localeCompare(a.date));
    const activeHomework = D.currentHomework(state).filter((item) => !item.done).sort((a, b) => a.date.localeCompare(b.date));
    const doneHomework = D.currentHomework(state).filter((item) => item.done).sort((a, b) => b.date.localeCompare(a.date));

    return `<div class="app-hero">
        <span class="app-hero__eyebrow">${esc(t("app.exams.eyebrow"))}</span>
        <h1>${esc(t("app.exams.title"))}</h1>
        <p>${esc(t("app.exams.lead"))}</p>
      </div>

      <section class="app-section">
        <div class="app-section-title"><h2>${esc(t("app.exams.upcoming"))}</h2><span>${esc(examCount(active.length))}</span></div>
        <div class="app-stack">${active.length ? active.map((exam) => renderExamCard(exam, false)).join("") : emptyState("edit-note", t("app.exams.none"), t("app.exams.noneText"), `<button class="md-button md-button--tonal md-button--small" type="button" data-action="open-exam" style="margin-top:14px">${icon("plus", "icon--sm")}${esc(t("app.schedule.addExam"))}</button>`)}</div>
      </section>

      <section class="app-section">
        <div class="app-section-title"><h2>${esc(t("app.exams.homework"))}</h2><span>${esc(homeworkCount(activeHomework.length))}</span></div>
        <div class="app-stack">${activeHomework.length ? activeHomework.map((item) => renderHomeworkCard(item, false)).join("") : `<p class="md-body-small md-muted" style="padding:4px 4px 8px">${esc(t("app.exams.noHomework"))}</p>`}</div>
      </section>

      ${done.length || doneHomework.length ? `<section class="app-section">
        <div class="app-section-title"><h2>${esc(t("app.exams.done"))}</h2><span>${esc(examCount(done.length))}</span></div>
        <div class="app-stack">${done.map((exam) => renderExamCard(exam, true)).join("")}</div>
        ${doneHomework.length ? `<div class="app-section-title"><h2>${esc(t("app.exams.doneHomework"))}</h2><span>${esc(homeworkCount(doneHomework.length))}</span></div><div class="app-stack">${doneHomework.map((item) => renderHomeworkCard(item, true)).join("")}</div>` : ""}
      </section>` : ""}

      ${renderQuote()}`;
  }

  function renderExamCard(exam, done) {
    const date = D.parseISO(exam.date) || new Date();
    const subject = D.subject(state, exam.subjectId);
    const lesson = D.attachExam(state, exam, date);
    const range = lesson ? D.lessonRange(state, date, lesson) : "";
    const room = lesson && lesson.room ? ` · ${esc(lesson.room)}` : "";
    const attached = done
      ? `<div class="app-exam__link">${icon("check-circle")}${esc(t("app.exams.doneLabel"))}</div>`
      : lesson
        ? `<div class="app-exam__link">${icon("clock")}${esc(t("app.exams.attached", { range: `${range}${room}` }))}</div>`
        : `<div class="app-exam__link app-exam__link--warning">${icon("alert")}${esc(t("app.exams.noLesson"))}</div>`;
    return `<article class="app-exam ${done ? "app-exam--done" : ""}">
      <div class="app-exam__top">
        <div class="app-date-badge"><strong>${date.getDate()}</strong><span>${esc(shortMonth(date))}</span></div>
        <div class="app-exam__body">
          <h3>${esc(loc(exam.title))}</h3>
          <div class="app-exam__meta">${esc(D.subjectName(subject))} · ${esc(fmtLong(date))}</div>
          ${attached}
          ${!done && exam.description ? `<div class="app-exam__desc">${esc(loc(exam.description))}</div>` : ""}
        </div>
      </div>
      ${!done ? `<div class="app-exam__actions">
        <button class="md-icon-button" type="button" data-action="open-grade" data-exam="${esc(exam.id)}" data-subject="${esc(exam.subjectId)}" aria-label="${esc(t("app.exams.grade"))}" title="${esc(t("app.exams.grade"))}">${icon("check-circle")}</button>
        <button class="md-icon-button" type="button" data-action="open-exam" data-exam="${esc(exam.id)}" aria-label="${esc(t("app.exams.edit"))}" title="${esc(t("app.exams.edit"))}">${icon("pencil")}</button>
        <button class="md-icon-button" type="button" data-action="delete-exam" data-id="${esc(exam.id)}" aria-label="${esc(t("app.exams.delete"))}" title="${esc(t("app.exams.delete"))}">${icon("trash")}</button>
      </div>` : ""}
    </article>`;
  }

  function renderHomeworkCard(item, done) {
    const date = D.parseISO(item.date) || new Date();
    const subject = D.subject(state, item.subjectId);
    const lesson = D.attachHomework(state, item, date);
    const range = lesson ? D.lessonRange(state, date, lesson) : "";
    const room = lesson && lesson.room ? ` · ${esc(lesson.room)}` : "";
    return `<article class="app-homework" style="${done ? "opacity:.78" : ""}">
      <button class="app-checkbox ${item.done ? "is-checked" : ""}" type="button" data-action="toggle-homework" data-id="${esc(item.id)}" aria-pressed="${Boolean(item.done)}" aria-label="${esc(t("app.exams.hwDone"))}">${icon("check")}</button>
      <div class="app-homework__body">
        <h3>${esc(loc(item.title))}</h3>
        <p>${esc(D.subjectName(subject))} · ${esc(fmtLong(date))}</p>
        ${item.description ? `<p>${esc(loc(item.description))}</p>` : ""}
        ${lesson ? `<div class="app-exam__link">${icon("clock")}${esc(t("app.exams.attached", { range: `${range}${room}` }))}</div>` : ""}
      </div>
      <div class="app-exam__actions">
        <button class="md-icon-button" type="button" data-action="open-homework" data-homework="${esc(item.id)}" aria-label="${esc(t("app.exams.edit"))}" title="${esc(t("app.exams.edit"))}">${icon("pencil")}</button>
        <button class="md-icon-button" type="button" data-action="delete-homework" data-id="${esc(item.id)}" aria-label="${esc(t("app.exams.delete"))}" title="${esc(t("app.exams.delete"))}">${icon("trash")}</button>
      </div>
    </article>`;
  }

  function sortedSubjects() {
    const list = [...state.subjects];
    const byName = (a, b) => D.subjectName(a).localeCompare(D.subjectName(b), locale());
    if (ui.sort === "average") {
      return list.sort((a, b) => {
        const av = D.subjectAverage(state, a.id);
        const bv = D.subjectAverage(state, b.id);
        if (av == null && bv == null) return byName(a, b);
        if (av == null) return 1;
        if (bv == null) return -1;
        return av - bv || byName(a, b);
      });
    }
    if (ui.sort === "absence") {
      return list.sort((a, b) => {
        const av = D.attendanceSummary(state, a.id).percent;
        const bv = D.attendanceSummary(state, b.id).percent;
        return bv - av || byName(a, b);
      });
    }
    return list.sort(byName);
  }

  function renderSubjectCard(subject) {
    const average = D.subjectAverage(state, subject.id);
    const summary = D.attendanceSummary(state, subject.id);
    const grades = D.currentGrades(state).filter((grade) => grade.subjectId === subject.id).length;
    return `<button class="app-subject-card" type="button" data-action="open-subject" data-id="${esc(subject.id)}">
      ${subjectMark(subject)}
      <span class="app-subject-card__body"><strong>${esc(D.subjectName(subject))}</strong><span>${esc(gradeCount(grades))} · ${esc(pct(summary.percent))}</span></span>
      <span class="app-subject-card__average">${esc(fmtAvg(average))}</span>
    </button>`;
  }

  function renderTrendChart(buckets) {
    const hasData = buckets.some((bucket) => bucket.average != null);
    if (!hasData) {
      return `<div class="app-empty" style="padding:24px 0 10px"><span class="app-empty__icon">${icon("chart")}</span><p style="margin-top:10px">${esc(t("app.subjects.trendEmpty"))}</p></div>`;
    }
    const bars = buckets
      .map((bucket) => {
        const height = bucket.average == null ? 4 : Math.max(6, Math.min(100, ((5 - bucket.average) / 4) * 100));
        const value = bucket.average == null ? "" : `<span>${esc(window.SK.formatNumber(bucket.average, 2))}</span>`;
        return `<div class="app-chart__col">
          <div class="app-chart__bar ${bucket.average == null ? "" : "is-filled"}" style="height:${height}%" title="${esc(bucket.label)}${bucket.average == null ? "" : ` · ${window.SK.formatNumber(bucket.average, 2)}`}">${value}</div>
          <span class="app-chart__label">${esc(bucket.label)}</span>
        </div>`;
      })
      .join("");
    return `<div class="app-chart">${bars}</div>`;
  }

  function renderTrendPage(active) {
    const periodChips = [
      ["week", t("app.subjects.trendWeek")],
      ["month", t("app.subjects.trendMonth")],
      ["semester", t("app.subjects.trendSemester")],
    ]
      .map(([value, label]) => chip(label, ui.trendPeriod === value, "trend-period", value))
      .join("");
    const subjectChips = [chip(t("app.subjects.all"), !ui.trendSubject, "trend-subject", "")]
      .concat(state.subjects.map((subject) => chip(D.subjectName(subject), ui.trendSubject === subject.id, "trend-subject", subject.id)))
      .join("");
    const buckets = D.gradeTrend(state, ui.trendPeriod, ui.trendSubject || null);
    const grades = D.currentGrades(state).filter((grade) => !ui.trendSubject || grade.subjectId === ui.trendSubject);
    const average = D.weightedAverage(grades);
    return `<div class="app-pager__page ${active ? "is-active" : ""}">
      <div class="app-pager__head">${icon("chart")}<div><h2>${esc(t("app.subjects.trend"))}</h2><p>${esc(`${gradeCount(grades.length)} · ${fmtAvg(average)}`)}</p></div></div>
      <div class="app-chips" style="margin-top:12px" role="group" aria-label="${esc(t("app.subjects.trend"))}">${periodChips}</div>
      <div class="app-chips" role="group" aria-label="${esc(t("app.dialog.examSubject"))}">${subjectChips}</div>
      ${renderTrendChart(buckets)}
    </div>`;
  }

  function renderAttendanceSummary(summary) {
    const tags = [];
    if (summary.late) tags.push(tag(`${t("app.subjects.late")} ${summary.late}`));
    if (summary.early) tags.push(tag(`${t("app.subjects.early")} ${summary.early}`));
    if (summary.planned) tags.push(tag(`${t("app.subjects.legendPlanned")} ${summary.planned}`, "tertiary"));
    const warning =
      summary.percent > summary.thresholdPercent
        ? `<p class="md-body-small" style="color:var(--md-sys-color-error);margin-top:8px">${esc(t("app.subjects.threshold", { threshold: summary.thresholdPercent }))}</p>`
        : "";
    return `<div class="app-metrics">
      <div class="app-metric"><strong>${summary.totalLessons}</strong><span>${esc(t("app.subjects.taught"))}</span></div>
      <div class="app-metric"><strong>${summary.missed}</strong><span>${esc(t("app.subjects.missed"))}</span></div>
      <div class="app-metric"><strong>${esc(pct(summary.percent))}</strong><span>${esc(t("app.subjects.percent"))}</span></div>
    </div>
    ${tags.length ? `<div class="app-tags" style="margin-top:8px">${tags.join("")}</div>` : ""}
    ${warning}`;
  }

  function renderHeatmap(subjectId) {
    const cells = D.lastDays(state, subjectId || null, new Date(), 30);
    const meta = {
      OK: { cls: "ok", icon: "check", label: t("app.subjects.legendOk") },
      ABSENT: { cls: "absent", icon: "event", label: t("app.subjects.legendAbsent") },
      DEVIATION: { cls: "deviation", icon: "clock", label: t("app.subjects.legendDeviation") },
      PLANNED: { cls: "planned", icon: "event", label: t("app.subjects.legendPlanned") },
      NO_SCHOOL: { cls: "none", icon: "minus", label: t("app.subjects.legendNoSchool") },
    };
    const html = cells
      .map((cell) => {
        const item = meta[cell.status] || meta.NO_SCHOOL;
        const label = `${fmtLong(cell.date)} · ${item.label}`;
        return `<span class="app-heat-cell is-${item.cls}" title="${esc(label)}" aria-label="${esc(label)}">${icon(item.icon)}${cell.date.getDate()}</span>`;
      })
      .join("");
    const legend = ["OK", "DEVIATION", "ABSENT", "PLANNED", "NO_SCHOOL"]
      .map((key) => `<span>${icon(meta[key].icon)}${esc(meta[key].label)}</span>`)
      .join("");
    return `<p class="md-body-small md-muted" style="margin-top:12px">${esc(t("app.subjects.last30"))}</p>
      <div class="app-heatmap">${html}</div>
      <div class="app-legend">${legend}</div>`;
  }

  function renderAttendancePage(active) {
    const summary = D.attendanceSummary(state, null, state.settings.attendance.scope);
    return `<div class="app-pager__page ${active ? "is-active" : ""}">
      <div class="app-pager__head">${icon("users")}<div><h2>${esc(t("app.subjects.attendance"))}</h2><p>${esc(t("app.subjects.lead"))}</p></div></div>
      ${renderAttendanceSummary(summary)}
      ${renderHeatmap(null)}
    </div>`;
  }

  function renderSubjects() {
    const average = D.overallAverage(state);
    const grades = D.currentGrades(state);
    const attendanceEnabled = state.settings.attendance.enabled;
    const pages = attendanceEnabled ? 2 : 1;
    ui.subjectCard = Math.min(ui.subjectCard, pages - 1);
    const dots = pages > 1
      ? `<div class="app-dots" role="group" aria-label="${esc(t("app.subjects.lead"))}">
          ${[t("app.subjects.trend"), t("app.subjects.attendance")].map((label, index) => `<button class="app-dot ${ui.subjectCard === index ? "is-active" : ""}" type="button" data-action="pager" data-value="${index}" aria-label="${esc(label)}" aria-pressed="${ui.subjectCard === index}"></button>`).join("")}
        </div>`
      : "";
    const sortChips = [
      ["name", t("app.subjects.sortName")],
      ["average", t("app.subjects.sortAverage")],
      ["absence", t("app.subjects.sortAbsence")],
    ]
      .map(([value, label]) => chip(label, ui.sort === value, "sort", value))
      .join("");

    return `<div class="app-hero">
        <span class="app-hero__eyebrow">${esc(t("app.subjects.eyebrow", { year: state.settings.schoolYear, semester: state.settings.semester }))}</span>
        <h1>${esc(t("app.subjects.title"))}</h1>
        <p>${esc(t("app.subjects.lead"))}</p>
      </div>

      <section class="app-section app-average-card">
        <div class="app-average-card__value">${esc(fmtAvg(average))}</div>
        <div><h2>${esc(t("app.subjects.average"))}</h2><p>${esc(`${gradeCount(grades.length)} · ${subjectCount(state.subjects.length)}`)}</p></div>
      </section>

      <section class="app-section app-pager">
        <div class="app-pager__track">
          ${renderTrendPage(ui.subjectCard === 0)}
          ${attendanceEnabled ? renderAttendancePage(ui.subjectCard === 1) : ""}
        </div>
      </section>
      ${dots}

      <section class="app-section">
        <div class="app-section-title"><h2>${esc(t("app.subjects.title"))}</h2><span>${esc(subjectCount(state.subjects.length))}</span></div>
        <div class="app-chips" role="group" aria-label="${esc(t("app.subjects.sortName"))}" style="margin-bottom:8px">${sortChips}</div>
        <div class="app-subject-grid">${sortedSubjects().map(renderSubjectCard).join("")}</div>
        <button class="md-button md-button--tonal" type="button" data-action="open-subject-dialog" style="margin-top:12px;width:100%">${icon("plus", "icon--sm")}${esc(t("app.subjects.add"))}</button>
      </section>

      ${renderQuote()}`;
  }

  function renderGradeRow(grade) {
    const date = D.parseISO(grade.date);
    return `<div class="app-grade-row">
      <span class="app-grade-row__value">${esc(grade.value)}${grade.star ? icon("star", "icon--sm") : ""}</span>
      <div class="app-grade-row__body"><strong>${esc(date ? fmtDayMonth(date) : "—")}</strong><span>${esc(loc(grade.note) || "—")}</span></div>
      ${tag(`${t("app.dialog.gradeWeight")} ${grade.weight}`)}
      <div class="app-grade-row__actions">
        <button class="md-icon-button" type="button" data-action="open-grade" data-grade="${esc(grade.id)}" data-subject="${esc(grade.subjectId)}" aria-label="${esc(t("app.common.edit"))}" title="${esc(t("app.common.edit"))}">${icon("pencil", "icon--sm")}</button>
        <button class="md-icon-button" type="button" data-action="delete-grade" data-id="${esc(grade.id)}" aria-label="${esc(t("app.common.delete"))}" title="${esc(t("app.common.delete"))}">${icon("trash", "icon--sm")}</button>
      </div>
    </div>`;
  }

  function renderWhatIf(subject, grades) {
    const real = D.weightedAverage(grades);
    const simulated = ui.simulated[subject.id] || [];
    const simulatedAverage = D.simulatedAverage(grades, simulated);
    const tags = simulated
      .map((grade) => tag(`${grade.value} · ${t("app.dialog.gradeWeight")} ${grade.weight} · ${t("app.subjects.simulatedTag")}`, "tertiary"))
      .join("");
    return `<section class="app-section app-whatif">
      <div class="app-whatif__head">${icon("chart")}<h2>${esc(t("app.subjects.whatIf"))}</h2></div>
      <p>${esc(t("app.subjects.whatIfText"))}</p>
      <div class="app-whatif__values"><span>${esc(fmtAvg(real))}</span>${icon("arrow-right")}<span>${esc(fmtAvg(simulatedAverage ?? real))}</span></div>
      ${tags ? `<div class="app-tags">${tags}</div>` : ""}
      <div class="app-whatif__actions">
        <button class="md-button md-button--tonal md-button--small" type="button" data-action="simulate" data-subject="${esc(subject.id)}">${esc(t("app.subjects.simulate"))}</button>
        ${simulated.length ? `<button class="md-button md-button--text md-button--small" type="button" data-action="reset-simulated" data-subject="${esc(subject.id)}">${esc(t("app.subjects.reset"))}</button><button class="md-button md-button--filled md-button--small" type="button" data-action="save-simulated" data-subject="${esc(subject.id)}">${esc(t("app.subjects.saveSimulated"))}</button>` : ""}
      </div>
    </section>`;
  }

  function renderReport(subject) {
    const reports = D.currentReportGrades(state);
    const options = ["", "1", "1-", "2", "2-", "3", "3-", "4", "4-", "5"];
    const rows = [1, 2]
      .map((semester) => {
        const report = reports.find((item) => item.subjectId === subject.id && item.semester === semester);
        const value = report ? report.value : "";
        return `<div class="app-report__row">
          <strong>${esc(t("app.subjects.reportSemester", { semester }))}</strong>
          <select data-action="report-grade" data-subject="${esc(subject.id)}" data-semester="${semester}" aria-label="${esc(t("app.subjects.reportSemester", { semester }))}">
            ${options.map((option) => `<option value="${option}" ${value === option ? "selected" : ""}>${option || "—"}</option>`).join("")}
          </select>
        </div>`;
      })
      .join("");
    return `<section class="app-section app-report">
      <h2>${esc(t("app.subjects.report"))}</h2>
      <p>${esc(t("app.subjects.reportText"))}</p>
      ${rows}
    </section>`;
  }

  function renderSubjectDetail(subject) {
    const grades = D.currentGrades(state)
      .filter((grade) => grade.subjectId === subject.id)
      .sort((a, b) => b.date.localeCompare(a.date));
    const average = D.weightedAverage(grades);
    const summary = D.attendanceSummary(state, subject.id);
    return `<button class="app-back" type="button" data-action="back-subjects">${icon("arrow-left")}${esc(t("app.subjects.detailBack"))}</button>
      <section class="app-detail-head">
        ${subjectMark(subject, true)}
        <div class="app-detail-head__body"><h1>${esc(D.subjectName(subject))}</h1><p>${esc(`${gradeCount(grades.length)} · ${subject.abbr}`)}</p></div>
        <div class="app-detail-head__avg"><strong>${esc(fmtAvg(average))}</strong><span>${esc(t("app.subjects.weighted"))}</span></div>
      </section>
      <div class="app-row app-row--wrap" style="margin-top:10px">
        <button class="md-button md-button--tonal md-button--small" type="button" data-action="open-grade" data-subject="${esc(subject.id)}">${icon("plus", "icon--sm")}${esc(t("app.subjects.addGrade"))}</button>
        <button class="md-button md-button--text md-button--small" type="button" data-action="edit-subject" data-id="${esc(subject.id)}">${icon("pencil", "icon--sm")}${esc(t("app.subjects.edit"))}</button>
        <button class="md-button md-button--text md-button--small" type="button" data-action="delete-subject" data-id="${esc(subject.id)}" style="color:var(--md-sys-color-error)">${icon("trash", "icon--sm")}${esc(t("app.subjects.delete"))}</button>
      </div>

      <section class="app-section">
        <div class="app-section-title"><h2>${esc(t("app.subjects.gradeList"))}</h2><span>${esc(gradeCount(grades.length))}</span></div>
        <div class="app-stack">${grades.length ? grades.map(renderGradeRow).join("") : emptyState("star", t("app.subjects.noGrades"), t("app.subjects.noGradesText"))}</div>
      </section>

      ${renderWhatIf(subject, grades)}
      ${renderReport(subject)}

      ${state.settings.attendance.enabled ? `<section class="app-section">
        <div class="app-section-title"><h2>${esc(t("app.subjects.attendance"))}</h2><span>${esc(pct(summary.percent))}</span></div>
        <div class="app-card">${renderAttendanceSummary(summary)}${renderHeatmap(subject.id)}</div>
      </section>` : ""}

      ${renderQuote()}`;
  }

  function renderSwitch(label, description, checked, key) {
    return `<label class="md-switch app-setting-row">
      <span class="app-setting-row__body"><strong>${esc(label)}</strong><span>${esc(description)}</span></span>
      <input type="checkbox" data-toggle="${esc(key)}" ${checked ? "checked" : ""}>
      <span class="md-switch__track" aria-hidden="true"></span>
    </label>`;
  }

  function renderSettings() {
    const themeChips = ["system", "light", "dark"].map((value) => chip(themeLabel(value), currentTheme() === value, "theme", value)).join("");
    const languageChips = [["cs", "jazyk_cs"], ["en", "jazyk_en"]].map(([value, key]) => chip(t(key), window.SK.getLang() === value, "lang", value)).join("");
    const accents = [
      ["teal", "#00696d", t("app.settings.accentTeal")],
      ["blue", "#415a8f", t("app.settings.accentBlue")],
      ["violet", "#6b4e9b", t("app.settings.accentViolet")],
    ]
      .map(([value, swatch, label]) => `<button class="app-accent ${currentAccent() === value ? "is-selected" : ""}" type="button" data-action="accent" data-value="${value}" style="--swatch:${swatch}" aria-pressed="${currentAccent() === value}">${esc(label)}</button>`)
      .join("");
    return `<div class="app-hero">
        <span class="app-hero__eyebrow">${esc(t("app.settings.eyebrow"))}</span>
        <h1>${esc(t("app.settings.title"))}</h1>
        <p>${esc(t("app.settings.lead"))}</p>
      </div>

      <section class="app-section app-settings-card">
        <h2>${icon("sliders")}${esc(t("app.settings.quick"))}</h2>
        ${renderSwitch(t("app.settings.notifications"), state.settings.notifications.enabled ? t("app.settings.notificationsOn") : t("app.settings.notificationsOff"), state.settings.notifications.enabled, "notifications")}
        ${renderSwitch(t("app.settings.attendance"), state.settings.attendance.enabled ? t("app.settings.attendanceOn") : t("app.settings.attendanceOff"), state.settings.attendance.enabled, "attendance")}
        <p class="md-body-small md-muted">${esc(t("app.settings.notificationsDemo"))}</p>
      </section>

      <section class="app-section app-settings-card">
        <h2>${icon("palette")}${esc(t("app.settings.appearance"))}</h2>
        <p>${esc(t("app.settings.themeHint"))}</p>
        <div class="app-segment" role="group" aria-label="${esc(t("app.settings.theme"))}">${themeChips}</div>
        <p class="md-body-small md-muted" style="margin-top:12px">${esc(t("app.settings.accent"))}</p>
        <div class="app-accent-row" role="group" aria-label="${esc(t("app.settings.accent"))}">${accents}</div>
        <p class="md-body-small md-muted" style="margin-top:12px">${esc(t("app.settings.language"))}</p>
        <div class="app-segment" role="group" aria-label="${esc(t("app.settings.language"))}">${languageChips}</div>
      </section>

      <section class="app-section app-settings-card">
        <h2>${icon("reset")}${esc(t("app.settings.demoTools"))}</h2>
        <p>${esc(t("app.settings.resetText"))}</p>
        <div class="app-settings-links">
          <button class="md-button md-button--tonal md-button--small" type="button" data-action="reset-demo">${icon("reset", "icon--sm")}${esc(t("app.settings.reset"))}</button>
          <button class="md-button md-button--text md-button--small" type="button" data-action="install">${icon("download", "icon--sm")}${esc(t("app.install"))}</button>
        </div>
      </section>

      <section class="app-section app-settings-card">
        <h2>${icon("sync")}${esc(t("app.settings.sync"))}</h2>
        <p>${esc(t("app.settings.syncMeta"))}</p>
        <p class="md-body-small md-muted">${esc(t("app.settings.syncDemo"))}</p>
      </section>

      <section class="app-section app-settings-card">
        <h2>${icon("info")}${esc(t("app.settings.about"))}</h2>
        <p>${esc(t("app.settings.aboutText"))}</p>
        <div class="app-tags" style="margin-top:8px">
          ${tag(t("app.settings.demoVersion"))}
          ${tag(navigator.onLine ? t("app.settings.online") : t("app.settings.offline"))}
          ${tag(t("app.settings.dataBadge"))}
          ${tag(t("app.settings.noSync"))}
        </div>
        <div class="app-settings-links">
          <a class="md-button md-button--filled md-button--small" href="https://github.com/nekam13/skolni-planovac-md3/releases/latest" target="_blank" rel="noopener" data-apk-link>${icon("download", "icon--sm")}${esc(t("app.settings.download"))}</a>
          <a class="md-button md-button--text md-button--small" href="index.html">${esc(t("app.settings.aboutLink"))}</a>
        </div>
        <p class="md-body-small md-muted" style="margin-top:12px">${esc(t("app.settings.dataText"))}</p>
      </section>

      ${renderQuote()}`;
  }

  const screenRoot = document.getElementById("screen-root");
  const fabWrap = document.getElementById("fab-wrap");
  const fab = document.getElementById("fab");
  const fabMenu = document.getElementById("fab-menu");
  const toastEl = document.getElementById("toast");
  let toastTimer = null;
  let confirmCallback = null;

  function render() {
    if (ui.selectedSubjectId && !state.subjects.some((subject) => subject.id === ui.selectedSubjectId)) {
      ui.selectedSubjectId = null;
    }
    let html;
    if (ui.screen === "exams") html = renderExams();
    else if (ui.screen === "subjects") {
      const subject = state.subjects.find((item) => item.id === ui.selectedSubjectId);
      html = subject ? renderSubjectDetail(subject) : renderSubjects();
    } else if (ui.screen === "settings") html = renderSettings();
    else html = renderSchedule();
    screenRoot.innerHTML = html;
    updateNav();
    renderFab();
  }

  function updateNav() {
    document.querySelectorAll("[data-screen]").forEach((button) => {
      const active = button.dataset.screen === ui.screen;
      button.classList.toggle("is-active", active);
      if (active) button.setAttribute("aria-current", "page");
      else button.removeAttribute("aria-current");
    });
  }

  function fabButton(action, iconName, label, extra) {
    return `<button type="button" data-action="${action}" ${extra || ""}>${icon(iconName)}<span>${esc(label)}</span></button>`;
  }

  function renderFab() {
    const items = [];
    if (ui.screen === "schedule") {
      items.push(fabButton("open-exam", "edit-note", t("app.schedule.addExam")));
      items.push(fabButton("open-homework", "clipboard", t("app.schedule.addHomework")));
      items.push(fabButton("open-activity", "users", t("app.schedule.addActivity")));
      items.push(fabButton("open-grade", "star", t("app.schedule.addGrade"), ui.selectedSubjectId ? `data-subject="${esc(ui.selectedSubjectId)}"` : ""));
      items.push(fabButton("open-attendance", "users", t("app.schedule.addAttendance")));
    } else if (ui.screen === "exams") {
      items.push(fabButton("open-exam", "edit-note", t("app.schedule.addExam")));
      items.push(fabButton("open-homework", "clipboard", t("app.schedule.addHomework")));
    } else if (ui.screen === "subjects") {
      if (ui.selectedSubjectId) {
        items.push(fabButton("open-grade", "star", t("app.schedule.addGrade"), `data-subject="${esc(ui.selectedSubjectId)}"`));
        items.push(fabButton("open-attendance", "users", t("app.schedule.addAttendance")));
      }
    }
    fabWrap.style.display = items.length ? "flex" : "none";
    fabMenu.innerHTML = items.join("");
    fabMenu.hidden = true;
    fab.setAttribute("aria-expanded", "false");
  }

  function toggleFab() {
    const open = fabMenu.hidden;
    fabMenu.hidden = !open;
    fab.setAttribute("aria-expanded", String(open));
  }

  function closeFab() {
    if (!fabMenu || fabMenu.hidden) return;
    fabMenu.hidden = true;
    fab.setAttribute("aria-expanded", "false");
  }

  function setScreen(screen) {
    ui.screen = screen;
    ui.selectedSubjectId = null;
    closeFab();
    document.querySelectorAll("dialog[open]").forEach(closeDialog);
    render();
    screenRoot.focus({ preventScroll: true });
    scrollTop();
  }

  function scrollTop() {
    window.scrollTo({ top: 0, behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
  }

  function showToast(message) {
    toastEl.textContent = message;
    toastEl.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      toastEl.hidden = true;
    }, 2600);
  }

  function applyTheme() {
    const theme = currentTheme();
    const dark = theme === "dark" || (theme === "system" && window.matchMedia("(prefers-color-scheme: dark)").matches);
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    document.querySelectorAll("[data-app-theme-toggle]").forEach((button) => {
      button.setAttribute("aria-pressed", String(dark));
      const use = button.querySelector("use");
      if (use) use.setAttribute("href", dark ? "assets/icons.svg#i-sun" : "assets/icons.svg#i-moon");
    });
  }

  function setTheme(value) {
    try {
      localStorage.setItem("skolnicek-theme", value);
    } catch (_) {
      /* Ignore storage errors. */
    }
    applyTheme();
    render();
  }

  function applyAccent() {
    document.documentElement.dataset.accent = currentAccent();
  }

  function setAccent(value) {
    try {
      localStorage.setItem("skolnicek-accent", value);
    } catch (_) {
      /* Ignore storage errors. */
    }
    applyAccent();
    render();
  }

  function openDialog(id) {
    const dialog = document.getElementById(id);
    if (!dialog) return;
    if (typeof dialog.showModal === "function") dialog.showModal();
    else dialog.setAttribute("open", "");
  }

  function closeDialog(dialog) {
    if (!dialog) return;
    if (typeof dialog.close === "function") dialog.close();
    else dialog.removeAttribute("open");
  }

  function field(form, name) {
    return form.querySelector(`[name="${name}"]`);
  }

  function fillSubjectSelect(select, selectedId) {
    if (!select) return;
    select.innerHTML = state.subjects
      .map((subject) => `<option value="${esc(subject.id)}" ${subject.id === selectedId ? "selected" : ""}>${esc(D.subjectName(subject))}</option>`)
      .join("");
  }

  function openGradeDialog(opts) {
    const options = opts || {};
    const form = document.getElementById("form-grade");
    form.reset();
    const subjectId = options.subjectId || ui.selectedSubjectId || state.subjects[0]?.id || "";
    const subjectSelect = field(form, "subjectId");
    fillSubjectSelect(subjectSelect, subjectId);
    subjectSelect.disabled = Boolean(options.examId);
    const context = document.getElementById("grade-context");
    const exam = options.examId ? state.exams.find((item) => item.id === options.examId) : null;
    context.hidden = !exam;
    context.textContent = exam ? t("app.dialog.gradeExam", { title: exam.title }) : "";
    field(form, "gradeId").value = options.grade?.id || "";
    field(form, "examId").value = options.examId || "";
    field(form, "simulated").value = options.simulated ? "1" : "0";
    if (options.grade) {
      field(form, "value").value = options.grade.value;
      field(form, "weight").value = options.grade.weight;
      field(form, "star").checked = Boolean(options.grade.star);
      field(form, "note").value = options.grade.note || "";
    }
    document.getElementById("grade-title").textContent = options.simulated
      ? t("app.dialog.simulatedTitle")
      : options.grade
        ? t("app.dialog.gradeEditTitle")
        : t("app.dialog.gradeTitle");
    openDialog("dialog-grade");
  }

  function openExamDialog(exam) {
    const form = document.getElementById("form-exam");
    form.reset();
    fillSubjectSelect(field(form, "subjectId"), exam?.subjectId || state.subjects[0]?.id);
    field(form, "examId").value = exam?.id || "";
    field(form, "title").value = exam?.title || "";
    field(form, "date").value = exam?.date || D.toISO(ui.selectedDate);
    field(form, "description").value = exam?.description || "";
    document.querySelector("#dialog-exam h2").textContent = exam ? t("app.dialog.examEditTitle") : t("app.dialog.examTitle");
    openDialog("dialog-exam");
  }

  function openHomeworkDialog(homework) {
    const form = document.getElementById("form-homework");
    form.reset();
    fillSubjectSelect(field(form, "subjectId"), homework?.subjectId || state.subjects[0]?.id);
    field(form, "homeworkId").value = homework?.id || "";
    field(form, "title").value = homework?.title || "";
    field(form, "date").value = homework?.date || D.toISO(ui.selectedDate);
    field(form, "description").value = homework?.description || "";
    document.querySelector("#dialog-homework h2").textContent = homework ? t("app.dialog.homeworkEditTitle") : t("app.dialog.homeworkTitle");
    openDialog("dialog-homework");
  }

  function openActivityDialog() {
    const form = document.getElementById("form-activity");
    form.reset();
    field(form, "start").value = "15:00";
    field(form, "end").value = "16:00";
    document.getElementById("activity-day").textContent = t("app.dialog.activityDay", { date: fmtLong(ui.selectedDate) });
    openDialog("dialog-activity");
  }

  function openAttendanceDialog() {
    const form = document.getElementById("form-attendance");
    form.reset();
    field(form, "date").value = D.toISO(ui.screen === "schedule" ? ui.selectedDate : new Date());
    fillSubjectSelect(field(form, "subjectId"), state.subjects[0]?.id);
    field(form, "status").value = "ABSENT";
    openDialog("dialog-attendance");
  }

  function openSubjectDialog(subject) {
    const form = document.getElementById("form-subject");
    form.reset();
    form.dataset.subjectId = subject?.id || "";
    if (subject) {
      field(form, "name").value = subject.name;
      field(form, "abbr").value = subject.abbr;
    }
    document.querySelector("#dialog-subject h2").textContent = subject ? t("app.dialog.subjectEditTitle") : t("app.dialog.subjectTitle");
    openDialog("dialog-subject");
  }

  function askConfirm(message, callback, options) {
    const opts = options || {};
    confirmCallback = callback;
    document.querySelector("#dialog-confirm .app-dialog__head h2").textContent = opts.title || t("app.dialog.deleteTitle");
    document.querySelector("#dialog-confirm .app-dialog__body p").textContent = message;
    const yes = document.getElementById("confirm-yes");
    const no = document.querySelector("#dialog-confirm [data-close]");
    yes.textContent = opts.confirmLabel || t("app.dialog.yes");
    if (no) no.textContent = opts.cancelLabel || t("app.dialog.cancelAction");
    openDialog("dialog-confirm");
  }

  function installDemo() {
    if (!ui.installPrompt) {
      showToast(t("app.settings.installUnavailable"));
      return;
    }
    ui.installPrompt.prompt();
    ui.installPrompt.userChoice.then((choice) => {
      ui.installPrompt = null;
      if (choice.outcome === "accepted") showToast(t("app.installDone"));
    });
  }

  function registerServiceWorker() {
    if (!("serviceWorker" in navigator)) return;
    window.addEventListener("load", () => {
      navigator.serviceWorker.register("sw.js").catch(() => {
        /* The demo still works online. */
      });
    });
  }

  function handleClick(event) {
    const closeEl = event.target.closest("[data-close]");
    if (closeEl) {
      closeDialog(closeEl.closest("dialog"));
      return;
    }
    const screenEl = event.target.closest("[data-screen]");
    if (screenEl) {
      setScreen(screenEl.dataset.screen);
      return;
    }
    const actionEl = event.target.closest("[data-action]");
    if (actionEl && actionEl.tagName !== "SELECT") {
      event.preventDefault();
      handleAction(actionEl);
    }
  }

  function handleAction(el) {
    closeFab();
    const action = el.dataset.action;
    const today = new Date();
    switch (action) {
      case "select-date":
        ui.selectedDate = D.parseISO(el.dataset.date);
        render();
        break;
      case "prev-week":
        ui.selectedDate = D.addDays(ui.selectedDate, -7);
        render();
        break;
      case "next-week":
        ui.selectedDate = D.addDays(ui.selectedDate, 7);
        render();
        break;
      case "today":
        ui.selectedDate = new Date();
        render();
        break;
      case "open-subject":
        ui.selectedSubjectId = el.dataset.id;
        ui.screen = "subjects";
        render();
        scrollTop();
        break;
      case "back-subjects":
        ui.selectedSubjectId = null;
        render();
        scrollTop();
        break;
      case "pager":
        ui.subjectCard = Number(el.dataset.value) || 0;
        render();
        break;
      case "trend-period":
        ui.trendPeriod = el.dataset.value;
        render();
        break;
      case "trend-subject":
        ui.trendSubject = el.dataset.value;
        render();
        break;
      case "sort":
        ui.sort = el.dataset.value;
        render();
        break;
      case "open-exam":
        openExamDialog(el.dataset.exam ? state.exams.find((exam) => exam.id === el.dataset.exam) : null);
        break;
      case "open-homework":
        openHomeworkDialog(el.dataset.homework ? state.homework.find((item) => item.id === el.dataset.homework) : null);
        break;
      case "open-grade":
        openGradeDialog({
          grade: el.dataset.grade ? state.grades.find((grade) => grade.id === el.dataset.grade) : null,
          subjectId: el.dataset.subject || ui.selectedSubjectId,
          examId: el.dataset.exam,
          simulated: el.dataset.simulated === "1",
        });
        break;
      case "open-activity":
        openActivityDialog();
        break;
      case "open-attendance":
        openAttendanceDialog();
        break;
      case "open-subject-dialog":
        openSubjectDialog(null);
        break;
      case "edit-subject":
        openSubjectDialog(state.subjects.find((subject) => subject.id === el.dataset.id));
        break;
      case "simulate":
        openGradeDialog({ subjectId: el.dataset.subject, simulated: true });
        break;
      case "reset-simulated":
        delete ui.simulated[el.dataset.subject];
        render();
        showToast(t("app.subjects.simulatedReset"));
        break;
      case "save-simulated": {
        const subjectId = el.dataset.subject;
        const simulated = ui.simulated[subjectId] || [];
        simulated.forEach((grade) => {
          state.grades.push({
            id: D.uid("g"),
            subjectId,
            value: grade.value,
            weight: grade.weight,
            star: Boolean(grade.star),
            date: D.toISO(today),
            periodId: D.periodId(state),
            note: "",
          });
        });
        delete ui.simulated[subjectId];
        D.saveState(state);
        render();
        showToast(t("app.toast.saved"));
        break;
      }
      case "toggle-homework": {
        const homework = state.homework.find((item) => item.id === el.dataset.id);
        if (homework) {
          homework.done = !homework.done;
          D.saveState(state);
          render();
          showToast(t("app.toast.saved"));
        }
        break;
      }
      case "delete-exam": {
        const exam = state.exams.find((item) => item.id === el.dataset.id);
        if (exam) {
          askConfirm(t("app.dialog.deleteText"), () => {
            state.exams = state.exams.filter((item) => item.id !== exam.id);
            D.saveState(state);
            render();
            showToast(t("app.exams.examDeleted"));
          });
        }
        break;
      }
      case "delete-homework": {
        const homework = state.homework.find((item) => item.id === el.dataset.id);
        if (homework) {
          askConfirm(t("app.dialog.deleteText"), () => {
            state.homework = state.homework.filter((item) => item.id !== homework.id);
            D.saveState(state);
            render();
            showToast(t("app.exams.homeworkDeleted"));
          });
        }
        break;
      }
      case "delete-grade": {
        const grade = state.grades.find((item) => item.id === el.dataset.id);
        if (grade) {
          askConfirm(t("app.dialog.deleteText"), () => {
            state.grades = state.grades.filter((item) => item.id !== grade.id);
            state.exams.forEach((exam) => {
              if (exam.gradeId === grade.id) exam.gradeId = null;
            });
            D.saveState(state);
            render();
            showToast(t("app.toast.deleted"));
          });
        }
        break;
      }
      case "delete-activity": {
        const activity = state.activities.find((item) => item.id === el.dataset.id);
        if (activity) {
          askConfirm(t("app.dialog.deleteText"), () => {
            state.activities = state.activities.filter((item) => item.id !== activity.id);
            D.saveState(state);
            render();
            showToast(t("app.activity.deleted"));
          });
        }
        break;
      }
      case "delete-subject": {
        const subjectId = el.dataset.id;
        const used =
          state.schedule.some((lesson) => lesson.subjectId === subjectId) ||
          state.grades.some((grade) => grade.subjectId === subjectId) ||
          state.exams.some((exam) => exam.subjectId === subjectId) ||
          state.homework.some((item) => item.subjectId === subjectId) ||
          state.attendance.some((item) => item.subjectId === subjectId) ||
          state.reportGrades.some((report) => report.subjectId === subjectId);
        if (used) {
          showToast(t("app.subjects.cannotDelete"));
          break;
        }
        askConfirm(t("app.dialog.deleteText"), () => {
          state.subjects = state.subjects.filter((subject) => subject.id !== subjectId);
          ui.selectedSubjectId = null;
          D.saveState(state);
          render();
          showToast(t("app.subjects.subjectDeleted"));
        });
        break;
      }
      case "attendance": {
        const date = D.parseISO(el.dataset.date);
        const lesson = date ? D.lessonsForDate(state, date).find((item) => item.id === el.dataset.lesson || item.sourceId === el.dataset.lesson) : null;
        if (!date || !lesson) break;
        const iso = D.toISO(date);
        const existing = state.attendance.find(
          (record) =>
            record.date === iso &&
            ((record.lessonId && (record.lessonId === lesson.id || record.lessonId === lesson.sourceId)) ||
              (!record.lessonId && record.slot === lesson.slot && record.subjectId === lesson.subjectId)),
        );
        const status = el.dataset.status;
        if (!status) {
          if (existing) state.attendance = state.attendance.filter((record) => record !== existing);
          D.saveState(state);
          render();
          showToast(t("app.attendance.cleared"));
          break;
        }
        const planned = iso > D.toISO(today);
        if (existing) {
          existing.status = status;
          existing.planned = planned;
        } else {
          state.attendance.push({
            id: D.uid("a"),
            date: iso,
            subjectId: lesson.subjectId,
            lessonId: lesson.sourceId,
            slot: lesson.slot,
            status,
            planned,
            note: "",
            schoolYear: state.settings.schoolYear,
          });
        }
        D.saveState(state);
        render();
        showToast(planned ? t("app.attendance.planned") : t("app.attendance.saved"));
        break;
      }
      case "mark-present": {
        const added = D.markDayPresent(state, ui.selectedDate);
        D.saveState(state);
        render();
        showToast(added.length ? t("app.toast.present") : t("app.schedule.dayPresentDone"));
        break;
      }
      case "reset-demo":
        askConfirm(t("app.settings.resetConfirm"), () => {
          state = D.resetState();
          ui.selectedSubjectId = null;
          ui.simulated = {};
          ui.selectedDate = D.nextSchoolDay(new Date(), true);
          render();
          showToast(t("app.settings.resetDone"));
        }, { title: t("app.settings.resetConfirmTitle"), confirmLabel: t("app.settings.resetConfirmAction") });
        break;
      case "theme":
        setTheme(el.dataset.value);
        break;
      case "accent":
        setAccent(el.dataset.value);
        break;
      case "lang":
        window.SK.setLang(el.dataset.value);
        break;
      case "install":
        installDemo();
        break;
      default:
        break;
    }
  }

  function handleChange(event) {
    const toggle = event.target.closest("[data-toggle]");
    if (toggle) {
      if (toggle.dataset.toggle === "notifications") state.settings.notifications.enabled = toggle.checked;
      if (toggle.dataset.toggle === "attendance") state.settings.attendance.enabled = toggle.checked;
      D.saveState(state);
      render();
      showToast(t("app.toast.saved"));
      return;
    }
    const report = event.target.closest('select[data-action="report-grade"]');
    if (report) {
      const subjectId = report.dataset.subject;
      const semester = Number(report.dataset.semester);
      const value = report.value;
      const existing = state.reportGrades.find((item) => item.subjectId === subjectId && item.semester === semester);
      if (!value) {
        state.reportGrades = state.reportGrades.filter((item) => item !== existing);
      } else if (existing) {
        existing.value = value;
      } else {
        state.reportGrades.push({
          id: D.uid("r"),
          subjectId,
          semester,
          value,
          note: "",
          schoolYear: state.settings.schoolYear,
        });
      }
      D.saveState(state);
      render();
      showToast(t("app.subjects.reportSaved"));
    }
  }

  document.getElementById("form-grade").addEventListener("submit", (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    let subjectId = String(data.get("subjectId") || "");
    const value = String(data.get("value") || "1");
    const weight = Math.min(10, Math.max(1, parseInt(String(data.get("weight") || "1"), 10) || 1));
    const star = data.get("star") === "on";
    const note = String(data.get("note") || "").trim();
    const gradeId = String(data.get("gradeId") || "");
    const examId = String(data.get("examId") || "");
    const simulated = String(data.get("simulated") || "0") === "1";
    if (!subjectId) {
      showToast(t("app.dialog.required"));
      return;
    }
    if (simulated) {
      ui.simulated[subjectId] = [...(ui.simulated[subjectId] || []), { value, weight, star }];
      closeDialog(document.getElementById("dialog-grade"));
      render();
      showToast(t("app.subjects.simulatedSaved"));
      return;
    }
    let gradeDate = D.toISO(new Date());
    const exam = examId ? state.exams.find((item) => item.id === examId) : null;
    if (exam) {
      subjectId = exam.subjectId;
      gradeDate = exam.date;
    }
    if (gradeId) {
      const grade = state.grades.find((item) => item.id === gradeId);
      if (grade) {
        grade.value = value;
        grade.weight = weight;
        grade.star = star;
        grade.note = note;
      }
    } else {
      const grade = {
        id: D.uid("g"),
        subjectId,
        value,
        weight,
        star,
        date: gradeDate,
        periodId: D.periodId(state),
        note,
      };
      state.grades.push(grade);
      if (exam) exam.gradeId = grade.id;
    }
    D.saveState(state);
    closeDialog(document.getElementById("dialog-grade"));
    render();
    showToast(examId ? t("app.exams.gradeAdded") : t("app.toast.saved"));
  });

  document.getElementById("form-exam").addEventListener("submit", (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const examId = String(data.get("examId") || "");
    const title = String(data.get("title") || "").trim();
    const subjectId = String(data.get("subjectId") || "");
    const date = String(data.get("date") || "");
    const description = String(data.get("description") || "").trim();
    if (!title || !subjectId || !date) {
      showToast(t("app.dialog.required"));
      return;
    }
    const dateObj = D.parseISO(date);
    const lessonId = dateObj ? D.lessonChoices(state, dateObj, subjectId)[0]?.lessonId || null : null;
    if (examId) {
      const exam = state.exams.find((item) => item.id === examId);
      if (exam) {
        exam.title = title;
        exam.subjectId = subjectId;
        exam.date = date;
        exam.description = description;
        exam.lessonId = lessonId;
      }
    } else {
      state.exams.push({
        id: D.uid("e"),
        title,
        description,
        subjectId,
        date,
        lessonId,
        gradeId: null,
        periodId: D.periodId(state),
      });
    }
    D.saveState(state);
    closeDialog(document.getElementById("dialog-exam"));
    render();
    showToast(t("app.exams.examAdded"));
  });

  document.getElementById("form-homework").addEventListener("submit", (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const homeworkId = String(data.get("homeworkId") || "");
    const title = String(data.get("title") || "").trim();
    const subjectId = String(data.get("subjectId") || "");
    const date = String(data.get("date") || "");
    const description = String(data.get("description") || "").trim();
    if (!title || !subjectId || !date) {
      showToast(t("app.dialog.required"));
      return;
    }
    const dateObj = D.parseISO(date);
    const lessonId = dateObj ? D.lessonChoices(state, dateObj, subjectId)[0]?.lessonId || null : null;
    if (homeworkId) {
      const homework = state.homework.find((item) => item.id === homeworkId);
      if (homework) {
        homework.title = title;
        homework.subjectId = subjectId;
        homework.date = date;
        homework.description = description;
        homework.lessonId = lessonId;
      }
    } else {
      state.homework.push({
        id: D.uid("h"),
        title,
        description,
        subjectId,
        date,
        lessonId,
        done: false,
        periodId: D.periodId(state),
      });
    }
    D.saveState(state);
    closeDialog(document.getElementById("dialog-homework"));
    render();
    showToast(t("app.exams.homeworkAdded"));
  });

  document.getElementById("form-activity").addEventListener("submit", (event) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const name = String(data.get("name") || "").trim();
    const place = String(data.get("place") || "").trim();
    const start = String(data.get("start") || "15:00");
    const end = String(data.get("end") || "16:00");
    if (!name) {
      showToast(t("app.dialog.required"));
      return;
    }
    state.activities.push({
      id: D.uid("act"),
      name,
      nameEn: name,
      weekday: D.weekday(ui.selectedDate),
      start,
      end,
      place,
      placeEn: place,
      note: "",
      icon: "CLUB",
    });
    D.saveState(state);
    closeDialog(document.getElementById("dialog-activity"));
    render();
    showToast(t("app.activity.added"));
  });

  document.getElementById("form-attendance").addEventListener("submit", (event) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const date = String(data.get("date") || "");
    const subjectId = String(data.get("subjectId") || "");
    const status = String(data.get("status") || "ABSENT");
    const note = String(data.get("note") || "").trim();
    const dateObj = D.parseISO(date);
    if (!dateObj || !subjectId) {
      showToast(t("app.dialog.required"));
      return;
    }
    const lesson = D.lessonsForDate(state, dateObj).find((item) => item.subjectId === subjectId && !item.dropped);
    state.attendance.push({
      id: D.uid("a"),
      date,
      subjectId,
      lessonId: lesson ? lesson.sourceId : null,
      slot: lesson ? lesson.slot : null,
      status,
      planned: date > D.toISO(new Date()),
      note,
      schoolYear: state.settings.schoolYear,
    });
    D.saveState(state);
    closeDialog(document.getElementById("dialog-attendance"));
    render();
    showToast(t("app.attendance.saved"));
  });

  document.getElementById("form-subject").addEventListener("submit", (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const name = String(data.get("name") || "").trim();
    const abbr = String(data.get("abbr") || "").trim().toUpperCase();
    if (!name || !abbr) {
      showToast(t("app.dialog.required"));
      return;
    }
    const subjectId = form.dataset.subjectId;
    if (subjectId) {
      const subject = state.subjects.find((item) => item.id === subjectId);
      if (subject) {
        subject.name = name;
        subject.nameEn = name;
        subject.abbr = abbr;
      }
    } else {
      state.subjects.push({ id: D.uid("s"), name, nameEn: name, abbr });
    }
    D.saveState(state);
    closeDialog(document.getElementById("dialog-subject"));
    render();
    showToast(t("app.subjects.subjectAdded"));
  });

  document.getElementById("confirm-yes").addEventListener("click", () => {
    const callback = confirmCallback;
    confirmCallback = null;
    closeDialog(document.getElementById("dialog-confirm"));
    if (callback) callback();
  });

  document.querySelectorAll(".app-dialog").forEach((dialog) => {
    dialog.addEventListener("click", (event) => {
      if (event.target === dialog) closeDialog(dialog);
    });
    dialog.addEventListener("close", () => {
      const form = dialog.querySelector("form");
      if (form) form.reset();
    });
  });

  document.addEventListener("click", handleClick);
  document.addEventListener("change", handleChange);
  document.addEventListener("sk:langchange", () => {
    render();
  });
  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape") closeFab();
  });
  document.addEventListener("click", (event) => {
    if (!event.target.closest("#fab-wrap")) closeFab();
  });
  window.addEventListener("storage", (event) => {
    if (event.key === "skolnicek-lang") {
      const lang = event.newValue === "en" ? "en" : "cs";
      window.SK.applyTranslations(document, lang);
      render();
    }
    if (event.key === "skolnicek-theme") {
      applyTheme();
      render();
    }
    if (event.key === "skolnicek-accent") {
      applyAccent();
      render();
    }
  });
  window.addEventListener("online", () => {
    if (ui.screen === "settings") render();
  });
  window.addEventListener("offline", () => {
    if (ui.screen === "settings") render();
  });
  window.addEventListener("beforeinstallprompt", (event) => {
    event.preventDefault();
    ui.installPrompt = event;
  });
  window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change", () => {
    if (currentTheme() === "system") {
      applyTheme();
      render();
    }
  });

  document.getElementById("demo-bar-close")?.addEventListener("click", () => {
    document.getElementById("demo-bar").hidden = true;
  });
  document.querySelectorAll("[data-lang-toggle]").forEach((button) => {
    button.addEventListener("click", () => window.SK.setLang(window.SK.getLang() === "cs" ? "en" : "cs"));
  });
  document.querySelectorAll("[data-app-theme-toggle]").forEach((button) => {
    button.addEventListener("click", () => setTheme(document.documentElement.dataset.theme === "dark" ? "light" : "dark"));
  });
  fab.addEventListener("click", toggleFab);

  const params = new URLSearchParams(window.location.search);
  if (params.has("fresh")) {
    try {
      localStorage.removeItem(D.STORAGE_KEY);
    } catch (_) {
      /* Ignore storage errors. */
    }
    state = D.loadState();
  }
  if (params.has("embed")) document.body.classList.add("is-embedded");
  const requestedScreen = params.get("screen");
  if (["schedule", "exams", "subjects", "settings"].includes(requestedScreen)) ui.screen = requestedScreen;
  const requestedDate = D.parseISO(params.get("date"));
  if (requestedDate) ui.selectedDate = requestedDate;

  window.SK.applyTranslations(document, window.SK.getLang());
  applyTheme();
  applyAccent();
  render();
  registerServiceWorker();
})();
