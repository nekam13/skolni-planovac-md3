import SwiftUI

/// Tříkrokový úvod: vzhled a jazyk → země a oblast → docházka.
struct OnboardingView: View {
    @EnvironmentObject private var store: AppStore
    @State private var step = 0

    private let steps = 3

    var body: some View {
        VStack(spacing: 0) {
            TabView(selection: $step) {
                stepView(
                    systemImage: "calendar.badge.clock",
                    title: L10n.t("onboarding.step1"),
                    text: L10n.t("onboarding.step1Text")
                )
                .tag(0)
                languageStep
                    .tag(1)
                attendanceStep
                    .tag(2)
            }
            .tabViewStyle(.page(indexDisplayMode: .always))

            HStack(spacing: 12) {
                Button(L10n.t("onboarding.skip")) {
                    finish()
                }
                .buttonStyle(.bordered)

                Button(step == steps - 1 ? L10n.t("onboarding.start") : L10n.t("onboarding.next")) {
                    if step == steps - 1 {
                        finish()
                    } else {
                        withAnimation { step += 1 }
                    }
                }
                .buttonStyle(.borderedProminent)
                .frame(maxWidth: .infinity)
            }
            .controlSize(.large)
            .padding(20)
        }
        .background(Color(.systemGroupedBackground))
    }

    private func stepView(systemImage: String, title: String, text: String) -> some View {
        VStack(spacing: 16) {
            Spacer()
            Image(systemName: systemImage)
                .font(.system(size: 64, weight: .semibold))
                .foregroundStyle(Color.accentColor)
            Text(L10n.t("onboarding.title"))
                .font(.caption.weight(.semibold))
                .foregroundStyle(.secondary)
                .textCase(.uppercase)
            Text(title)
                .font(.largeTitle.weight(.bold))
                .multilineTextAlignment(.center)
            Text(text)
                .font(.body)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            Spacer()
        }
        .padding(28)
    }

    private var languageStep: some View {
        VStack(spacing: 16) {
            Spacer()
            Text(L10n.t("onboarding.step2"))
                .font(.largeTitle.weight(.bold))
                .multilineTextAlignment(.center)
            Text(L10n.t("onboarding.step2Text"))
                .font(.body)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            Picker(L10n.t("settings.language"), selection: $store.language) {
                ForEach(AppLanguage.allCases) { language in
                    Text(language.label).tag(language)
                }
            }
            .pickerStyle(.segmented)
            Picker(L10n.t("settings.country"), selection: Binding(
                get: { HolidayCatalog.country(store.state.settings.country).id },
                set: { store.setCountry($0) }
            )) {
                ForEach(HolidayCatalog.countries) { country in
                    Text(country.label).tag(country.id)
                }
            }
            .pickerStyle(.menu)
            Spacer()
        }
        .padding(28)
    }

    private var attendanceStep: some View {
        VStack(spacing: 16) {
            Spacer()
            Image(systemName: "person.badge.clock")
                .font(.system(size: 56, weight: .semibold))
                .foregroundStyle(Color.accentColor)
            Text(L10n.t("onboarding.step3"))
                .font(.largeTitle.weight(.bold))
                .multilineTextAlignment(.center)
            Text(L10n.t("onboarding.step3Text"))
                .font(.body)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            Toggle(L10n.t("settings.attendanceToggle"), isOn: Binding(
                get: { store.state.settings.attendance.enabled },
                set: { store.setAttendanceEnabled($0) }
            ))
            .padding(.horizontal, 24)
            Spacer()
        }
        .padding(28)
    }

    private func finish() {
        store.onboardingDone = true
    }
}
