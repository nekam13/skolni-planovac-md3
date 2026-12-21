import SwiftUI

/// Rozcestník aplikace: úvodní průvodce při prvním spuštění a čtyři hlavní obrazovky.
struct RootView: View {
    @EnvironmentObject private var store: AppStore

    var body: some View {
        Group {
            if store.onboardingDone {
                mainTabs
            } else {
                OnboardingView()
            }
        }
    }

    private var mainTabs: some View {
        TabView {
            ScheduleView()
                .tabItem {
                    Label(L10n.t("tab.schedule"), systemImage: "calendar")
                }
            ExamsView()
                .tabItem {
                    Label(L10n.t("tab.exams"), systemImage: "doc.text")
                }
            SubjectsView()
                .tabItem {
                    Label(L10n.t("tab.subjects"), systemImage: "book.closed")
                }
            SettingsView()
                .tabItem {
                    Label(L10n.t("tab.settings"), systemImage: "gearshape")
                }
        }
        .overlay(alignment: .bottom) {
            if let message = store.message {
                Text(message)
                    .font(.footnote.weight(.medium))
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .background(.thinMaterial, in: Capsule())
                    .padding(.bottom, 64)
                    .transition(.opacity)
                    .onTapGesture { store.message = nil }
            }
        }
    }
}
