import SwiftUI

/// Four screens on first launch: the promise, the current weight, the goal weight, then which days to train.
/// Skippable; every answer can change later, so nothing here is a one-way door.
struct OnboardingView: View {
    let log: FitnessLog
    let onFinish: () -> Void

    @AppStorage("trainingDays") private var trainingDaysRaw = ""
    @AppStorage("weightUnit") private var weightUnit = "kg"
    /// Kilograms; 0 until a goal is set.
    @AppStorage("goalWeightKg") private var goalWeightKg = 0.0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var page = 0
    @State private var forward = true
    @State private var pickTick = 0
    @State private var weightWhole: Int
    @State private var weightTenth: Int
    @State private var goalWhole: Int
    @State private var goalTenth: Int

    private static let pageCount = 4

    init(log: FitnessLog, onFinish: @escaping () -> Void) {
        self.log = log
        self.onFinish = onFinish
        let unit = UserDefaults.standard.string(forKey: "weightUnit") ?? "kg"
        let parts = WeightWheels.parts(kg: log.latestWeight?.kg ?? FitnessStats.baselineWeightKg, unit: unit)
        _weightWhole = State(initialValue: parts.whole)
        _weightTenth = State(initialValue: parts.tenth)
        let savedGoal = UserDefaults.standard.double(forKey: "goalWeightKg")
        let goal = savedGoal > 0 ? WeightWheels.parts(kg: savedGoal, unit: unit) : parts
        _goalWhole = State(initialValue: goal.whole)
        _goalTenth = State(initialValue: goal.tenth)
    }

    private static let week = ["Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"]
    private var today: String { FitnessLog.weekdayId(for: Date()) }

    private var trainingDays: Set<String> {
        let saved = Set(trainingDaysRaw.split(separator: ",").map(String.init).filter { !$0.isEmpty })
        return (saved.isEmpty ? Set(HomeView.everyOtherTrainingDays(from: today)) : saved).union([today])
    }

    var body: some View {
        VStack(spacing: 0) {
            topBar
            ZStack {
                switch page {
                case 0: howItWorks.transition(pageTransition)
                case 1: pickWeight.transition(pageTransition)
                case 2: pickGoal.transition(pageTransition)
                default: pickDays.transition(pageTransition)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            ChickenPrimaryButton(title: buttonTitle) {
                switch page {
                case 0:
                    go(to: 1)
                case 1:
                    log.logWeight(WeightWheels.kg(whole: weightWhole, tenth: weightTenth, unit: weightUnit))
                    if goalWeightKg == 0 {
                        // Until a goal is chosen, it starts from the weight just entered.
                        goalWhole = weightWhole
                        goalTenth = weightTenth
                    }
                    go(to: 2)
                case 2:
                    goalWeightKg = WeightWheels.kg(whole: goalWhole, tenth: goalTenth, unit: weightUnit)
                    go(to: 3)
                default:
                    saveDays()
                    onFinish()
                }
            }
            .padding(.horizontal, Theme.Space.gutter)
            .padding(.bottom, Theme.Space.lg)
        }
        .frame(maxWidth: 480)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .sensoryFeedback(.selection, trigger: page)
        .sensoryFeedback(.selection, trigger: pickTick)
    }

    // MARK: Top bar: back (second screen), progress, skip (first screen)

    private var topBar: some View {
        HStack(spacing: 12) {
            ZStack {
                if page > 0 {
                    ChickenBackButton { go(to: page - 1) }
                }
            }
            .frame(width: 44, height: 44)

            HStack(spacing: 8) {
                ForEach(0..<Self.pageCount, id: \.self) { index in
                    Capsule()
                        .fill(index <= page ? Theme.coral : Color.clear)
                        .overlay { Capsule().stroke(Theme.coral, lineWidth: 1) }
                        .frame(width: 32, height: 8)
                }
            }
            .frame(maxWidth: .infinity)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Step \(page + 1) of \(Self.pageCount)")

            ZStack {
                if page == 0 {
                    Button("Skip") {
                        onFinish()
                    }
                    .font(Theme.Text.headline)
                    .foregroundStyle(Theme.fgSecondary)
                    .frame(minWidth: 44, minHeight: 44)
                    .buttonStyle(.plain)
                }
            }
            .frame(width: 56, height: 44, alignment: .trailing)
        }
        .padding(.horizontal, Theme.Space.gutter)
        .padding(.top, 4)
    }

    // MARK: Shared page layout

    /// The visible chicken is the same height on every screen, standing on the same line, so the art does not jump
    /// as the pages change. Each source image has its own transparent margin; the fractions below are the share of
    /// the image's height (and, for the animation, the horizontal centre) the chicken itself takes up.
    private static let heroBox: CGFloat = 240
    private static let chickenHeight: CGFloat = 224

    private func page<Hero: View, Control: View>(
        eyebrow: String? = nil,
        title: String,
        subtitle: String? = nil,
        @ViewBuilder hero: () -> Hero,
        @ViewBuilder control: () -> Control
    ) -> some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 0) {
                hero()
                    .frame(maxWidth: .infinity, minHeight: Self.heroBox, maxHeight: Self.heroBox, alignment: .bottom)
                    .accessibilityHidden(true)

                VStack(spacing: Theme.Space.sm) {
                    if let eyebrow {
                        Text(eyebrow)
                            .font(Theme.Text.title3)
                            .foregroundStyle(Theme.fgAccent)
                    }
                    Text(title)
                        .font(Theme.Text.picker)
                        .foregroundStyle(Theme.fgPrimary)
                        .accessibilityAddTraits(.isHeader)
                    if let subtitle {
                        Text(subtitle)
                            .font(Theme.Text.body)
                            .foregroundStyle(Theme.fgSecondary)
                    }
                }
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity)
                .padding(.top, 28)

                control()
                    .frame(maxWidth: .infinity)
                    .padding(.top, 24)
            }
            .padding(.horizontal, Theme.Space.gutter)
            .padding(.top, Theme.Space.lg)
            .padding(.bottom, Theme.Space.lg)
        }
    }

    /// `chickenShare` is the chicken's share of the image height; `belowFeet` the empty share under its feet, which
    /// is pushed below the line so every chicken stands at the same spot.
    private func still(_ name: String, chickenShare: CGFloat, belowFeet: CGFloat) -> some View {
        let height = Self.chickenHeight / chickenShare
        return Image(name)
            .resizable()
            .scaledToFit()
            .frame(height: height)
            .offset(y: height * belowFeet)
    }

    // MARK: Screen 1: the promise

    private var howItWorks: some View {
        page(eyebrow: "Hi, I’m Coco!", title: "Short workouts\nat home", subtitle: "With minimum equipment.") {
            // The animation's chicken fills 96% of its frame's height and sits right of centre (64% across).
            let height = Self.chickenHeight / 0.96
            ChickenMediaView(media: .video("SequenceAbs"), isPlaying: !reduceMotion)
                .frame(width: height * 935 / 1071, height: height)
                .offset(x: -height * 935 / 1071 * 0.14, y: height * 0.019)
        } control: {
            EmptyView()
        }
    }

    // MARK: Screen 2: current weight

    private var pickWeight: some View {
        page(title: "Your current weight", subtitle: "Your starting point. Only you see it.") {
            still("ChickenOverheadPress", chickenShare: 0.91, belowFeet: 0.066)
        } control: {
            WeightWheels(unit: weightUnit, whole: $weightWhole, tenth: $weightTenth)
        }
    }

    // MARK: Screen 3: goal weight

    private var pickGoal: some View {
        page(title: "Your goal weight", subtitle: "Where we’re heading together.") {
            still("ChickenShoulderPress", chickenShare: 0.873, belowFeet: 0.009)
        } control: {
            WeightWheels(unit: weightUnit, whole: $goalWhole, tenth: $goalTenth)
        }
    }

    // MARK: Screen 4: which days to train

    private var pickDays: some View {
        page(title: "When do we train?") {
            still("ChickenWingStretch", chickenShare: 0.87, belowFeet: 0.073)
        } control: {
            ChickenDayChipRow(
                items: Self.week,
                title: { $0 },
                isSelected: { trainingDays.contains($0) },
                action: toggle
            )
            .padding(.top, 8)
        }
    }

    // MARK: Behaviour

    private func toggle(_ id: String) {
        guard id != today else { return }
        var days = trainingDays
        if days.contains(id) { days.remove(id) } else { days.insert(id) }
        trainingDaysRaw = Self.week.filter { days.contains($0) }.joined(separator: ",")
        pickTick += 1
    }

    /// Keeps the shown days, including the defaults when nothing was changed.
    private func saveDays() {
        trainingDaysRaw = Self.week.filter { trainingDays.contains($0) }.joined(separator: ",")
    }

    private var buttonTitle: String {
        switch page {
        case 0: return "Let’s start"
        case 1, 2: return "Next"
        default: return "Let’s worko-ko!"
        }
    }

    private func go(to target: Int) {
        forward = target > page
        if reduceMotion {
            page = target
        } else {
            withAnimation(.frameByFrame(.easeInOut(duration: 0.35))) { page = target }
        }
    }

    /// Pages slide sideways in the direction of travel; with Reduce Motion they only fade.
    private var pageTransition: AnyTransition {
        guard !reduceMotion else { return .opacity }
        return .asymmetric(
            insertion: .move(edge: forward ? .trailing : .leading).combined(with: .opacity),
            removal: .move(edge: forward ? .leading : .trailing).combined(with: .opacity)
        )
    }
}

#Preview {
    OnboardingView(log: FitnessLog(), onFinish: {})
        .background { PaperBackground() }
}
