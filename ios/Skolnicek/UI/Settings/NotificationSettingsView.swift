import SwiftUI
import UserNotifications

/// Připomínky hodin a písemek. Všechno zůstává v zařízení.
struct NotificationSettingsView: View {
    @EnvironmentObject private var store: AppStore

    @State private var denied = false

    private var settings: NotificationSettings { store.state.settings.notifications }

    var body: some View {
        Form {
            Section {
                Toggle(L10n.t("settings.notificationsToggle"), isOn: Binding(
                    get: { settings.enabled },
                    set: { value in
                        if value {
                            requestPermission()
                        } else {
                            apply(enabled: false)
                        }
                    }
                ))
                if settings.enabled {
                    Stepper(
                        L10n.f("settings.lessonLeadValue", settings.lessonLead),
                        value: Binding(
                            get: { settings.lessonLead },
                            set: { apply(enabled: true, lessonLead: $0) }
                        ),
                        in: 0...60,
                        step: 5
                    )
                    Picker(L10n.t("settings.testReminderHour"), selection: Binding(
                        get: { settings.testReminderHour },
                        set: { apply(enabled: true, testReminderHour: $0) }
                    )) {
                        ForEach(6...21, id: \.self) { hour in
                            Text(String(format: "%02d:00", hour)).tag(hour)
                        }
                    }
                }
            } header: {
                Text(L10n.t("settings.notifications"))
            } footer: {
                Text(L10n.t("settings.notificationsText"))
            }

            if denied {
                Section {
                    Text(L10n.t("settings.notificationsDenied"))
                        .foregroundStyle(.secondary)
                }
            }
        }
        .navigationTitle(L10n.t("settings.notifications"))
        .onAppear {
            UNUserNotificationCenter.current().getNotificationSettings { settings in
                Task { @MainActor in
                    denied = settings.authorizationStatus == .denied
                }
            }
        }
    }

    private func apply(enabled: Bool, lessonLead: Int? = nil, testReminderHour: Int? = nil) {
        store.setNotifications(
            enabled: enabled,
            lessonLead: lessonLead ?? settings.lessonLead,
            testReminderHour: testReminderHour ?? settings.testReminderHour
        )
        ReminderScheduler.reschedule(state: store.state)
    }

    private func requestPermission() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
            Task { @MainActor in
                denied = !granted
                apply(enabled: granted)
            }
        }
    }
}
