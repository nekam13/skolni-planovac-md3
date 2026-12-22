import SwiftUI

/// Předměty s průměry a absencí. Detail předmětu drží známky a vysvědčení.
struct SubjectsView: View {
    @EnvironmentObject private var store: AppStore
    @State private var showSubjectForm = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    PageHeader(
                        title: L10n.t("subjects.title"),
                        eyebrow: L10n.t("subjects.eyebrow"),
                        subtitle: L10n.t("subjects.subtitle"),
                        trailing: averageLabel
                    )
                    sortPicker
                    if store.state.subjects.isEmpty {
                        EmptyCard(
                            systemImage: "book.closed",
                            title: L10n.t("subjects.first"),
                            text: L10n.t("subjects.firstText")
                        )
                    } else {
                        subjectList
                    }
                    addButton
                }
                .padding(16)
                .frame(maxWidth: 780)
                .frame(maxWidth: .infinity)
            }
            .background(Color(.systemGroupedBackground))
            .navigationBarTitleDisplayMode(.inline)
            .sheet(isPresented: $showSubjectForm) {
                SubjectFormView { name, abbr in
                    store.addSubject(name: name, abbr: abbr)
                }
            }
        }
    }

    private var averageLabel: String? {
        guard let average = store.overallAverage() else { return nil }
        return "\(L10n.t("subjects.overall")) \(Grades.formatAverage(average))"
    }

    private var sortPicker: some View {
        ChipPicker(
            values: SubjectSortChoice.allCases,
            selection: store.subjectSort,
            label: { $0.label },
            onSelect: { store.subjectSort = $0 }
        )
    }

    private var subjectList: some View {
        VStack(spacing: 10) {
            ForEach(store.sortedSubjects()) { subject in
                NavigationLink {
                    SubjectDetailView(subject: subject)
                        .environmentObject(store)
                } label: {
                    subjectRow(subject)
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func subjectRow(_ subject: Subject) -> some View {
        let average = store.average(for: subject.id)
        let summary = store.attendanceSummary(subjectId: subject.id)
        return HStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(SkTheme.subjectSoft(subject.name))
                    .frame(width: 46, height: 46)
                Text(subject.abbr)
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(SkTheme.subjectColor(subject.name))
            }
            VStack(alignment: .leading, spacing: 3) {
                Text(subject.name)
                    .font(.headline)
                Text(subjectDetailLine(subject, summary: summary))
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer(minLength: 4)
            VStack(alignment: .trailing, spacing: 2) {
                Text(Grades.formatAverage(average))
                    .font(.title3.weight(.bold).monospacedDigit())
                Text(L10n.t("subjects.average"))
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
            Image(systemName: "chevron.right")
                .font(.caption.weight(.semibold))
                .foregroundStyle(.tertiary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(padding: 12)
    }

    private func subjectDetailLine(_ subject: Subject, summary: AttendanceSummary) -> String {
        let count = store.grades(for: subject.id).count
        var parts = ["\(count) \(L10n.plural("unit.grade", count))"]
        if store.state.settings.attendance.enabled && summary.hasData {
            parts.append("\(L10n.t("subjects.attendance")) \(Formatters.percent(summary.percent))")
        }
        return parts.joined(separator: " · ")
    }

    private var addButton: some View {
        Button {
            showSubjectForm = true
        } label: {
            Label(L10n.t("subjects.add"), systemImage: "plus")
                .frame(maxWidth: .infinity)
        }
        .buttonStyle(.borderedProminent)
        .controlSize(.large)
    }
}

struct SubjectFormView: View {
    @Environment(\.dismiss) private var dismiss

    let subject: Subject?
    let onSave: (String, String) -> Void

    @State private var name = ""
    @State private var abbr = ""

    init(subject: Subject? = nil, onSave: @escaping (String, String) -> Void) {
        self.subject = subject
        self.onSave = onSave
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(L10n.t("subjects.name"), text: $name)
                    TextField(L10n.t("subjects.abbr"), text: $abbr)
                }
            }
            .navigationTitle(subject == nil ? L10n.t("subjects.add") : L10n.t("common.edit"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("common.cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("common.save")) {
                        onSave(name, abbr)
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .onAppear {
                name = subject?.name ?? ""
                abbr = subject?.abbr ?? ""
            }
        }
    }
}

/// Detail předmětu: známky, průměr, vysvědčení a absence.
struct SubjectDetailView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss

    let subject: Subject

    @State private var showGradeForm = false
    @State private var editingGrade: Grade?
    @State private var editingSubject = false
    @State private var confirmDelete = false
    @State private var showAttendanceForm = false
    @State private var editingAttendance: AttendanceRecord?
    @State private var deletingAttendance: AttendanceRecord?

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                header
                gradesSection
                reportSection
                attendanceSection
                deleteButton
            }
            .padding(16)
            .frame(maxWidth: 780)
            .frame(maxWidth: .infinity)
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle(subject.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button {
                    editingSubject = true
                } label: {
                    Image(systemName: "pencil")
                }
                .accessibilityLabel(L10n.t("common.edit"))
            }
        }
        .sheet(isPresented: $showGradeForm) {
            GradeFormView(subject: subject) { value, weight, star, note in
                store.addGrade(subjectId: subject.id, value: value, weight: weight, star: star, note: note)
            }
        }
        .sheet(item: $editingGrade) { grade in
            GradeFormView(subject: subject, grade: grade) { value, weight, star, note in
                store.updateGrade(grade, value: value, weight: weight, star: star, note: note)
            }
        }
        .sheet(isPresented: $editingSubject) {
            SubjectFormView(subject: subject) { name, abbr in
                store.updateSubject(subject, name: name, abbr: abbr)
            }
        }
        .sheet(isPresented: $showAttendanceForm) {
            AttendanceRecordFormView(subject: subject, record: nil)
                .environmentObject(store)
        }
        .sheet(item: $editingAttendance) { record in
            AttendanceRecordFormView(subject: subject, record: record)
                .environmentObject(store)
        }
        .confirmationDialog(
            L10n.t("attendance.deleteTitle"),
            isPresented: Binding(
                get: { deletingAttendance != nil },
                set: { if !$0 { deletingAttendance = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button(L10n.t("common.delete"), role: .destructive) {
                if let deletingAttendance {
                    store.deleteAttendance(deletingAttendance)
                    store.message = L10n.t("attendance.deleted")
                }
                deletingAttendance = nil
            }
            Button(L10n.t("common.cancel"), role: .cancel) { deletingAttendance = nil }
        } message: {
            if let deletingAttendance {
                Text(L10n.f("attendance.deleteText", attendanceDate(deletingAttendance)))
            }
        }
        .alert(L10n.t("common.delete"), isPresented: $confirmDelete) {
            Button(L10n.t("common.cancel"), role: .cancel) {}
            Button(L10n.t("common.delete"), role: .destructive) {
                store.deleteSubject(subject)
                dismiss()
            }
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .fill(SkTheme.subjectSoft(subject.name))
                        .frame(width: 60, height: 60)
                    Text(subject.abbr)
                        .font(.title3.weight(.bold))
                        .foregroundStyle(SkTheme.subjectColor(subject.name))
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(subject.name)
                        .font(.title2.weight(.bold))
                    Text("\(L10n.t("subjects.average")) \(Grades.formatAverage(store.average(for: subject.id)))")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 4)
            }
            if let trend = trendText {
                Text(trend)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard()
    }

    private var trendText: String? {
        let grades = store.grades(for: subject.id).sorted { $0.date < $1.date }
        guard grades.count >= 2 else { return nil }
        let half = grades.count / 2
        let older = Array(grades.prefix(half))
        let newer = Array(grades.suffix(grades.count - half))
        guard let olderAverage = Grades.weightedAverage(older),
              let newerAverage = Grades.weightedAverage(newer) else { return nil }
        let difference = newerAverage - olderAverage
        if abs(difference) < 0.01 {
            return "→ \(Grades.formatAverage(newerAverage))"
        }
        let arrow = difference < 0 ? "↘" : "↗"
        return "\(arrow) \(Grades.formatAverage(newerAverage))"
    }

    private var gradesSection: some View {
        let grades = store.grades(for: subject.id)
        return VStack(spacing: 10) {
            SectionHeading(
                title: L10n.t("subjects.grades"),
                trailing: grades.isEmpty ? nil : "\(grades.count) \(L10n.plural("unit.grade", grades.count))"
            )
            if grades.isEmpty {
                Text(L10n.t("subjects.noGrades"))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                ForEach(grades) { grade in
                    gradeRow(grade)
                }
            }
            Button {
                showGradeForm = true
            } label: {
                Label(L10n.t("subjects.addGrade"), systemImage: "plus")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            .controlSize(.large)
        }
    }

    private func gradeRow(_ grade: Grade) -> some View {
        HStack(spacing: 10) {
            Text(Grades.label(grade.value))
                .font(.headline.monospacedDigit())
                .frame(width: 58, height: 40)
                .background(SkTheme.subjectSoft(subject.name), in: SkTheme.smallShape)
            VStack(alignment: .leading, spacing: 2) {
                if let day = Day(iso: grade.date) {
                    Text(ScheduleEngine.formattedDayMonthYear(day))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                if !grade.note.isEmpty {
                    Text(grade.note)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            Spacer(minLength: 4)
            if grade.star {
                Image(systemName: "star.fill")
                    .font(.caption)
                    .foregroundStyle(.yellow)
            }
            Text("×\(grade.weight)")
                .font(.caption.weight(.semibold))
                .foregroundStyle(.secondary)
            Button {
                editingGrade = grade
            } label: {
                Image(systemName: "pencil")
                    .font(.caption)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.t("common.edit"))
            Button(role: .destructive) {
                store.deleteGrade(grade)
            } label: {
                Image(systemName: "trash")
                    .font(.caption)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.t("common.delete"))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(padding: 10)
    }

    private var reportSection: some View {
        VStack(spacing: 10) {
            SectionHeading(title: L10n.t("subjects.report"))
            HStack(spacing: 10) {
                reportPicker(semester: 1, label: L10n.t("subjects.report1"))
                reportPicker(semester: 2, label: L10n.t("subjects.report2"))
            }
        }
    }

    private func reportPicker(semester: Int, label: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label)
                .font(.caption)
                .foregroundStyle(.secondary)
            Picker(label, selection: Binding(
                get: { store.reportGrade(subjectId: subject.id, semester: semester) },
                set: { store.setReportGrade(subjectId: subject.id, semester: semester, value: $0) }
            )) {
                Text(L10n.t("common.none")).tag("")
                ForEach(Grades.values, id: \.self) { value in
                    Text(Grades.label(value)).tag(value)
                }
            }
            .pickerStyle(.menu)
            .labelsHidden()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(padding: 10)
    }

    private var attendanceSection: some View {
        let summary = store.attendanceSummary(subjectId: subject.id)
        let records = store.state.currentAttendance
            .filter { $0.subjectId == subject.id }
            .sorted { ($0.date, $0.slot ?? -1) > ($1.date, $1.slot ?? -1) }
        return Group {
            if store.state.settings.attendance.enabled {
                VStack(spacing: 8) {
                    SectionHeading(
                        title: L10n.t("subjects.attendance"),
                        trailing: records.isEmpty ? nil : "\(records.count)"
                    )
                    if summary.hasData {
                        HStack(spacing: 12) {
                            statColumn(Formatters.percent(summary.percent), label: L10n.t("subjects.attendance"))
                            statColumn("\(summary.missed)", label: L10n.t("settings.attendanceMissed"))
                            statColumn("\(summary.totalLessons)", label: L10n.t("schedule.hours"))
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .glassCard(padding: 12)
                        if summary.excused > 0 {
                            Text("\(summary.excused) · \(L10n.t("schedule.notCounted"))")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        if summary.planned > 0 {
                            Text("\(summary.planned) \(L10n.t("subjects.planned"))")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                    } else {
                        Text(L10n.t("subjects.attendanceEmpty"))
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    if records.isEmpty {
                        Text(L10n.t("attendance.noRecords"))
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    } else {
                        ForEach(records) { record in
                            attendanceRow(record)
                        }
                    }
                    Button {
                        showAttendanceForm = true
                    } label: {
                        Label(L10n.t("attendance.add"), systemImage: "plus")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                }
            }
        }
    }

    private func attendanceRow(_ record: AttendanceRecord) -> some View {
        HStack(spacing: 8) {
            Button {
                editingAttendance = record
            } label: {
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 6) {
                        Text(attendanceDate(record))
                            .font(.subheadline.weight(.semibold))
                        if record.planned {
                            BadgeLabel(text: L10n.t("subjects.planned"), systemImage: nil, tint: .orange)
                        }
                        Spacer(minLength: 4)
                        BadgeLabel(text: attendanceStatusLabel(record.status), systemImage: nil, tint: attendanceTint(record.status))
                    }
                    HStack(spacing: 6) {
                        Text(record.slot.map { "H\($0)" } ?? "—")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        if !record.note.isEmpty {
                            Text(record.note)
                                .font(.caption)
                                .foregroundStyle(.secondary)
                                .lineLimit(2)
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .buttonStyle(.plain)
            Button(role: .destructive) {
                deletingAttendance = record
            } label: {
                Image(systemName: "trash")
                    .font(.caption)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.t("attendance.delete"))
        }
        .glassCard(padding: 10)
    }

    private func attendanceDate(_ record: AttendanceRecord) -> String {
        Day(iso: record.date).map(ScheduleEngine.formattedDayMonthYear) ?? record.date
    }

    private func attendanceStatusLabel(_ status: AttendanceStatus) -> String {
        switch status {
        case .present: return L10n.t("attendance.present")
        case .absent: return L10n.t("attendance.absent")
        case .late: return L10n.t("attendance.late")
        case .early: return L10n.t("attendance.early")
        }
    }

    private func attendanceTint(_ status: AttendanceStatus) -> Color {
        switch status {
        case .present: return .green
        case .absent: return .red
        case .late, .early: return .orange
        }
    }

    private func statColumn(_ value: String, label: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value)
                .font(.headline.monospacedDigit())
            Text(label)
                .font(.caption2)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var deleteButton: some View {
        Button(role: .destructive) {
            confirmDelete = true
        } label: {
            Label(L10n.t("common.delete"), systemImage: "trash")
                .frame(maxWidth: .infinity)
        }
        .buttonStyle(.bordered)
        .controlSize(.large)
    }
}

struct GradeFormView: View {
    @Environment(\.dismiss) private var dismiss

    let subject: Subject
    let grade: Grade?
    let onSave: (String, Int, Bool, String) -> Void

    @State private var value = "1"
    @State private var weight = 1
    @State private var star = false
    @State private var note = ""

    init(subject: Subject, grade: Grade? = nil, onSave: @escaping (String, Int, Bool, String) -> Void) {
        self.subject = subject
        self.grade = grade
        self.onSave = onSave
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(L10n.t("subjects.value"), selection: $value) {
                        ForEach(Grades.values, id: \.self) { grade in
                            Text(Grades.label(grade)).tag(grade)
                        }
                    }
                    Stepper("\(L10n.t("subjects.weight")): \(weight)", value: $weight, in: 1...10)
                    Toggle(L10n.t("subjects.star"), isOn: $star)
                    TextField(L10n.t("exams.note"), text: $note, axis: .vertical)
                } header: {
                    Text(subject.name)
                }
            }
            .navigationTitle(grade == nil ? L10n.t("subjects.addGrade") : L10n.t("common.edit"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("common.cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("common.save")) {
                        onSave(value, weight, star, note)
                        dismiss()
                    }
                }
            }
            .onAppear {
                guard let grade else { return }
                value = grade.value
                weight = grade.weight
                star = grade.star
                note = grade.note
            }
        }
    }
}
