import SwiftUI

/// Písemky a domácí úkoly: plánování, odškrtávání a oznámkování písemky.
struct ExamsView: View {
    @EnvironmentObject private var store: AppStore
    @State private var showExamForm = false
    @State private var showHomeworkForm = false
    @State private var editingExam: Exam?
    @State private var editingHomework: Homework?
    @State private var gradingExam: Exam?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    PageHeader(
                        title: L10n.t("exams.title"),
                        eyebrow: L10n.t("exams.eyebrow"),
                        subtitle: L10n.t("exams.subtitle"),
                        trailing: SchoolPeriods.semesterLabel(store.state.settings.semester)
                    )
                    pendingExams
                    openHomework
                    finishedHomework
                    finishedExams
                }
                .padding(16)
                .frame(maxWidth: 780)
                .frame(maxWidth: .infinity)
            }
            .background(Color(.systemGroupedBackground))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItemGroup(placement: .primaryAction) {
                    Menu {
                        Button {
                            showExamForm = true
                        } label: {
                            Label(L10n.t("exams.add"), systemImage: "doc.badge.plus")
                        }
                        Button {
                            showHomeworkForm = true
                        } label: {
                            Label(L10n.t("exams.newHomework"), systemImage: "checklist")
                        }
                    } label: {
                        Image(systemName: "plus")
                    }
                    .disabled(store.state.subjects.isEmpty)
                }
            }
            .sheet(isPresented: $showExamForm) {
                ExamFormView { title, subjectId, date, note in
                    store.addExam(title: title, subjectId: subjectId, date: date, note: note)
                }
                .environmentObject(store)
            }
            .sheet(isPresented: $showHomeworkForm) {
                HomeworkFormView { title, subjectId, date, note in
                    store.addHomework(title: title, subjectId: subjectId, date: date, note: note)
                }
                .environmentObject(store)
            }
            .sheet(item: $editingExam) { exam in
                ExamFormView(exam: exam) { title, subjectId, date, note in
                    store.updateExam(exam, title: title, subjectId: subjectId, date: date, note: note)
                }
                .environmentObject(store)
            }
            .sheet(item: $editingHomework) { item in
                HomeworkFormView(homework: item) { title, subjectId, date, note in
                    store.updateHomework(item, title: title, subjectId: subjectId, date: date, note: note)
                }
                .environmentObject(store)
            }
            .sheet(item: $gradingExam) { exam in
                ExamGradeView(exam: exam) { value, weight in
                    store.finishExam(exam, value: value, weight: weight)
                }
            }
        }
    }

    private var pendingExams: some View {
        let exams = store.activeExams()
        return VStack(spacing: 10) {
            SectionHeading(
                title: L10n.t("exams.pending"),
                trailing: exams.isEmpty ? nil : "\(exams.count) \(L10n.plural("unit.exam", exams.count))"
            )
            if exams.isEmpty {
                EmptyCard(
                    systemImage: "doc.text",
                    title: L10n.t("exams.empty"),
                    text: L10n.t("exams.emptyText")
                )
            } else {
                ForEach(exams) { exam in
                    examCard(exam)
                }
            }
        }
    }

    private func examCard(_ exam: Exam) -> some View {
        let subject = store.state.subject(exam.subjectId)
        let day = Day(iso: exam.date)
        let range = day.map { ScheduleEngine.lessonRange(store.state, day: $0, lesson: examLesson(exam)) }
        return VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 8) {
                Circle()
                    .fill(SkTheme.subjectColor(subject.name))
                    .frame(width: 10, height: 10)
                Text(exam.title)
                    .font(.headline)
                Spacer(minLength: 4)
                if let day {
                    Text(ScheduleEngine.formattedDayMonth(day))
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                }
            }
            Text(subject.name)
                .font(.subheadline)
                .foregroundStyle(.secondary)
            if !exam.description.isEmpty {
                Text(exam.description)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            if let range {
                BadgeLabel(text: range, systemImage: "clock")
            }
            HStack(spacing: 8) {
                Button {
                    gradingExam = exam
                } label: {
                    Label(L10n.t("exams.grade"), systemImage: "checkmark.seal")
                        .font(.footnote.weight(.semibold))
                }
                .buttonStyle(.bordered)
                .controlSize(.small)

                Button {
                    editingExam = exam
                } label: {
                    Label(L10n.t("common.edit"), systemImage: "pencil")
                        .font(.footnote.weight(.semibold))
                }
                .buttonStyle(.bordered)
                .controlSize(.small)

                Button(role: .destructive) {
                    store.deleteExam(exam)
                } label: {
                    Label(L10n.t("common.delete"), systemImage: "trash")
                        .font(.footnote.weight(.semibold))
                }
                .buttonStyle(.bordered)
                .controlSize(.small)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard()
    }

    private func examLesson(_ exam: Exam) -> ResolvedLesson {
        let day = Day(iso: exam.date) ?? Day.today
        let lessons = ScheduleEngine.lessonsForDate(store.state, day: day)
        if let match = ScheduleEngine.lesson(for: exam.lessonId, subjectId: exam.subjectId, lessons: lessons) {
            return match
        }
        return ResolvedLesson(
            id: exam.id,
            sourceId: exam.id,
            subjectId: exam.subjectId,
            slot: 0,
            teacher: "",
            room: "",
            start: "",
            end: ""
        )
    }

    private var openHomework: some View {
        let homework = store.openHomework()
        return VStack(spacing: 10) {
            SectionHeading(
                title: L10n.t("exams.homework"),
                trailing: homework.isEmpty ? nil : "\(homework.count) \(L10n.plural("unit.homework", homework.count))"
            )
            if homework.isEmpty {
                Text(L10n.t("exams.homeworkEmpty"))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                ForEach(homework) { item in
                    homeworkCard(item)
                }
            }
        }
    }

    private var finishedHomework: some View {
        let homework = store.finishedHomework()
        return Group {
            if !homework.isEmpty {
                VStack(spacing: 10) {
                    SectionHeading(title: L10n.t("exams.homeworkDone"))
                    ForEach(homework) { item in
                        homeworkCard(item)
                    }
                }
            }
        }
    }

    private func homeworkCard(_ item: Homework) -> some View {
        let subject = store.state.subject(item.subjectId)
        return HStack(spacing: 10) {
            Button {
                store.toggleHomework(item)
            } label: {
                Image(systemName: item.done ? "checkmark.circle.fill" : "circle")
                    .font(.title3)
                    .foregroundStyle(item.done ? Color.accentColor : Color.secondary)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.t("common.done"))

            VStack(alignment: .leading, spacing: 3) {
                Text(item.title)
                    .font(.subheadline.weight(.semibold))
                    .strikethrough(item.done)
                HStack(spacing: 6) {
                    Text(subject.name)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    if let day = Day(iso: item.date) {
                        Text(ScheduleEngine.formattedDayMonth(day))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            Spacer(minLength: 4)
            Button {
                editingHomework = item
            } label: {
                Image(systemName: "pencil")
                    .font(.footnote)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.t("common.edit"))
            Button(role: .destructive) {
                store.deleteHomework(item)
            } label: {
                Image(systemName: "trash")
                    .font(.footnote)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.t("common.delete"))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(padding: 12)
    }

    private var finishedExams: some View {
        let exams = store.finishedExams()
        return Group {
            if !exams.isEmpty {
                VStack(spacing: 10) {
                    SectionHeading(title: L10n.t("exams.done"))
                    ForEach(exams) { exam in
                        HStack(spacing: 8) {
                            Image(systemName: "checkmark.seal")
                                .foregroundStyle(Color.accentColor)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(exam.title)
                                    .font(.subheadline.weight(.semibold))
                                Text(store.state.subjectName(exam.subjectId))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer(minLength: 4)
                            if let day = Day(iso: exam.date) {
                                Text(ScheduleEngine.formattedDayMonth(day))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .glassCard(padding: 12)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- formuláře

struct ExamFormView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss

    let exam: Exam?
    let onSave: (String, String, Day, String) -> Void

    @State private var title = ""
    @State private var subjectId = ""
    @State private var date = Day.today
    @State private var note = ""

    init(exam: Exam? = nil, onSave: @escaping (String, String, Day, String) -> Void) {
        self.exam = exam
        self.onSave = onSave
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(L10n.t("exams.titleField"), text: $title)
                        .onChange(of: title) { _, value in
                            if value.count > 80 { title = String(value.prefix(80)) }
                        }
                    Picker(L10n.t("exams.subject"), selection: $subjectId) {
                        ForEach(store.state.subjects) { subject in
                            Text(subject.name).tag(subject.id)
                        }
                    }
                    DatePicker(
                        L10n.t("exams.date"),
                        selection: Binding(
                            get: { date.date },
                            set: { date = Day(date: $0) }
                        ),
                        displayedComponents: .date
                    )
                    TextField(L10n.t("exams.note"), text: $note, axis: .vertical)
                }
            }
            .navigationTitle(exam == nil ? L10n.t("exams.add") : L10n.t("common.edit"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("common.cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("common.save")) {
                        onSave(title, subjectId, date, note)
                        dismiss()
                    }
                    .disabled(title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || subjectId.isEmpty)
                }
            }
            .onAppear {
                if let exam {
                    title = exam.title
                    subjectId = exam.subjectId
                    date = Day(iso: exam.date) ?? Day.today
                    note = exam.description
                } else if subjectId.isEmpty {
                    subjectId = store.state.subjects.first?.id ?? ""
                }
            }
        }
    }
}

struct HomeworkFormView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss

    let homework: Homework?
    let onSave: (String, String, Day, String) -> Void

    @State private var title = ""
    @State private var subjectId = ""
    @State private var date = Day.today
    @State private var note = ""

    init(homework: Homework? = nil, onSave: @escaping (String, String, Day, String) -> Void) {
        self.homework = homework
        self.onSave = onSave
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(L10n.t("exams.titleField"), text: $title)
                        .onChange(of: title) { _, value in
                            if value.count > 80 { title = String(value.prefix(80)) }
                        }
                    Picker(L10n.t("exams.subject"), selection: $subjectId) {
                        ForEach(store.state.subjects) { subject in
                            Text(subject.name).tag(subject.id)
                        }
                    }
                    DatePicker(
                        L10n.t("exams.date"),
                        selection: Binding(
                            get: { date.date },
                            set: { date = Day(date: $0) }
                        ),
                        displayedComponents: .date
                    )
                    TextField(L10n.t("exams.note"), text: $note, axis: .vertical)
                }
            }
            .navigationTitle(homework == nil ? L10n.t("exams.newHomework") : L10n.t("common.edit"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("common.cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("common.save")) {
                        onSave(title, subjectId, date, note)
                        dismiss()
                    }
                    .disabled(title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || subjectId.isEmpty)
                }
            }
            .onAppear {
                if let homework {
                    title = homework.title
                    subjectId = homework.subjectId
                    date = Day(iso: homework.date) ?? Day.today
                    note = homework.description
                } else if subjectId.isEmpty {
                    subjectId = store.state.subjects.first?.id ?? ""
                }
            }
        }
    }
}

struct ExamGradeView: View {
    @Environment(\.dismiss) private var dismiss

    let exam: Exam
    let onSave: (String, Int) -> Void

    @State private var value = "1"
    @State private var weight = 1

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(L10n.t("subjects.value"), selection: $value) {
                        ForEach(Grades.values, id: \.self) { grade in
                            Text(Grades.label(grade)).tag(grade)
                        }
                    }
                    Stepper(
                        "\(L10n.t("subjects.weight")): \(weight)",
                        value: $weight,
                        in: 1...10
                    )
                } footer: {
                    Text(exam.title)
                }
            }
            .navigationTitle(L10n.t("exams.grade"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("common.cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("common.save")) {
                        onSave(value, weight)
                        dismiss()
                    }
                }
            }
        }
    }
}
