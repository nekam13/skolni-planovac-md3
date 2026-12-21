import SwiftUI

/// Vzhledové prvky. Na iOS 26 používá aplikace systémové Liquid Glass,
/// na starších systémech stejný tvar kreslí průsvitným materiálem.
enum SkTheme {

    static let corner: CGFloat = 24
    static let smallCorner: CGFloat = 16

    static func subjectColor(_ name: String) -> Color {
        Color(
            hue: Double(SubjectPalette.hue(name)) / 360,
            saturation: SubjectPalette.saturation(name),
            brightness: 0.62
        )
    }

    static func subjectSoft(_ name: String) -> Color {
        Color(
            hue: Double(SubjectPalette.hue(name)) / 360,
            saturation: 0.28,
            brightness: 0.94
        )
    }

    static var heroGradient: LinearGradient {
        LinearGradient(
            colors: [Color.accentColor.opacity(0.30), Color.accentColor.opacity(0.06)],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
    }

    static var cardShape: RoundedRectangle {
        RoundedRectangle(cornerRadius: corner, style: .continuous)
    }

    static var smallShape: RoundedRectangle {
        RoundedRectangle(cornerRadius: smallCorner, style: .continuous)
    }
}

/// Karta s tonální plochou, na iOS 26 se sklem.
struct GlassCardModifier: ViewModifier {
    var tint: Color?
    var padding: CGFloat = 16

    func body(content: Content) -> some View {
        content
            .padding(padding)
            .background {
                SkTheme.cardShape
                    .fill(tint ?? Color(.secondarySystemGroupedBackground).opacity(0.72))
            }
            .glassOverlay(shape: SkTheme.cardShape)
    }
}

private struct GlassOverlayModifier<S: Shape>: ViewModifier {
    let shape: S

    func body(content: Content) -> some View {
        #if compiler(>=6.2)
        if #available(iOS 26.0, *) {
            content.glassEffect(.regular, in: shape)
        } else {
            content.overlay { shape.strokeBorder(Color.white.opacity(0.14), lineWidth: 0.7) }
        }
        #else
        content.overlay { shape.strokeBorder(Color.white.opacity(0.14), lineWidth: 0.7) }
        #endif
    }
}

extension View {
    func glassCard(tint: Color? = nil, padding: CGFloat = 16) -> some View {
        modifier(GlassCardModifier(tint: tint, padding: padding))
    }

    func glassOverlay<S: Shape>(shape: S) -> some View {
        modifier(GlassOverlayModifier(shape: shape))
    }
}

/// Malý štítek s ikonou, používaný u hodin, písemek a úkolů.
struct BadgeLabel: View {
    let text: String
    let systemImage: String?
    var tint: Color = .accentColor

    var body: some View {
        HStack(spacing: 4) {
            if let systemImage {
                Image(systemName: systemImage)
                    .font(.caption2.weight(.semibold))
            }
            Text(text)
                .font(.caption.weight(.semibold))
                .lineLimit(1)
        }
        .foregroundStyle(tint)
        .padding(.horizontal, 8)
        .padding(.vertical, 4)
        .background(tint.opacity(0.14), in: Capsule())
    }
}

/// Velký nadpis obrazovky s gradientem.
struct PageHeader: View {
    let title: String
    let eyebrow: String
    var subtitle: String?
    var trailing: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(eyebrow.uppercased())
                .font(.caption.weight(.semibold))
                .foregroundStyle(.secondary)
                .tracking(0.8)
            HStack(alignment: .firstTextBaseline) {
                Text(title)
                    .font(.largeTitle.weight(.bold))
                Spacer(minLength: 8)
                if let trailing {
                    Text(trailing)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.secondary)
                }
            }
            if let subtitle {
                Text(subtitle)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
        .background(SkTheme.heroGradient)
        .clipShape(SkTheme.cardShape)
    }
}

struct SectionHeading: View {
    let title: String
    var trailing: String?

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
                .font(.headline)
            Spacer(minLength: 8)
            if let trailing {
                Text(trailing)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.top, 6)
    }
}

struct EmptyCard: View {
    let systemImage: String
    let title: String
    let text: String

    var body: some View {
        VStack(spacing: 8) {
            Image(systemName: systemImage)
                .font(.title2)
                .foregroundStyle(.secondary)
            Text(title)
                .font(.headline)
            Text(text)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .glassCard()
    }
}

/// Volba ze seznamu hodnot jako řada čipů.
struct ChipPicker<Value: Hashable>: View {
    let values: [Value]
    let selection: Value
    let label: (Value) -> String
    let onSelect: (Value) -> Void

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(values, id: \.self) { value in
                    Button {
                        onSelect(value)
                    } label: {
                        Text(label(value))
                            .font(.subheadline.weight(.semibold))
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(
                                value == selection
                                    ? AnyShapeStyle(Color.accentColor.opacity(0.22))
                                    : AnyShapeStyle(Color(.tertiarySystemFill)),
                                in: Capsule()
                            )
                            .foregroundStyle(value == selection ? Color.accentColor : Color.primary)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.vertical, 2)
        }
    }
}
