import Foundation

/// Známky: `x-` má hodnotu `x + 0,5`, hvězdička do průměru nevstupuje, váha je 1–10.
enum Grades {

    static let values: [String] = ["1", "1-", "2", "2-", "3", "3-", "4", "4-", "5"]
    static let weights: [Int] = Array(1...10)

    static func gradeNumber(_ value: String) -> Double {
        let base = Double(value.split(separator: "-").first.map(String.init) ?? "") ?? 0
        return base + (value.hasSuffix("-") ? 0.5 : 0)
    }

    static func weightedAverage(_ grades: [Grade]) -> Double? {
        let counted = grades.filter { !$0.star }
        guard !counted.isEmpty else { return nil }
        let weight = counted.reduce(0) { $0 + $1.weight }
        guard weight > 0 else { return nil }
        let total = counted.reduce(0.0) { $0 + gradeNumber($1.value) * Double($1.weight) }
        return (total / Double(weight) * 100).rounded() / 100
    }

    static func averageOf(_ entries: [(value: String, weight: Int)]) -> Double? {
        guard !entries.isEmpty else { return nil }
        let weight = entries.reduce(0) { $0 + $1.weight }
        guard weight > 0 else { return nil }
        let total = entries.reduce(0.0) { $0 + gradeNumber($1.value) * Double($1.weight) }
        return (total / Double(weight) * 100).rounded() / 100
    }

    static func formatAverage(_ value: Double?) -> String {
        guard let value else { return "—" }
        return Formatters.decimal(value)
    }

    static func label(_ value: String) -> String {
        value.hasSuffix("-") ? "\(value) (\(Formatters.decimal(gradeNumber(value))))" : value
    }
}

enum Formatters {

    static func decimal(_ value: Double) -> String {
        String(format: "%.2f", value).replacingOccurrences(of: ".", with: L10n.decimalSeparator)
    }

    static func percent(_ value: Double) -> String {
        "\(Int(value.rounded())) \(L10n.t("unit.percent"))"
    }
}
