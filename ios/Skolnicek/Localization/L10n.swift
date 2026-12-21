import Foundation

enum AppLanguage: String, CaseIterable, Identifiable {
    case cs
    case en

    var id: String { rawValue }

    /// Kód pro `Locale`, např. `cs_CZ`.
    var localeIdentifier: String { self == .cs ? "cs_CZ" : "en_US" }

    var label: String {
        switch self {
        case .cs: return "Čeština"
        case .en: return "English"
        }
    }

    static func fromDevice() -> AppLanguage {
        let preferred = Locale.preferredLanguages.first?.lowercased() ?? "cs"
        return preferred.hasPrefix("cs") || preferred.hasPrefix("sk") ? .cs : .en
    }
}

/// Jednoduchý katalog textů. Chybějící klíč se nikdy neprojeví pádem – použije
/// se český text a nakonec samotný klíč. Jazyk se přepíná v nastavení.
enum L10n {

    static var language: AppLanguage = .cs

    static var decimalSeparator: String { language == .cs ? "," : "." }

    static var locale: Locale { Locale(identifier: language.localeIdentifier) }

    static func t(_ key: String) -> String {
        if let value = catalog[key], !value.isEmpty { return value }
        if let fallback = CsStrings.values[key], !fallback.isEmpty { return fallback }
        return key
    }

    static func f(_ key: String, _ arguments: CVarArg...) -> String {
        String(format: t(key), locale: locale, arguments: arguments)
    }

    /// Texty v množném čísle jsou v katalogu jako `one|few|many`.
    static func plural(_ key: String, _ count: Int) -> String {
        let forms = t(key).split(separator: "|", omittingEmptySubsequences: false).map(String.init)
        guard forms.count == 3 else { return t(key) }
        if language == .en {
            return count == 1 ? forms[0] : forms[2]
        }
        switch count {
        case 1: return forms[0]
        case 2...4: return forms[1]
        default: return forms[2]
        }
    }

    private static var catalog: [String: String] {
        switch language {
        case .cs: return CsStrings.values
        case .en: return EnStrings.values
        }
    }
}
