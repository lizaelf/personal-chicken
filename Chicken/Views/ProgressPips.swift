import SwiftUI

/// The one step indicator in the app: coral capsules, filled for done steps (workout, onboarding) or only for the
/// page in view (`marksCurrentOnly`, for pagers).
struct ProgressPips: View {
    let total: Int
    let filled: Int
    var marksCurrentOnly = false
    var onSelect: ((Int) -> Void)? = nil

    private func isFilled(_ index: Int) -> Bool {
        marksCurrentOnly ? index == filled - 1 : index < filled
    }

    var body: some View {
        HStack(spacing: Theme.Space.sm) {
            ForEach(0..<total, id: \.self) { index in
                Capsule()
                    .fill(isFilled(index) ? Theme.coral : Color.clear)
                    .overlay {
                        Capsule().stroke(Theme.coral, lineWidth: 1)
                    }
                    .frame(maxWidth: .infinity)
                    .frame(height: 8)
                    .padding(.vertical, 12)
                    .contentShape(Rectangle())
                    .onTapGesture {
                        onSelect?(index)
                    }
            }
        }
        .frame(maxWidth: .infinity)
        .fixedSize(horizontal: false, vertical: true)
    }
}
