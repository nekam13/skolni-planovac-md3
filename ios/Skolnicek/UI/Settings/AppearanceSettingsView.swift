import SwiftUI

/// Vzhled, jazyk a řazení předmětů.
struct AppearanceSettingsView: View {
    @EnvironmentObject private var store: AppStore

    var body: some View {
        Form {
            Section {
                Picker(L10n.t("settings.theme"), selection: $store.theme) {
                    ForEach(ThemeChoice.allCases) { choice in
                        Text(choice.label).tag(choice)
                    }
                }
                Picker(L10n.t("settings.language"), selection: $store.language) {
                    ForEach(AppLanguage.allCases) { language in
                        Text(language.label).tag(language)
                    }
                }
            } header: {
                Text(L10n.t("settings.appearance"))
            } footer: {
                Text(L10n.t("settings.languageText"))
            }

            Section {
                Picker(L10n.t("settings.subjectSort"), selection: $store.subjectSort) {
                    ForEach(SubjectSortChoice.allCases) { choice in
                        Text(choice.label).tag(choice)
                    }
                }
            } header: {
                Text(L10n.t("settings.subjectSort"))
            }

            Section {
                LabeledContent(L10n.t("settings.glass"), value: glassLabel)
                Text(L10n.t("settings.glassText"))
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } header: {
                Text(L10n.t("settings.glass"))
            }
        }
        .navigationTitle(L10n.t("settings.appearance"))
    }

    private var glassLabel: String {
        if #available(iOS 26.0, *) {
            return L10n.t("common.done")
        }
        return L10n.t("settings.theme.system")
    }
}
