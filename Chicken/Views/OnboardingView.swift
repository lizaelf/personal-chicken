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
        // A logged weight shows as it is; with none yet, a round starting number (tenths at 0) to scroll from.
        let parts: (whole: Int, tenth: Int) = log.latestWeight.map { WeightWheels.parts(kg: $0.kg, unit: unit) }
            ?? (WeightWheels.parts(kg: FitnessStats.baselineWeightKg, unit: unit).whole, 0)
        _weightWhole = State(initialValue: parts.whole)
        _weightTenth = State(initialValue: parts.tenth)
        let savedGoal = UserDefaults.standard.double(forKey: "goalWeightKg")
        let goal = savedGoal > 0 ? WeightWheels.parts(kg: savedGoal, unit: unit) : parts
        _goalWhole = State(initialValue: goal.whole)
        _goalTenth = State(initialValue: goal.tenth)
    }

    private static let week = ["Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"]
    private static let spokenDays = [
        "Mo": "Monday", "Tu": "Tuesday", "We": "Wednesday", "Th": "Thursday",
        "Fr": "Friday", "Sa": "Saturday", "Su": "Sunday",
    ]
    private var today: String { FitnessLog.weekdayId(for: Date()) }

    private var trainingDays: Set<String> {
        let saved = Set(trainingDaysRaw.split(separator: ",").map(String.init).filter { !$0.isEmpty })
        return saved.isEmpty ? Set(HomeView.everyOtherTrainingDays(from: today)) : saved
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
                    // The page counter stops here, so the finish is felt directly rather than through `.sensoryFeedback`.
                    UINotificationFeedbackGenerator().notificationOccurred(.success)
                    saveDays()
                    onFinish()
                }
            }
            // Keeps the last wheel row clear of the button on shorter phones.
            .padding(.top, Self.buttonGap)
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

            ProgressPips(total: Self.pageCount, filled: page + 1)
                .frame(width: 168)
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

    /// 4 pt above the 44 pt row of back, progress and skip.
    static let topBarHeight: CGFloat = 48
    /// Space from the welcome title down to the bottom of the screen: the title's own gap, the gap above the button,
    /// the button and the gap under it. The splash uses it to set its greeting where this screen does.
    static let welcomeTitleBottom: CGFloat = welcomeTitleGap + buttonGap + 56 + Theme.Space.lg
    static let welcomeTitleGap: CGFloat = Theme.Space.xl + Theme.Space.sm
    static let buttonGap: CGFloat = Theme.Space.lg + Theme.Space.lg

    // MARK: Shared page layout

    /// The visible chicken is the same height on every screen, standing on the same line, so the art does not jump
    /// as the pages change. Each source image has its own transparent margin; the fractions below are the share of
    /// the image's height (and, for the animation, the horizontal centre) the chicken itself takes up.
    private static let heroBox: CGFloat = 280
    private static let chickenHeight: CGFloat = 264
    /// Extra room above and below the weight drums; none now that the drums are 264 pt, so the whole wheel fits above the button.
    private static let drumBreathing: CGFloat = 0
    /// The weight-step chicken's share of the steps 2–3 artboard, eased ~12% so the wide dumbbell poses don't loom.
    private static let pairedArtShare: CGFloat = 0.873 / 0.88
    /// The first screen has no control under its title, so its chicken stands larger.

    private func page<Hero: View, Control: View>(
        eyebrow: String? = nil,
        title: Text,
        heroBox: CGFloat = Self.heroBox,
        @ViewBuilder hero: () -> Hero,
        @ViewBuilder control: () -> Control
    ) -> some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 0) {
                hero()
                    .frame(maxWidth: .infinity, minHeight: heroBox, maxHeight: heroBox, alignment: .bottom)
                    .accessibilityHidden(true)

                titleBlock(eyebrow: eyebrow, title: title)
                    .padding(.top, 12)

                control()
                    .frame(maxWidth: .infinity)
                    .padding(.top, Theme.Space.lg)
            }
            .padding(.horizontal, Theme.Space.gutter)
            .padding(.top, Theme.Space.xs)
            .padding(.bottom, Theme.Space.lg)
        }
    }

    private func titleBlock(eyebrow: String?, title: Text, lines: [String]? = nil) -> some View {
        VStack(spacing: Theme.Space.sm) {
            if let eyebrow {
                Text(eyebrow)
                    .font(Theme.Text.title3)
                    .foregroundStyle(Theme.coral)
            }
            Group {
                if let lines {
                    // The welcome title stands a size above the other steps' titles.
                    VStack(spacing: -4) {
                        ForEach(lines, id: \.self) { Text($0) }
                    }
                    .font(Theme.Text.hero)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(title)
                } else {
                    title
                }
            }
            .font(Theme.Text.picker)
            .foregroundStyle(Theme.fgPrimary)
            .accessibilityAddTraits(.isHeader)
        }
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity)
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

    /// The chicken stands where it does on every step; the greeting sits low, just above the button.
    private var howItWorks: some View {
        VStack(spacing: 0) {
            WelcomeChicken(isPlaying: !reduceMotion)

            Spacer(minLength: Theme.Space.lg)
            titleBlock(
                eyebrow: "Hi, I’m Coco!",
                // SwiftUI ignores negative line spacing, so the two lines are stacked to sit closer than Gaegu's own leading.
                title: Text("Short workouts\nat home"),
                lines: ["Short workouts", "at home"]
            )
                .padding(.bottom, Self.welcomeTitleGap)
        }
        .padding(.horizontal, Theme.Space.gutter)
        // Lower than the other steps' heroes, so the chicken stands closer to its greeting.
        .padding(.top, WelcomeChicken.topInset - Self.topBarHeight)
    }

    // MARK: Screen 2: current weight

    private var pickWeight: some View {
        page(title: Text("Your current weight")) {
            // Steps 2 and 3 share one artboard (1280×1014), so the same frame keeps the two chickens at one scale.
            still("OnboardingWeight", chickenShare: Self.pairedArtShare, belowFeet: 0.009)
        } control: {
            WeightWheels(unit: weightUnit, whole: $weightWhole, tenth: $weightTenth, onUnitChange: switchUnit)
                .padding(.vertical, Self.drumBreathing)
        }
    }

    /// kg or lb, chosen once here (the third drum) and kept for the whole app; the number keeps the same weight.
    private func switchUnit(to unit: String) {
        guard unit != weightUnit else { return }
        let weightKg = WeightWheels.kg(whole: weightWhole, tenth: weightTenth, unit: weightUnit)
        let goalKg = WeightWheels.kg(whole: goalWhole, tenth: goalTenth, unit: weightUnit)
        weightUnit = unit
        (weightWhole, weightTenth) = WeightWheels.parts(kg: weightKg, unit: unit)
        (goalWhole, goalTenth) = WeightWheels.parts(kg: goalKg, unit: unit)
    }

    // MARK: Screen 3: goal weight

    private var pickGoal: some View {
        page(title: Text("Your \(Text("goal").foregroundStyle(Theme.coral)) weight")) {
            still("OnboardingGoal", chickenShare: Self.pairedArtShare, belowFeet: 0.009)
        } control: {
            WeightWheels(unit: weightUnit, whole: $goalWhole, tenth: $goalTenth)
                .padding(.vertical, Self.drumBreathing)
        }
    }

    // MARK: Screen 4: which days to train

    private var pickDays: some View {
        page(title: Text("When do we train?")) {
            // Same size as the steps before it (~12% under the shared height).
            still("OnboardingDays", chickenShare: 0.779 / 0.88, belowFeet: 0.108)
        } control: {
            ChickenDayChipRow(
                items: Self.week,
                title: { $0 },
                isSelected: { trainingDays.contains($0) },
                spokenTitle: { id in
                    let name = Self.spokenDays[id] ?? id
                    return id == today ? "\(name), today" : name
                },
                action: toggle
            )
            .padding(.top, 8)
        }
    }

    // MARK: Behaviour

    private func toggle(_ id: String) {
        // Any day can be switched off, today included, as long as one workout day is left.
        var days = trainingDays
        if days.contains(id) {
            guard days.count > 1 else { return }
            days.remove(id)
        } else {
            days.insert(id)
        }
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

/// The chicken of the first onboarding screen. The splash draws the same view at the same spot, so the launch hands
/// over to onboarding without the chicken moving.
struct WelcomeChicken: View {
    var isPlaying = true

    static let height: CGFloat = 336
    /// From the top of the safe area to the top of the chicken's frame: the onboarding top bar plus the screen's own gap.
    static let topInset: CGFloat = OnboardingView.topBarHeight + Theme.Space.lg + 48

    var body: some View {
        // The animation's chicken fills 96% of its frame's height and sits right of centre (64% across).
        let height = Self.height / 0.96
        ChickenMediaView(media: .video("SequenceAbs"), isPlaying: isPlaying)
            .frame(width: height * 935 / 1071, height: height)
            .offset(x: -height * 935 / 1071 * 0.14, y: height * 0.019)
            .frame(maxWidth: .infinity, minHeight: Self.height + 16, maxHeight: Self.height + 16, alignment: .bottom)
            .accessibilityHidden(true)
    }
}
