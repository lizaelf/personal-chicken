import SwiftUI
import UIKit

enum Theme {
    // MARK: Color — keep in sync with `web/index.html` :root

    static let cream = Color("Cream")
    /// #EF6856
    static let coral = Color("Coral")
    static let ink = Color("Ink")
    static let moveLabel = Color("MoveLabel")
    static let charmInk = Color("CharmInk")
    static let buttonCream = Color("ButtonCream")

    /// #FDF6EC
    static let canvas = Color(red: 253 / 255, green: 246 / 255, blue: 236 / 255)
    /// #2C1F1C
    static let fgPrimary = Color(red: 44 / 255, green: 31 / 255, blue: 28 / 255)
    /// #695E57 — 4.5:1 even on its own 20% tint (bgSoft)
    static let fgSecondary = Color(red: 105 / 255, green: 94 / 255, blue: 87 / 255)
    /// #998D85 — 3:1 on canvas, the floor for a de-emphasised but readable label
    static let fgRest = Color(red: 153 / 255, green: 141 / 255, blue: 133 / 255)
    /// #E85C5C
    static let fgAccent = Color(red: 232 / 255, green: 92 / 255, blue: 92 / 255)
    /// #2E8253 — 4.5:1 on surface
    static let fgPositive = Color(red: 46 / 255, green: 130 / 255, blue: 83 / 255)
    /// #3A2A26
    static let fgInverse = Color(red: 58 / 255, green: 42 / 255, blue: 38 / 255)
    /// Solid, not a black overlay: a 40% black read only 2.8:1 on canvas.
    static let fgMuted = fgSecondary
    /// #F0E4D8
    static let bgMuted = Color(red: 240 / 255, green: 228 / 255, blue: 216 / 255)
    static let bgSoft = fgSecondary.opacity(0.2)
    /// Plain day circle in the statistics calendar: lighter than bgSoft so the marked days stand out; its numbers still read 5:1.
    static let calDay = fgSecondary.opacity(0.12)
    /// #FFF8F1
    static let surface = Color(red: 255 / 255, green: 248 / 255, blue: 241 / 255)
    /// #FDF8F1
    static let weightSurface = Color(red: 253 / 255, green: 248 / 255, blue: 241 / 255)
    /// #FFFCFA
    static let tabOn = Color(red: 255 / 255, green: 252 / 255, blue: 250 / 255)
    /// #F6EDE0 at 80%
    static let tabOff = Color(red: 246 / 255, green: 237 / 255, blue: 224 / 255).opacity(0.8)
    /// #F2E6DA
    static let chipFill = Color(red: 242 / 255, green: 230 / 255, blue: 218 / 255)
    /// #E8A09A
    static let borderAccent = Color(red: 232 / 255, green: 160 / 255, blue: 154 / 255)
    static let white = Color.white
    /// Outer stop of the workout-card radial — Figma 100:1252
    static let dunePeach = canvas
    /// #F4EBD5
    static let duneSand = Color(red: 244 / 255, green: 235 / 255, blue: 213 / 255)
    /// #CE7745
    static let duneGlow = Color(red: 206 / 255, green: 119 / 255, blue: 69 / 255)
    /// #F49E6D
    static let duneGlowSoft = Color(red: 244 / 255, green: 158 / 255, blue: 109 / 255)
    /// #FBE2E1
    static let calToday = Color(red: 251 / 255, green: 226 / 255, blue: 225 / 255)

    static let strokeMuted = fgSecondary.opacity(0.2)
    static let strokeFree = fgSecondary.opacity(0.24)
    static let strokeFreeChip = fgSecondary.opacity(0.28)
    static let strokeHairline = fgSecondary.opacity(0.12)
    static let todayRing = fgPrimary.opacity(0.35)
    static let gridWeak = fgPrimary.opacity(0.06)
    static let gridStrong = fgPrimary.opacity(0.12)
    static let chartFill = fgAccent.opacity(0.16)
    static let noteTime = fgSecondary

    enum Space {
        static let xs: CGFloat = 4
        static let sm: CGFloat = 8
        static let md: CGFloat = 12
        static let lg: CGFloat = 16
        static let xl: CGFloat = 24
        static let gutter: CGFloat = 16
        static let cardGap: CGFloat = 8
        static let tabGap: CGFloat = 9
        static let tabTop: CGFloat = 12
        static let tabHeight: CGFloat = 43
        static let homeBar: CGFloat = 34
    }

    enum Size {
        static let countdown: CGFloat = 128
        static let display: CGFloat = 84
        static let pickerMark: CGFloat = 40
        static let picker: CGFloat = 34
        static let charm: CGFloat = 32
        static let stat: CGFloat = 30
        static let streak: CGFloat = 26
        static let title: CGFloat = 24
        static let title2: CGFloat = 22
        static let title3: CGFloat = 20
        static let headline: CGFloat = 17
        static let row: CGFloat = 16
        static let body: CGFloat = 15
        static let callout: CGFloat = 14
        static let chip: CGFloat = 13
        static let caption: CGFloat = 12
        /// Chevrons and other small glyphs inside controls.
        static let iconSm: CGFloat = 14
        /// Every standalone icon: chips, buttons, the streak badge.
        static let iconMd: CGFloat = 20
        /// Arrow that sits inline with callout text, e.g. the weekly weight change.
        static let iconInline: CGFloat = 9
    }

    enum Text {
        // Numbers on their own are set in the heading face.
        static let countdown = Font.heading(size: Size.countdown, relativeTo: .largeTitle)
        static let display = Font.heading(size: Size.display, relativeTo: .largeTitle)
        static let pickerMark = Font.heading(size: Size.pickerMark, relativeTo: .largeTitle)
        static let picker = Font.heading(size: Size.picker, relativeTo: .largeTitle)
        static let charm = Font.text(size: Size.charm, relativeTo: .title)
        static let stat = Font.heading(size: Size.stat, relativeTo: .title)
        static let streak = Font.heading(size: Size.streak, relativeTo: .title)
        // Titles, buttons and numbers are set in Gaegu; Nunito carries the rest.
        static let title = Font.heading(size: Size.title, relativeTo: .title)
        static let title2 = Font.heading(size: Size.title2, relativeTo: .title2)
        static let title3 = Font.heading(size: Size.title3, relativeTo: .title3)
        static let headline = Font.heading(size: Size.headline, relativeTo: .headline)
        static let row = Font.text(size: Size.row, relativeTo: .headline)
        static let body = Font.text(size: Size.body, relativeTo: .body)
        static let callout = Font.text(size: Size.callout, relativeTo: .body)
        static let chip = Font.text(size: Size.chip, relativeTo: .caption)
        static let caption = Font.text(size: Size.caption, relativeTo: .caption)
        static let tab = Font.heading(size: Size.body, relativeTo: .body)
    }

    /// Figma radii: 16 chips/icon, 18 tabs, 20 CTAs, 30 cards.
    enum Radius {
        static let sm: CGFloat = 16
        static let md: CGFloat = 18
        static let lg: CGFloat = 20
        static let xl: CGFloat = 30
    }

    /// Figma `shad`: y 0.96, blur 1.92 / 2.87, spread −0.96 / 0, 10% black.
    enum Shadow {
        static let color = Color.black.opacity(0.07)
        static let y: CGFloat = 0.96
        static let tight: CGFloat = 1.2
        static let loose: CGFloat = 3.6
    }
}

extension View {
    func chickenShadow(_ enabled: Bool = true) -> some View {
        let color = enabled ? Theme.Shadow.color : .clear
        return self
            .shadow(color: color, radius: Theme.Shadow.tight, x: 0, y: Theme.Shadow.y)
            .shadow(color: color, radius: Theme.Shadow.loose, x: 0, y: Theme.Shadow.y)
    }
}

extension Font {
    /// Nunito for words. Its digits are handed to Gaegu, so every number in the app reads in the heading face.
    static func text(size: CGFloat, relativeTo textStyle: Font.TextStyle) -> Font {
        Font(UIFont.textWithHeadingDigits(size: size, textStyle: textStyle.uiTextStyle))
    }

    /// Gaegu (SIL Open Font License) for titles, buttons and numbers. The bundled copy is drawn 35% larger than the original
    /// (units per em 741 instead of 1000), so its capitals stand as tall as Nunito's, also where it fills in digits, and its
    /// letters sit closer together (every advance 56 units, 7.5% of an em, shorter) and its lines carry no extra gap.
    static func heading(size: CGFloat, relativeTo textStyle: Font.TextStyle) -> Font {
        Font(UIFont.headingWithTightSpaces(size: size, textStyle: textStyle.uiTextStyle))
    }
}

extension UIFont {
    static let headingName = "Gaegu-Regular"
    static let textFamily = "Nunito"
    /// Digits and the signs that sit inside a number ("+7.3", "12,480", "1/2", "4:05").
    static let numberCharacters = "0123456789+\u{2212}.,:/%"

    /// Gaegu at a style's `size`, for numbers drawn by UIKit.
    static func headingFont(size: CGFloat) -> UIFont {
        UIFont(name: headingName, size: size) ?? .systemFont(ofSize: size)
    }

    /// Gaegu at `size`, with word spaces, curly quotes and the ellipsis taken from Nunito: Gaegu's space is wide enough
    /// that titles fall apart into separate words, and it draws curly quotes full-width for Korean, leaving a gap in "I’ll". Scales with Dynamic Type like the text style it stands for.
    static func headingWithTightSpaces(size: CGFloat, textStyle: UIFont.TextStyle) -> UIFont {
        let heading = headingFont(size: size)
        let covered = (CTFontCopyCharacterSet(heading as CTFont) as CharacterSet)
            .subtracting(CharacterSet(charactersIn: " \u{2018}\u{2019}\u{201C}\u{201D}\u{2026}"))
        let descriptor = heading.fontDescriptor.addingAttributes([
            .characterSet: covered,
            .cascadeList: [textFont(size: heading.pointSize).fontDescriptor],
        ])
        return UIFontMetrics(forTextStyle: textStyle).scaledFont(for: UIFont(descriptor: descriptor, size: heading.pointSize))
    }

    /// Nunito Regular at `size`.
    static func textFont(size: CGFloat) -> UIFont {
        let descriptor = UIFontDescriptor(fontAttributes: [
            .family: textFamily,
            .traits: [UIFontDescriptor.TraitKey.weight: UIFont.Weight.regular],
        ])
        return UIFont(descriptor: descriptor, size: size)
    }

    /// Nunito, limited to every character but the digits and number signs, which fall through to Gaegu. Scales with Dynamic Type like the text style it stands for.
    static func textWithHeadingDigits(size: CGFloat, textStyle: UIFont.TextStyle) -> UIFont {
        let text = textFont(size: size)
        let covered = (CTFontCopyCharacterSet(text as CTFont) as CharacterSet)
            .subtracting(CharacterSet(charactersIn: Self.numberCharacters))
        let digits = headingFont(size: size).fontDescriptor
        let descriptor = text.fontDescriptor.addingAttributes([
            .characterSet: covered,
            .cascadeList: [digits],
        ])
        return UIFontMetrics(forTextStyle: textStyle).scaledFont(for: UIFont(descriptor: descriptor, size: size))
    }
}

extension Font.TextStyle {
    var uiTextStyle: UIFont.TextStyle {
        switch self {
        case .largeTitle: .largeTitle
        case .title: .title1
        case .title2: .title2
        case .title3: .title3
        case .headline: .headline
        case .subheadline: .subheadline
        case .callout: .callout
        case .footnote: .footnote
        case .caption: .caption1
        case .caption2: .caption2
        default: .body
        }
    }
}
