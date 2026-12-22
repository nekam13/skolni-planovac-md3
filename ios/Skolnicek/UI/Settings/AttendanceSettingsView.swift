import SwiftUI

/// Sledování absence: rozsah, limit a rychlé označení dne.
struct AttendanceSettingsView: View {
    @EnvironmentObject private var store: AppStore

    private var summary: AttendanceSummary {
        AttendanceEngine.summary(store.state, subjectId: nil)
    }

    var body: some View {
        Form {
            Section {
                Toggle(L10n.t("settings.attendanceToggle"), isOn: Binding(
                    get: { store.state.settings.attendance.enabled },
                    set: { store.setAttendanceEnabled($0) }
                ))
                if store.state.settings.attendance.enabled {
                    Picker(L10n.t("settings.attendanceScope"), selection: Binding(
                        get: { store.state.settings.attendance.scope },
                        set: { store.setAttendanceScope($0) }
                    )) {
                        Text(L10n.t("period.semester1")).tag(AttendanceScope.semester)
                        Text(L10n.t("settings.schoolYear")).tag(AttendanceScope.schoolYear)
                    }
                    Stepper(
                        L10n.f("settings.attendanceThresholdValue", store.state.settings.attendance.thresholdPercent),
                        value: Binding(
                            get: { store.state.settings.attendance.thresholdPercent },
                            set: { store.setAttendanceThreshold($0) }
                        ),
                        in: 0...50,
                        step: 5
                    )
                }
            } header: {
                Text(L10n.t("settings.attendance"))
            } footer: {
                Text(L10n.t("settings.attendanceText"))
            }

            if store.state.settings.attendance.enabled {
                Section {
                    LabeledContent(L10n.t("settings.attendanceMissed"), value: "\(summary.missed)")
                    if summary.excused > 0 {
                        LabeledContent(
                            L10n.t("schedule.notCounted"),
                            value: "\(summary.excused)"
                        )
                    }
                    LabeledContent(L10n.t("settings.attendanceLate"), value: "\(summary.late)")
                    LabeledContent(L10n.t("settings.attendancePercent"), value: percentLabel)
                    LabeledContent(L10n.t("settings.attendancePlanned"), value: "\(summary.planned)")
                } header: {
                    Text(SchoolPeriods.label(settings: store.state.settings))
                } footer: {
                    Text(L10n.t("settings.attendancePlannedText"))
                }

                Section {
                    Button {
                        store.markDayPresent(.today)
                        store.message = L10n.t("settings.attendanceMarked")
                    } label: {
                        Label(L10n.t("settings.markDayPresent"), systemImage: "checkmark.circle")
                    }
                } footer: {
                    Text(L10n.t("settings.markDayPresentText"))
                }
            }
        }
        .navigationTitle(L10n.t("settings.attendance"))
    }

    private var percentLabel: String {
        let value = String(format: "%.1f", locale: L10n.locale, summary.percent)
        return "\(value) %"
    }
}
