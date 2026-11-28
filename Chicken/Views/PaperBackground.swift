import SwiftUI

struct PaperBackground: View {
    var body: some View {
        ZStack {
            Theme.canvas
            Image("PaperTexture")
                .resizable()
                .scaledToFill()
                .blendMode(.multiply)
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
    }
}

/// Full-screen paper whose grain redraws frame by frame (see `BoilingPaperTexture`).
struct BoilingPaperBackground: View {
    var body: some View {
        ZStack {
            Theme.canvas
            BoilingPaperTexture()
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
    }
}

/// Full-screen paper fill, matching Figma screen backgrounds.
struct PaperOverlay: View {
    var body: some View {
        PaperBackground()
    }
}
