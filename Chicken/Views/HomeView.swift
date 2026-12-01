import Combine
import SwiftUI
import UIKit
import UserNotifications

struct HomeView: View {
    let session: WorkoutSession
    let log: FitnessLog
    @State private var selectedTab: HomeTab = .home
    @State private var selectedDay = Self.todayKey()
    /// Card pager position is derived from `selectedDay`. Swipes move exactly one day.
    @State private var cardDrag: CGFloat = 0
    @State private var loadedForwardOffset = 16
    @State private var dayStripFrames: [DayStripFrame] = []
    @State private var dayStripOffset: CGFloat = 0
    @State private var dayStripCenter: CGFloat = 0
    @State private var showDayMonth = false
    @State private var settledDayTitle: String?
    @State private var suppressWorkoutStart = false
    @State private var showingSettings = false
    @State private var showingNotifications = false
    @State private var unreadNoteIDs: Set<String> = []
    @AppStorage("weightUnit") private var weightUnit = "kg"
    /// Kilograms; 0 when no goal is set.
    @AppStorage("goalWeightKg") private var goalWeightKg = 0.0
    @AppStorage(ScrollHaptics.storageKey) private var scrollHapticsEnabled = true
    @State private var showingWeightSheet = false
    /// A morning nudge on each workout day.
    @AppStorage("notificationsEnabled") private var remindersEnabled = false
    /// The weight sheet sets the goal instead of logging a weigh-in (opened from Settings).
    @State private var editingGoal = false
    /// After a weigh-in, when a goal is set: how far along the way to it.
    @State private var showingProgressSheet = false
    @AppStorage("trainingDays") private var trainingDaysRaw = ""
    @State private var notes: [AppNote] = []
    @State private var scrollToStatsStreak = false
    @State private var trainingDayTick = 0
    @State private var noteReadTick = 0
    @State private var workoutCardID: String? = ExtraWorkout.all.first?.id
    @State private var workoutCardTick = 0
    @State private var loggedWeightKg: Double?

    /// Settings → "Test data": fills the app with made-up weights, workouts and calories to look at the design.
    /// Off by default, so everything shown is the user's own.
    @AppStorage(SampleData.storageKey) private var showSampleData = false
    private var usesSampleWeight: Bool { showSampleData }
    /// A real weigh-in exists (or test data stands in for one).
    private var hasWeight: Bool { showSampleData || loggedWeightKg != nil || log.latestWeight != nil }
    private var currentWeightKg: Double {
        if showSampleData { return FitnessStats.baselineWeightKg }
        return loggedWeightKg ?? log.latestWeight?.kg ?? 0
    }
    private var streakCount: Int {
        if showSampleData { return SampleData.streak }
        // Today always counts as a streak day, so the very first launch already shows 1.
        let todayLogged = log.workoutDays.contains(FitnessLog.key(for: Date()))
        return log.streak(trainingDays: trainingDays) + (todayLogged ? 0 : 1)
    }
    private var streakLabel: String { streakCount == 1 ? "day streak" : "days streak" }
    /// The block after the weight on Home: the change since the previous weigh-in, or with only one weigh-in, how far
    /// the goal still is (signed, so the arrow points the way to go).
    private var homeWeightDelta: (kg: Double, caption: String, toGoal: Bool)? {
        if showSampleData, let change = shownWeeklyChange { return (change, "vs last week", false) }
        let recent = log.weights.suffix(2)
        if recent.count == 2, let previous = recent.first, let latest = recent.last {
            return (latest.kg - previous.kg, "vs last weigh-in", false)
        }
        guard goalWeightKg > 0, let only = log.weights.last,
              abs(displayWeight(goalWeightKg) - displayWeight(only.kg)) >= 0.05 else { return nil }
        return (goalWeightKg - only.kg, "to goal", true)
    }

    private var shownWeeklyChange: Double? {
        if showSampleData { return currentWeightKg - FitnessStats.baselineLastWeekKg }
        // Since the previous weigh-in, as Home shows it.
        let recent = log.weights.suffix(2)
        guard recent.count == 2, let previous = recent.first, let latest = recent.last else { return nil }
        return latest.kg - previous.kg
    }

    var body: some View {
        GeometryReader { geo in
            let cardWidth = geo.size.width - 32

            VStack(spacing: 0) {
                if showingSettings {
                    settingsContent
                } else if showingNotifications {
                    notificationsContent
                } else {
                    Group {
                        switch selectedTab {
                        case .home:
                            VStack(alignment: .leading, spacing: Theme.Space.lg) {
                                weeklyPlan
                                VStack(alignment: .leading, spacing: Theme.Space.cardGap) {
                                    dayPager(cardWidth: cardWidth)
                                    weightCard
                                }
                            }
                            // Same gap below the weight card as between the cards above it.
                            .padding(.bottom, Theme.Space.cardGap)
                        case .workouts:
                            workoutsContent(cardWidth: cardWidth)
                        case .statistics:
                            statisticsContent
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                    .padding(.top, 4)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if !showingSettings && !showingNotifications {
                ChickenTabBar(selected: $selectedTab)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .onAppear {
            seedTrainingDaysIfNeeded()
            if loggedWeightKg == nil {
                loggedWeightKg = log.latestWeight?.kg
            }
        }
        .overlay(alignment: .bottom) {
            ZStack(alignment: .bottom) {
                if showingWeightSheet {
                    Theme.scrim
                        .ignoresSafeArea()
                        .onTapGesture {
                            showingWeightSheet = false
                            editingGoal = false
                        }
                        .transition(.opacity)

                    WeightLogSheet(
                        initialKg: editingGoal ? (goalWeightKg > 0 ? goalWeightKg : startingWeightKg) : (pastWeightKg ?? startingWeightKg),
                        unit: weightUnit,
                        title: editingGoal ? "Your goal weight" : "Your current weight",
                        actionTitle: editingGoal ? "Save goal" : "Log weight",
                        onLog: { kg in
                            if editingGoal {
                                goalWeightKg = (kg * 10).rounded() / 10
                                return
                            }
                            if selectedHomeDay?.isPast == true, let date = FitnessLog.date(from: selectedDay) {
                                log.logWeight(kg, on: date)
                            } else {
                                log.logWeight(kg)
                                loggedWeightKg = kg
                            }
                            if goalWeightKg > 0 { showingProgressSheet = true }
                        },
                        onClose: {
                            showingWeightSheet = false
                            editingGoal = false
                        }
                    )
                    .id(editingGoal)
                    .transition(.move(edge: .bottom))
                }

                if showingProgressSheet {
                    Theme.scrim
                        .ignoresSafeArea()
                        .onTapGesture { showingProgressSheet = false }
                        .transition(.opacity)

                    WeightProgressSheet(
                        values: recentWeightValues,
                        positions: log.recentWeights().isEmpty ? nil : FitnessStats.datePositions(log.recentWeights().map(\.day)),
                        currentKg: log.latestWeight?.kg ?? currentWeightKg,
                        goalKg: goalWeightKg,
                        unit: weightUnit,
                        startLabel: recentWeightStartLabel,
                        onClose: { showingProgressSheet = false }
                    )
                    .transition(.move(edge: .bottom))
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
            .animation(.frameByFrame(.spring(duration: 0.4, bounce: 0)), value: showingWeightSheet)
            .animation(.frameByFrame(.spring(duration: 0.4, bounce: 0)), value: showingProgressSheet)
        }
        .onReceive(NotificationCenter.default.publisher(for: .NSCalendarDayChanged).receive(on: RunLoop.main)) { _ in
            // Past midnight the old "today" became yesterday; follow the calendar to the new day.
            selectedDay = Self.todayKey()
        }
        .sensoryFeedback(.selection, trigger: selectedTab)
        .sensoryFeedback(.selection, trigger: selectedDay)
        .sensoryFeedback(.selection, trigger: weightUnit)
        .sensoryFeedback(.selection, trigger: session.soundsEnabled)
        .sensoryFeedback(.selection, trigger: scrollHapticsEnabled)
        .sensoryFeedback(.success, trigger: log.weights)
        .sensoryFeedback(.impact(weight: .light), trigger: showingSettings)
        .sensoryFeedback(.impact(weight: .light), trigger: showingNotifications)
        .sensoryFeedback(.impact(weight: .light), trigger: showingWeightSheet)
        .sensoryFeedback(.impact(weight: .light), trigger: unreadNoteIDs.isEmpty) { wasEmpty, isEmpty in
            !wasEmpty && isEmpty
        }
        .sensoryFeedback(.selection, trigger: trainingDayTick)
        .sensoryFeedback(.selection, trigger: noteReadTick)
    }

    private var weeklyPlan: some View {
        VStack(alignment: .leading, spacing: 16) {
            ChickenPageHeader {
                Text(displayedHomeTitle)
                    .font(Theme.Text.title2)
                    .foregroundStyle(Theme.fgPrimary)
                    .contentTransition(.opacity)
                    .animation(.easeInOut(duration: 0.2), value: displayedHomeTitle)
            } trailing: {
                headerTrailing
            }

            weekDays
        }
    }

    private var weekDays: some View {
        GeometryReader { geo in
            ScrollViewReader { proxy in
                dayStrip(width: geo.size.width, proxy: proxy)
            }
        }
        .frame(height: 56)
    }

    private func dayStrip(width: CGFloat, proxy: ScrollViewProxy) -> some View {
        let scroller = ScrollView(.horizontal, showsIndicators: false) {
            // Not lazy: a lazy stack guesses the width of days it hasn't drawn, so the jump to today landed a few days off.
            HStack(spacing: Theme.Space.sm) {
                ForEach(homeDays) { day in
                    Group {
                        if day.id == selectedDay, let copy = dayCopy(for: day) {
                            labeledDayChip(day, copy: copy)
                        } else {
                            dayDot(day)
                                .frame(width: 36, height: 56)
                        }
                    }
                    .id(day.id)
                    .background {
                        GeometryReader { cell in
                            Color.clear.preference(
                                key: DayStripFramesKey.self,
                                value: [DayStripFrame(
                                    id: day.id,
                                    minX: cell.frame(in: .named("dayStrip")).minX,
                                    maxX: cell.frame(in: .named("dayStrip")).maxX
                                )]
                            )
                        }
                    }
                    .contentShape(Rectangle())
                    .onTapGesture {
                        var transaction = Transaction()
                        transaction.disablesAnimations = true
                        withTransaction(transaction) {
                            selectedDay = day.id
                            cardDrag = 0
                        }
                    }
                    .accessibilityLabel(day.id == selectedDay ? "\(day.label) \(day.dayNumber), \(dayCopy(for: day) ?? "")" : "\(day.label) \(day.dayNumber)")
                    .accessibilityAddTraits(day.id == selectedDay ? .isSelected : [])
                    .accessibilityAddTraits(.isButton)
                }
            }
            .padding(.trailing, width)
            .coordinateSpace(name: "dayStrip")
        }
        // The selected day settles at the page margin, not against the screen edge.
        .contentMargins(.leading, Theme.Space.gutter, for: .scrollContent)
        .onAppear {
            // The strip holds a year of days lazily; on a cold first launch (and on newer iOS) the jump can run before
            // the cells exist and leave the strip on its blank trailing padding. Repeat it once layout has settled.
            proxy.scrollTo(selectedDay, anchor: .leading)
            DispatchQueue.main.async { proxy.scrollTo(selectedDay, anchor: .leading) }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { proxy.scrollTo(selectedDay, anchor: .leading) }
        }
        .onChange(of: selectedDay) { _, id in
            ensureForwardDays(near: id)
            withAnimation(.easeInOut(duration: 0.2)) {
                proxy.scrollTo(id, anchor: .leading)
            }
        }
        .onPreferenceChange(DayStripFramesKey.self) { dayStripFrames = $0 }
        .scrollTickHaptic(
            axis: .horizontal,
            step: 45,
            feedback: .impact(weight: .light, intensity: 0.62)
        )

        return trackDayStrip(scroller)
    }

    @ViewBuilder
    private func trackDayStrip<V: View>(_ scroller: V) -> some View {
        if #available(iOS 18.0, *) {
            scroller
                .onScrollPhaseChange { _, phase in
                    switch phase {
                    case .interacting, .decelerating:
                        revealDayMonth()
                    case .idle:
                        if let title = centeredDayTitle {
                            settledDayTitle = title
                        }
                    default:
                        break
                    }
                }
                .onScrollGeometryChange(for: DayStripScroll.self) { geo in
                    DayStripScroll(offset: geo.contentOffset.x, center: geo.visibleRect.midX)
                } action: { _, scroll in
                    dayStripOffset = scroll.offset
                    dayStripCenter = scroll.center
                    if showDayMonth, let title = centeredDayTitle {
                        settledDayTitle = title
                    }
                    if let id = edgeDayId {
                        ensureForwardDays(near: id)
                    }
                }
        } else {
            scroller
        }
    }

    private var edgeDayId: String? {
        let frames = Dictionary(dayStripFrames.map { ($0.id, $0) }, uniquingKeysWith: { _, next in next })
            .values
            .sorted { $0.minX < $1.minX }
        return (frames.first { $0.maxX > dayStripOffset + 0.5 } ?? frames.last)?.id
    }

    /// Day whose chip sits on the midpoint of the visible strip.
    private var centerDayId: String? {
        let frames = Dictionary(dayStripFrames.map { ($0.id, $0) }, uniquingKeysWith: { _, next in next }).values
        guard !frames.isEmpty else { return nil }
        let center = dayStripCenter
        if let hit = frames.first(where: { $0.minX <= center && center <= $0.maxX }) {
            return hit.id
        }
        return frames.min { lhs, rhs in
            abs((lhs.minX + lhs.maxX) / 2 - center) < abs((rhs.minX + rhs.maxX) / 2 - center)
        }?.id
    }

    /// Month and day number of the centered day. Today keeps the word Today.
    private var centeredDayTitle: String? {
        guard let id = centerDayId, let date = FitnessLog.date(from: id) else { return nil }
        let calendar = FitnessLog.calendar
        if calendar.isDateInToday(date) { return "Today" }
        let month = calendar.component(.month, from: date)
        guard FitnessStats.monthNames.indices.contains(month - 1) else { return nil }
        let name = FitnessStats.monthNames[month - 1]
        let number = calendar.component(.day, from: date)
        let year = calendar.component(.year, from: date)
        let thisYear = calendar.component(.year, from: Date())
        return year == thisYear ? "\(name) \(number)" : "\(name) \(number), \(year)"
    }

    private var displayedHomeTitle: String {
        guard showDayMonth else { return homeTitle }
        return settledDayTitle ?? centeredDayTitle ?? homeTitle
    }

    private func revealDayMonth() {
        showDayMonth = true
        if let title = centeredDayTitle {
            settledDayTitle = title
        }
    }

    private func dayCopy(for day: HomeDay) -> String? {
        if day.isToday { return "Let’s worko-ko!" }
        if day.isPast && trainingDays.contains(day.label) { return "Already done" }
        if isFutureTraining(day) { return "Future trainings" }
        return "Free day"
    }

    private func labeledDayChip(_ day: HomeDay, copy: String) -> some View {
        WeekDayChip(
            label: day.label,
            copy: copy,
            selected: day.id == selectedDay,
            isToday: day.isToday,
            isFree: !isTrainingPage(day),
            isFuture: isFutureTraining(day)
        )
    }

    private var todayDay: String { Self.currentWeekdayId() }

    /// Days already behind today. The forward end is today plus 365 days and grows while scrolling.
    private static let pastDaySpan = 365
    private static let forwardDaySpan = 365

    private var homeDays: [HomeDay] {
        let calendar = FitnessLog.calendar
        let today = calendar.startOfDay(for: Date())
        let future = min(loadedForwardOffset, Self.forwardDaySpan)
        return (-Self.pastDaySpan...future).compactMap { offset in
            guard let date = calendar.date(byAdding: .day, value: offset, to: today) else { return nil }
            return HomeDay(
                id: FitnessLog.key(for: date),
                label: FitnessLog.weekdayId(for: date),
                dayNumber: "\(calendar.component(.day, from: date))",
                isToday: offset == 0,
                isPast: offset < 0
            )
        }
    }

    private func ensureForwardDays(near id: String) {
        let calendar = FitnessLog.calendar
        let today = calendar.startOfDay(for: Date())
        guard let date = FitnessLog.date(from: id) else { return }
        let offset = calendar.dateComponents([.day], from: today, to: calendar.startOfDay(for: date)).day ?? 0
        guard offset >= loadedForwardOffset - 10, loadedForwardOffset < Self.forwardDaySpan else { return }
        loadedForwardOffset = min(Self.forwardDaySpan, loadedForwardOffset + 45)
    }

    private var selectedHomeDay: HomeDay? {
        homeDays.first { $0.id == selectedDay }
    }

    private var homeTitle: String {
        guard let day = selectedHomeDay else { return "Today" }
        if day.isToday { return "Today" }
        let calendar = FitnessLog.calendar
        let today = calendar.startOfDay(for: Date())
        guard let date = FitnessLog.date(from: day.id) else { return day.label }
        let offset = calendar.dateComponents([.day], from: today, to: calendar.startOfDay(for: date)).day ?? 0
        switch offset {
        case -1: return "Yesterday"
        case 1: return "Tomorrow"
        default:
            let month = Self.shortMonths[(calendar.component(.month, from: date) - 1 + 12) % 12]
            return "\(weekdayName(day.label)) \(month) \(day.dayNumber)"
        }
    }

    private static let shortMonths = [
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    ]

    private func weekdayName(_ id: String) -> String {
        switch id {
        case "Mo": return "Monday"
        case "Tu": return "Tuesday"
        case "We": return "Wednesday"
        case "Th": return "Thursday"
        case "Fr": return "Friday"
        case "Sa": return "Saturday"
        case "Su": return "Sunday"
        default: return id
        }
    }

    private var trainingDays: Set<String> {
        let saved = Set(trainingDaysRaw.split(separator: ",").map(String.init).filter { !$0.isEmpty })
        var days = saved.isEmpty
            ? Set(Self.everyOtherTrainingDays(from: todayDay))
            : saved
        days.insert(todayDay)
        return days
    }

    /// Training every other day counted from today: the schedule before anyone picks days.
    static func everyOtherTrainingDays(from today: String) -> [String] {
        let ids = ["Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"]
        guard let start = ids.firstIndex(of: today) else { return ids }
        return ids.enumerated().compactMap { index, id in
            ((index - start + 7) % 7).isMultiple(of: 2) ? id : nil
        }
    }

    private func seedTrainingDaysIfNeeded() {
        let saved = Set(trainingDaysRaw.split(separator: ",").map(String.init).filter { !$0.isEmpty })
        if saved.isEmpty {
            trainingDaysRaw = Self.everyOtherTrainingDays(from: todayDay).joined(separator: ",")
        }
    }

    private func isFutureTraining(_ day: HomeDay) -> Bool {
        !day.isPast && !day.isToday && trainingDays.contains(day.label)
    }

    private func isTrainingPage(_ day: HomeDay) -> Bool {
        day.isToday || isFutureTraining(day) || (day.isPast && trainingDays.contains(day.label))
    }

    private func toggleTrainingDay(_ id: String) {
        guard id != todayDay else { return }
        var days = trainingDays
        if days.contains(id) {
            days.remove(id)
        } else {
            days.insert(id)
        }
        trainingDaysRaw = ["Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"]
            .filter { days.contains($0) }
            .joined(separator: ",")
        if remindersEnabled {
            Task { await WorkoutReminders.update(enabled: true, days: days) }
        }
        trainingDayTick += 1
    }

    private static func currentWeekdayId() -> String {
        FitnessLog.weekdayId(for: Date())
    }

    private static func todayKey() -> String {
        FitnessLog.key(for: Date())
    }

    private func dayDot(_ day: HomeDay) -> some View {
        let color: Color = {
            if day.isToday { return Theme.coral }
            if trainingDays.contains(day.label) { return Theme.fgSecondary }
            return Theme.fgRest
        }()
        return WeekDayDot(label: day.label, date: day.dayNumber, color: color)
    }

    private func dayPager(cardWidth: CGFloat) -> some View {
        GeometryReader { geo in
            let pageWidth = geo.size.width
            let index = homeDays.firstIndex { $0.id == selectedDay } ?? 0
            let pages = (index - 1...index + 1).filter { homeDays.indices.contains($0) }
            ZStack(alignment: .topLeading) {
                ForEach(pages, id: \.self) { page in
                    dayPage(for: homeDays[page], width: cardWidth)
                        .padding(.horizontal, Theme.Space.gutter)
                        .frame(width: pageWidth, height: geo.size.height, alignment: .top)
                        .mask(Rectangle().padding(.vertical, -16))
                        .offset(x: CGFloat(page - index) * pageWidth + cardDrag)
                }
            }
            .frame(width: pageWidth, height: geo.size.height, alignment: .topLeading)
            .contentShape(Rectangle())
            .simultaneousGesture(cardSwipeGesture(pageWidth: pageWidth, index: index))
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .clipped()
    }

    private func cardSwipeGesture(pageWidth: CGFloat, index: Int) -> some Gesture {
        DragGesture(minimumDistance: 18)
            .onChanged { value in
                let dx = value.translation.width
                if abs(dx) > 18 { suppressWorkoutStart = true }
                if dx < -18 { ensureForwardDays(near: selectedDay) }
                let atStart = index == 0 && dx > 0
                let atEnd = index == homeDays.count - 1 && dx < 0
                var transaction = Transaction()
                transaction.disablesAnimations = true
                withTransaction(transaction) {
                    cardDrag = (atStart || atEnd) ? dx * 0.35 : dx
                }
            }
            .onEnded { value in
                let dx = value.translation.width
                let threshold = pageWidth * 0.18
                var next = index
                if dx <= -threshold { next += 1 }
                else if dx >= threshold { next -= 1 }
                next = min(max(next, 0), homeDays.count - 1)
                if next == index {
                    withAnimation(.frameByFrame(.easeInOut(duration: 0.35))) { cardDrag = 0 }
                } else {
                    let landed = homeDays[next].id
                    withAnimation(.frameByFrame(.easeInOut(duration: 0.35))) {
                        cardDrag = CGFloat(index - next) * pageWidth
                    } completion: {
                        var transaction = Transaction()
                        transaction.disablesAnimations = true
                        withTransaction(transaction) {
                            cardDrag = 0
                            selectedDay = landed
                        }
                    }
                }
                if suppressWorkoutStart {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) {
                        suppressWorkoutStart = false
                    }
                }
            }
    }

    private func dayPage(for day: HomeDay, width: CGFloat) -> some View {
        let kind = pageKind(for: day)
        return Group {
            switch kind {
            case .train(let live, let title, let image):
                workoutCard(width: width, title: title, live: live, image: image)
            case .rest(let title):
                restCard(width: width, title: title)
            }
        }
    }

    private func pageKind(for day: HomeDay) -> DayPageKind {
        if day.isToday {
            return .train(live: true, title: WorkoutCatalog.title, image: "ChickenAbs")
        }
        if (day.isPast && trainingDays.contains(day.label)) || isFutureTraining(day) {
            let wing = showSampleData && day.label == "Fr"
            return .train(
                live: false,
                title: wing ? "Wing press" : WorkoutCatalog.title,
                image: wing ? "ChickenWingPress" : "ChickenAbs"
            )
        }
        return .rest(title: "Free day")
    }

    private func workoutCard(width: CGFloat, title: String, live: Bool, image: String) -> some View {
        let wing = title == "Wing press"
        return VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: Theme.Space.md) {
                Text(title)
                    .font(Theme.Text.title)
                    .foregroundStyle(Theme.fgPrimary)

                HStack(spacing: Theme.Space.sm) {
                    ChickenChip(title: wing ? "18 min" : WorkoutCatalog.durationLabel, icon: "IconTime")
                    if wing {
                        ChickenChip(title: "Dumbbells", icon: "IconDumbbells")
                    } else {
                        ChickenChip(title: "Dumbbells", icon: "IconDumbbells")
                        ChickenChip(title: "Mat", icon: "IconYogaMat")
                    }
                }
            }
            .padding(.top, Theme.Space.xl)
            .padding(.horizontal, Theme.Space.xl)

            Group {
                if !wing {
                    ChickenMediaView(media: .video("SequenceAbs"), isPlaying: true)
                        .offset(x: -40, y: 20)
                } else if live {
                    ChickenMediaView(media: .video("SequenceHome"), isPlaying: true)
                } else {
                    Image(image)
                        .resizable()
                        .scaledToFit()
                }
            }
            .padding(.horizontal, 4)
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            ChickenPrimaryButton(
                title: live ? "Start" : "Open workout",
                icon: live ? "IconStartArrow" : nil,
                action: {
                    if live {
                        UIImpactFeedbackGenerator(style: .medium).impactOccurred(intensity: 1)
                    }
                    startWorkout()
                }
            )
            .padding(Theme.Space.xl)
        }
        .frame(width: width)
        .frame(maxHeight: .infinity)
        .background {
            DuneCardBackground(centerPeach: false, boils: true)
                .clipShape(RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous))
                .chickenShadow()
        }
    }

    private func restCard(width: CGFloat, title: String) -> some View {
        ZStack(alignment: .bottom) {
            ChickenMediaView(
                media: .video("SequenceFreeDay"),
                isPlaying: true,
                contentAlignment: .bottom
            )
            .scaleEffect(2, anchor: .bottom)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
        }
        .frame(width: width)
        .frame(maxHeight: .infinity)
        .background {
            DuneCardBackground(showDune: false, boils: true)
        }
        .clipShape(RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous))
        .chickenShadow()
        .overlay(alignment: .topLeading) {
            Text(title)
                .font(Theme.Text.title)
                .foregroundStyle(Theme.fgPrimary)
                .padding(.top, Theme.Space.xl)
                .padding(.horizontal, Theme.Space.xl)
                .accessibilityAddTraits(.isHeader)
        }
    }

    private var pastWeightKg: Double? {
        guard selectedHomeDay?.isPast == true else { return nil }
        return log.weights.last { $0.day == selectedDay }?.kg
    }

    private var weightCard: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(alignment: .center, spacing: 16) {
                if selectedHomeDay?.isToday != false && !hasWeight {
                    weightEmpty
                    weightAddButton
                } else if selectedHomeDay?.isToday != false {
                    weightFilled(currentWeightKg)
                    weightAddButton
                } else if let kg = pastWeightKg {
                    weightFilled(kg, showsTrend: false)
                    Spacer(minLength: 0)
                    weightAddButton
                } else {
                    weightEmpty
                    if selectedHomeDay?.isPast == true {
                        weightAddButton
                    }
                }
            }
            .frame(minHeight: 55, alignment: .center)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(Theme.Space.xl)
        .background(
            Theme.surface,
            in: RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous)
        )
        .chickenShadow()
        .padding(.horizontal, Theme.Space.gutter)
        .animation(.frameByFrame(.easeInOut(duration: 0.25)), value: selectedDay)
    }

    private func weightFilled(_ kg: Double, showsTrend: Bool = true) -> some View {
        // The change sits on the weight's baseline, so "to goal" lines up with "kg".
        HStack(alignment: .lastTextBaseline, spacing: 12) {
            // Title and number set like the Statistics cards: Gaegu headline, then the number with its unit in grey.
            VStack(alignment: .leading, spacing: 4) {
                Text("My weight")
                    .font(Theme.Text.headline)
                    .foregroundStyle(Theme.fgPrimary)
                    .lineLimit(1)
                    .fixedSize()
                HStack(alignment: .firstTextBaseline, spacing: 4) {
                    Text(String(format: "%.1f", displayWeight(kg)))
                        .font(Theme.Text.stat)
                        .foregroundStyle(Theme.fgPrimary)
                        .contentTransition(.numericText())
                        .animation(.snappy, value: kg)
                    Text(weightUnit)
                        .font(Theme.Text.body)
                        .foregroundStyle(Theme.fgSecondary)
                }
                .lineLimit(1)
                .fixedSize()
                .accessibilityElement(children: .combine)
            }

            if showsTrend, let delta = homeWeightDelta {
                let change = delta.kg
                // A change since the last weigh-in is judged by the goal; the distance still to go is neutral.
                let tint = delta.toGoal ? Theme.fgSecondary : changeColor(change)
                VStack(alignment: .leading, spacing: 0) {
                    HStack(spacing: 4) {
                        Text(delta.toGoal ? formattedDistance(change) : formattedChange(change))
                            .font(Theme.Text.callout)
                            .foregroundStyle(tint)
                        if displayChange(change) != 0 {
                            Image("IconDeltaDown")
                                .renderingMode(.template)
                                .resizable()
                                .scaledToFit()
                                .foregroundStyle(tint)
                                .frame(width: Theme.Size.iconInline, height: Theme.Size.iconInline)
                                .rotationEffect(.degrees(change > 0 ? 180 : 0))
                        }
                    }
                    Text(delta.caption)
                        .font(Theme.Text.callout)
                        .foregroundStyle(Theme.fgSecondary)
                        .lineLimit(1)
                        .fixedSize()
                }
            }

            if showsTrend && !sparklineValues.isEmpty {
                // By date, ending in the goal like the Statistics chart.
                WeightSparkline(
                    values: sparklineValues,
                    positions: usesSampleWeight ? nil : FitnessStats.datePositions(log.weights.suffix(6).map(\.day)),
                    goal: goalWeightKg > 0 ? goalWeightKg : nil
                )
                    .id(sparklineValues)
                    .foregroundStyle(changeColor(shownWeeklyChange ?? 0))
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
            } else if showsTrend, goalWeightKg > 0, abs(displayWeight(kg) - displayWeight(goalWeightKg)) >= 0.05 {
                // Before there is a trend, the way ahead: from today's weight to the goal, as on the progress sheet.
                WeightGoalSparkline(currentKg: kg, goalKg: goalWeightKg)
                    .foregroundStyle(Theme.coral)
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
            } else if showsTrend {
                // Keeps the add button at the trailing edge when there is no trend line yet.
                Spacer(minLength: 0)
            }
        }
    }

    private var weightEmpty: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("My weight")
                .font(Theme.Text.headline)
                .foregroundStyle(Theme.fgPrimary)
            Text(
                selectedHomeDay?.isPast == true ? "No weigh-in that day."
                    : selectedHomeDay?.isToday != false ? "Add your first weigh-in."
                    : "We’ll see… in the future."
            )
                .lineLimit(2)
                .minimumScaleFactor(0.8)
                .font(Theme.Text.title2)
                .foregroundStyle(Theme.fgSecondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var weightAddButton: some View {
        ChickenPlusButton { showingWeightSheet = true }
    }

    private func workoutsContent(cardWidth: CGFloat) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            ChickenPageHeader {
                Text("Workouts")
                    .font(Theme.Text.title2)
                    .foregroundStyle(Theme.fgPrimary)
            } trailing: {
                headerTrailing
            }

            // Cards are narrower than the screen so the next one peeks in at the edge, showing there is more to swipe.
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: Theme.Space.md) {
                    ForEach(ExtraWorkout.all) { item in
                        extraWorkoutCard(item, width: cardWidth - Self.workoutPeek)
                            .id(item.id)
                    }
                }
                .scrollTargetLayout()
            }
            .contentMargins(.horizontal, Theme.Space.gutter, for: .scrollContent)
            .scrollTargetBehavior(.viewAligned)
            .scrollPosition(id: $workoutCardID, anchor: .leading)
            .onChange(of: workoutCardID) { previous, next in
                guard previous != nil, next != nil, previous != next else { return }
                workoutCardTick += 1
            }
            .sensoryFeedback(.selection, trigger: workoutCardTick)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            // Same gap above the tab bar as under Home's weight card.
            .padding(.bottom, Theme.Space.cardGap)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
    }

    /// How much of the next workout card shows at the right edge.
    private static let workoutPeek: CGFloat = 20

    private func extraWorkoutCard(_ item: ExtraWorkout, width: CGFloat) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 12) {
                Text([item.line1, item.line2].filter { !$0.isEmpty }.joined(separator: " "))
                    .font(Theme.Text.streak)
                    .foregroundStyle(Theme.fgPrimary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.72)

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: Theme.Space.sm) {
                        ChickenChip(title: item.duration, icon: "IconTime")
                        ForEach(item.equipment) { gear in
                            ChickenChip(title: gear.title, icon: gear.icon)
                        }
                    }
                }
            }
            .padding(.top, Theme.Space.xl)
            .padding(.horizontal, Theme.Space.xl)

            Group {
                if let video = item.video {
                    ChickenMediaView(media: .video(video), isPlaying: true)
                        .frame(width: width * 0.8)
                        .scaleEffect(video == "Sequence01" ? ChickenMedia.video("Sequence01").displayScale : 1)
                        .offset(x: video == "Sequence01" ? ChickenMedia.video("Sequence01").nudgeX : 0)
                } else {
                    Image(item.image)
                        .resizable()
                        .scaledToFit()
                        .padding(.horizontal, 36)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            ChickenPrimaryButton(title: "Open workout") {
                startWorkout(move: item.move)
            }
            .padding(.horizontal, Theme.Space.xl)
            .padding(.bottom, Theme.Space.xl)
        }
        .frame(width: width)
        .frame(maxHeight: .infinity)
        .background {
            DuneCardBackground(
                referenceHeight: 702,
                duneY: 420,
                duneHeight: 315,
                centerPeach: false
            )
        }
        .clipShape(RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous))
    }

    private var statisticsContent: some View {
        VStack(alignment: .leading, spacing: 16) {
            ChickenPageHeader {
                Text("Statistics")
                    .font(Theme.Text.title2)
                    .foregroundStyle(Theme.fgPrimary)
            } trailing: {
                headerTrailing
            }

            ScrollViewReader { proxy in
                ScrollView(.vertical, showsIndicators: false) {
                    VStack(spacing: 8) {
                        caloriesCard
                        if hasWeight {
                        StatsTrendCard(
                            title: "Weight",
                            value: String(format: "%.1f", displayWeight(currentWeightKg)),
                            unit: weightUnit,
                            // No change shown until there is a weigh-in from a week before to compare with.
                            delta: shownWeeklyChange.map(formattedChange) ?? "",
                            deltaColor: changeColor(shownWeeklyChange ?? 0),
                            chartColor: changeColor(shownWeeklyChange ?? 0),
                            values: usesSampleWeight
                                ? FitnessStats.weightTrend(endingAt: currentWeightKg).map { $0.map(displayWeight) }
                                : statsWeights.map { Optional(displayWeight($0.kg)) },
                            startLabel: FitnessStats.shortDate(statsWindowStart),
                            // Today ends the chart; with one weigh-in there is no span to name.
                            endLabel: statsWeights.count > 1 ? FitnessStats.chartEndLabel : "",
                            // The same comparison as on Home.
                            deltaCaption: usesSampleWeight ? "vs last week" : "vs last weigh-in",
                            // The goal as a dashed line across the chart, named in the key under it.
                            goal: goalWeightKg > 0 ? displayWeight(goalWeightKg) : nil,
                            goalLabel: goalWeightKg > 0 ? "Goal \(String(format: "%.1f", displayWeight(goalWeightKg))) \(weightUnit)" : nil,
                            positions: usesSampleWeight ? nil : statsWeights.map { $0.position },
                            pointLabels: usesSampleWeight ? nil : statsWeights.map { entry in
                                let date = FitnessLog.date(from: entry.day).map(FitnessStats.shortDate) ?? entry.day
                                return "\(date) · \(formattedWeight(entry.kg))"
                            }
                        )
                        .id(currentWeightKg)
                        } else {
                            noWeightCard
                        }
                        goalWeightCard
                        statsCalendarCard
                        Image("StatsProgress")
                            .resizable()
                            .scaledToFit()
                            .frame(maxWidth: .infinity)
                            .clipShape(RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous))
                            .padding(.horizontal, -Theme.Space.gutter)
                            .accessibilityLabel("Progress looks good on you!")
                    }
                    .padding(.horizontal, Theme.Space.gutter)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .onAppear { jumpToStatsStreak(proxy) }
                .onChange(of: scrollToStatsStreak) { _, go in
                    if go { jumpToStatsStreak(proxy) }
                }
                .scrollTickHaptic()
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
    }

    private var statsCalendarCard: some View {
        VStack(spacing: 24) {
            ForEach(Array(FitnessStats.upcomingMonths(count: 2, log: log, trainingDays: trainingDays, sample: showSampleData).enumerated()), id: \.element.id) { index, month in
                // The streak badge jumps here: this month, where the streak is being built.
                statsMonthBlock(month)
                    .id(index == 0 ? "statsStreak" : "statsMonth\(month.id)")
            }
        }
        .padding(Theme.Space.xl)
        .background { RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous).fill(Theme.surface).chickenShadow() }
    }

    private func statsMonthBlock(_ month: FitnessMonth) -> some View {
        VStack(spacing: 12) {
            Text(month.name)
                .font(Theme.Text.headline)
                .foregroundStyle(Theme.fgPrimary)
                .frame(maxWidth: .infinity)

            HStack {
                ForEach(Array(FitnessStats.weekdayLetters.enumerated()), id: \.offset) { _, day in
                    Text(day)
                        .font(Theme.Text.caption)
                        .foregroundStyle(Theme.fgSecondary)
                        .frame(maxWidth: .infinity)
                }
            }

            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 7), spacing: 8) {
                ForEach(month.cells) { cell in
                    statsDayCell(cell)
                }
            }
        }
    }

    private func statsDayCell(_ cell: FitnessDay) -> some View {
        ZStack {
            Circle()
                .fill(
                    cell.day == nil
                        ? Color.clear
                        : (cell.workedOut || cell.plannedTraining
                            ? Theme.calToday
                            : Theme.bgSoft)
                )
            if let day = cell.day {
                if cell.workedOut {
                    Image(systemName: "checkmark")
                        .font(.system(size: Theme.Size.iconSm, weight: .bold))
                        .foregroundStyle(Theme.coral)
                        .accessibilityHidden(true)
                } else if cell.plannedTraining {
                    Image("CalendarChicken")
                        .resizable()
                        .scaledToFill()
                        .clipShape(Circle())
                        .accessibilityHidden(true)
                } else {
                    Text("\(day)")
                        .font(Theme.Text.caption)
                        .foregroundStyle(Theme.fgSecondary)
                }
            }
        }
        .frame(height: Theme.Space.tabHeight)
        .clipShape(Circle())
        .overlay {
            if cell.isToday && !cell.workedOut && !cell.plannedTraining {
                Circle().stroke(Theme.todayRing, lineWidth: 1.5)
            }
        }
        .accessibilityLabel(cell.accessibilityLabel)
    }

    private var notificationsContent: some View {
        VStack(alignment: .leading, spacing: 16) {
            ChickenScreenHeader(title: "Notifications") {
                withAnimation(.frameByFrame(.easeInOut(duration: 0.25))) {
                    showingNotifications = false
                }
            } trailing: {
                if !unreadNoteIDs.isEmpty {
                    Button("Read all") {
                        unreadNoteIDs.removeAll()
                    }
                    .font(Theme.Text.headline)
                    .foregroundStyle(Theme.fgSecondary)
                    .buttonStyle(.plain)
                }
            }

            SettingsGroup {
                SettingsToggleRow(title: "Workout reminders", isOn: $remindersEnabled)
            }
            .padding(.horizontal, Theme.Space.gutter)
            .onChange(of: remindersEnabled) { _, on in
                Task {
                    let granted = await WorkoutReminders.update(enabled: on, days: trainingDays)
                    if on && !granted { remindersEnabled = false }
                }
            }

            if notes.isEmpty {
                VStack(spacing: 8) {
                    Image("ChickenCharm")
                        .resizable()
                        .scaledToFit()
                        .frame(height: 160)
                        .padding(.bottom, 8)
                        .accessibilityHidden(true)
                    Text("No new notifications")
                        .font(Theme.Text.title3)
                        .foregroundStyle(Theme.fgPrimary)
                    Text("Not even one egg in the nest.")
                        .font(Theme.Text.callout)
                        .foregroundStyle(Theme.fgSecondary)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView(.vertical, showsIndicators: false) {
                    VStack(spacing: 0) {
                        ForEach(notes) { note in
                            noteRow(note)
                        }
                    }
                    .background { RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous).fill(Theme.surface).chickenShadow() }
                    .padding(.horizontal, Theme.Space.gutter)
                    .padding(.bottom, 32)
                }
                .scrollTickHaptic()
            }
        }
        .padding(.top, 4)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
    }

    private func noteSection(title: String, items: [AppNote]) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(Theme.Text.callout)
                .foregroundStyle(Theme.fgSecondary)
                .padding(.horizontal, 8)
            VStack(spacing: 0) {
                ForEach(items) { note in
                    noteRow(note)
                }
            }
            .background { RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous).fill(Theme.surface).chickenShadow() }
        }
    }

    private func noteRow(_ note: AppNote) -> some View {
        let unread = unreadNoteIDs.contains(note.id)
        return HStack(alignment: .top, spacing: 12) {
            VStack(alignment: .leading, spacing: Theme.Space.sm) {
                Text(note.title)
                    .font(Theme.Text.row)
                    .foregroundStyle(Theme.fgPrimary)
                Text(note.body)
                    .font(Theme.Text.callout)
                    .foregroundStyle(Theme.fgSecondary)
                    .multilineTextAlignment(.leading)
                Text(note.time)
                    .font(Theme.Text.callout)
                    .foregroundStyle(Theme.noteTime)
                if note.startsWorkout {
                    Button("Continue") {
                        unreadNoteIDs.remove(note.id)
                        startWorkout()
                    }
                    .font(Theme.Text.headline)
                    .foregroundStyle(Theme.coral)
                    .buttonStyle(.plain)
                }
            }
            Spacer(minLength: 0)
            Circle()
                .fill(unread ? Theme.coral : Color.clear)
                .frame(width: 8, height: 8)
                .padding(.top, Theme.Space.sm)
        }
        .padding(.horizontal, Theme.Space.xl)
        .padding(.vertical, 16)
        .contentShape(Rectangle())
        .onTapGesture {
            let wasUnread = unreadNoteIDs.contains(note.id)
            unreadNoteIDs.remove(note.id)
            if wasUnread && !unreadNoteIDs.isEmpty {
                noteReadTick += 1
            }
        }
    }

    private var settingsContent: some View {
        VStack(alignment: .leading, spacing: 16) {
            ChickenScreenHeader(title: "Settings") {
                withAnimation(.frameByFrame(.easeInOut(duration: 0.25))) {
                    showingSettings = false
                }
            }

            ScrollView(.vertical, showsIndicators: false) {
                VStack(alignment: .leading, spacing: Theme.Space.cardGap) {
                    SettingsGroup {
                        VStack(alignment: .leading, spacing: 12) {
                            Text("Workout days")
                                .font(Theme.Text.headline)
                                .foregroundStyle(Theme.fgPrimary)
                            ChickenDayChipRow(
                                items: ["Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"],
                                title: { $0 },
                                isSelected: { trainingDays.contains($0) },
                                action: { toggleTrainingDay($0) }
                            )
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, Theme.Space.xl)
                        .padding(.vertical, 16)
                    }

                    SettingsGroup {
                        VStack(alignment: .leading, spacing: 12) {
                            Text("Weight unit")
                                .font(Theme.Text.headline)
                                .foregroundStyle(Theme.fgPrimary)
                            WeightUnitPicker(unit: weightUnit) { weightUnit = $0 }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, Theme.Space.xl)
                        .padding(.vertical, 16)
                    }

                    SettingsGroup {
                        SettingsValueRow(
                            title: "Goal weight",
                            value: goalWeightKg > 0 ? formattedWeight(goalWeightKg) : "Not set"
                        ) {
                            editingGoal = true
                            showingWeightSheet = true
                        }
                    }

                    SettingsGroup {
                        SettingsValueRow(
                            title: "Notifications",
                            value: notes.count > 0 ? "\(notes.count)" : nil
                        ) {
                            withAnimation(.frameByFrame(.easeInOut(duration: 0.25))) {
                                showingSettings = false
                                showingNotifications = true
                            }
                        }
                        .accessibilityLabel(
                            notes.isEmpty ? "Notifications" : "Notifications, \(notes.count)"
                        )
                    }

                    SettingsGroup {
                        SettingsToggleRow(title: "Sounds", isOn: Bindable(session).soundsEnabled)
                        SettingsToggleRow(title: "Scroll haptics", isOn: $scrollHapticsEnabled)
                        SettingsToggleRow(title: "Test data", isOn: $showSampleData)
                    }

                    SettingsGroup {
                        SettingsValueRow(
                            title: "Version",
                            value: "beta"
                        )
                    }
                }
                .padding(.horizontal, Theme.Space.gutter)
                .padding(.bottom, 16)
            }
            .scrollTickHaptic()

            Text("made by Lisa Pasichnyk")
                .font(Theme.Text.callout)
                .foregroundStyle(Theme.fgSecondary)
                .frame(maxWidth: .infinity)
                .padding(.bottom, 8)
        }
        .padding(.top, 4)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
    }

    private var headerTrailing: some View {
        HStack(spacing: Theme.Space.sm) {
            streakButton
            profileButton
        }
    }

    private var streakButton: some View {
        Button {
            selectedTab = .statistics
            scrollToStatsStreak = true
        } label: {
            HStack(spacing: 4) {
                Image("IconFire")
                    .resizable()
                    .scaledToFit()
                    .frame(width: Theme.Size.iconMd, height: Theme.Size.iconMd)
                    .accessibilityHidden(true)
                Text("\(streakCount)")
                    .font(Theme.Text.headline)
                    .foregroundStyle(Theme.fgPrimary)
                    .monospacedDigit()
                    .contentTransition(.numericText())
            }
            .padding(.leading, Theme.Space.md)
            .padding(.trailing, Theme.Space.lg)
            .frame(height: 40)
            .background(Theme.surface, in: RoundedRectangle(cornerRadius: Theme.Radius.sm, style: .continuous))
            .chickenShadow()
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(streakCount) \(streakLabel)")
        .accessibilityHint("Opens statistics")
    }

    private var profileButton: some View {
        ChickenAvatarButton {
            withAnimation(.frameByFrame(.easeInOut(duration: 0.25))) {
                showingNotifications = false
                showingSettings = true
            }
        }
    }

    private func displayChange(_ kg: Double) -> Double {
        (displayWeight(kg) * 10).rounded() / 10
    }

    private func formattedChange(_ kg: Double) -> String {
        let change = displayChange(kg)
        let sign = change > 0 ? "+" : change < 0 ? "−" : ""
        return "\(sign)\(String(format: "%.1f", abs(change))) \(weightUnit)"
    }

    /// A distance without a sign: "3.0 kg".
    private func formattedDistance(_ kg: Double) -> String {
        "\(String(format: "%.1f", abs(displayChange(kg)))) \(weightUnit)"
    }

    /// Green when the change brings the weight closer to the goal, coral when it moves away, so gaining reads as
    /// good for someone who wants to gain. No change, or no goal to judge by, stays neutral.
    private func changeColor(_ kg: Double) -> Color {
        guard displayChange(kg) != 0, goalWeightKg > 0 else { return Theme.fgSecondary }
        let now = abs(currentWeightKg - goalWeightKg)
        let before = abs(currentWeightKg - kg - goalWeightKg)
        if now < before { return Theme.fgPositive }
        if now > before { return Theme.coral }
        return Theme.fgSecondary
    }

    private var sparklineValues: [Double] {
        if !usesSampleWeight { return log.weights.count >= 2 ? log.weights.suffix(6).map(\.kg) : [] }
        return Array((FitnessStats.baselineTrend.dropLast() + [currentWeightKg]).suffix(6))
    }

    /// Where the weight drums start: the last weigh-in, or a round number before there is one.
    private var startingWeightKg: Double {
        hasWeight ? currentWeightKg : Double(Int(FitnessStats.baselineWeightKg))
    }

    /// Statistics before the first weigh-in: says so and offers to add one.
    private var noWeightCard: some View {
        Button {
            showingWeightSheet = true
        } label: {
            HStack(alignment: .bottom, spacing: 4) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Weight")
                        .font(Theme.Text.headline)
                        .foregroundStyle(Theme.fgPrimary)
                    Text("No weigh-ins yet")
                        .font(Theme.Text.title2)
                        .foregroundStyle(Theme.fgSecondary)
                }
                Spacer(minLength: 4)
                Image(systemName: "chevron.right")
                    .font(.system(size: Theme.Size.iconSm, weight: .semibold))
                    .foregroundStyle(Theme.fgSecondary)
                    .padding(.bottom, Theme.Space.sm)
                    .accessibilityHidden(true)
            }
            .padding(.top, Theme.Space.xl)
            .padding(.horizontal, Theme.Space.xl)
            .padding(.bottom, Theme.Space.xl)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background { RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous).fill(Theme.surface).chickenShadow() }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Weight, no weigh-ins yet")
        .accessibilityHint("Opens the weight picker")
    }

    /// The goal on its own card under the weight: the target, how far is left, and a tap to change it.
    private var goalWeightCard: some View {
        let hasGoal = goalWeightKg > 0
        let left = displayWeight(currentWeightKg) - displayWeight(goalWeightKg)
        let remaining = !hasWeight ? "Log a weigh-in"
            : abs(left) < 0.05 ? "Goal reached!"
            : "\(String(format: "%.1f", abs(left))) \(weightUnit) to go"
        let progress = goalProgress
        return Button {
            editingGoal = true
            showingWeightSheet = true
        } label: {
            VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .bottom, spacing: 4) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Goal weight")
                        .font(Theme.Text.headline)
                        .foregroundStyle(Theme.fgPrimary)
                    Color.clear.frame(height: 2)
                    if hasGoal {
                        HStack(alignment: .firstTextBaseline, spacing: 4) {
                            Text(String(format: "%.1f", displayWeight(goalWeightKg)))
                                .font(Theme.Text.stat)
                                .foregroundStyle(Theme.fgPrimary)
                            Text(weightUnit)
                                .font(Theme.Text.body)
                                .foregroundStyle(Theme.fgSecondary)
                        }
                    } else {
                        Text("Not set")
                            .font(Theme.Text.stat)
                            .foregroundStyle(Theme.fgSecondary)
                    }
                }
                Spacer(minLength: 4)
                Text(hasGoal ? remaining : "Set a goal")
                    .font(Theme.Text.body)
                    .foregroundStyle(Theme.fgSecondary)
                    .padding(.bottom, 4)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            // Says the card opens the goal picker, level with the title in the top corner.
            .overlay(alignment: .topTrailing) {
                Image(systemName: "chevron.right")
                    .font(.system(size: Theme.Size.iconSm, weight: .semibold))
                    .foregroundStyle(Theme.fgSecondary)
                    .frame(height: 24)
                    .accessibilityHidden(true)
            }

            // How much of the way from the first weigh-in to the goal is already behind.
            if hasGoal, let progress {
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Theme.bgMuted)
                        if progress.share > 0 {
                            Capsule()
                                .fill(Theme.fgPositive)
                                .frame(width: max(8, geo.size.width * progress.share))
                        }
                    }
                }
                .frame(height: 8)
                .padding(.top, Theme.Space.sm)
            }
            }
            .padding(.top, Theme.Space.xl)
            .padding(.horizontal, Theme.Space.xl)
            .padding(.bottom, Theme.Space.xl)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background { RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous).fill(Theme.surface).chickenShadow() }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(hasGoal ? "Goal weight \(formattedWeight(goalWeightKg)), \(remaining)\(progress.map { ", \(Int(($0.share * 100).rounded())) percent of the way" } ?? "")" : "Goal weight not set")
        .accessibilityHint("Opens the goal picker")
    }

    /// The first weigh-in and the share of the way from it to the goal, 0…1. None before there is a weight to start from.
    private var goalProgress: (startKg: Double, share: Double)? {
        guard hasWeight, goalWeightKg > 0 else { return nil }
        let start = showSampleData ? FitnessStats.startWeightKg : (log.weights.first?.kg ?? currentWeightKg)
        let whole = start - goalWeightKg
        guard abs(whole) > 0.05 else { return (start, 1) }
        return (start, min(max((start - currentWeightKg) / whole, 0), 1))
    }

    /// Calories burned, estimated from finished workouts (see `FitnessStats.workoutCalories`), week by week.
    private var caloriesCard: some View {
        let weeks = showSampleData
            ? SampleData.weeklyCalories
            : FitnessStats.weeklyCalories(
                weeks: FitnessStats.statsWeekCount(from: statsWindowStart),
                log: log,
                fallbackKg: hasWeight ? currentWeightKg : FitnessStats.baselineWeightKg
            )
        let thisWeek = weeks.last ?? 0
        let lastWeek = weeks.dropLast().last ?? 0
        let change = Int((thisWeek - lastWeek).rounded())
        let noWorkouts = !showSampleData && log.workoutDays.isEmpty
        return StatsTrendCard(
            title: "Calories burned",
            value: "\(Int(thisWeek.rounded()))",
            unit: "kcal this week",
            delta: noWorkouts ? "" : "\(change > 0 ? "+" : change < 0 ? "−" : "")\(abs(change)) kcal",
            // No change is not a loss: the number stays grey; the line keeps the accent.
            deltaColor: change == 0 ? Theme.fgSecondary : calorieColor(change),
            chartColor: calorieColor(change),
            values: weeks,
            // Starts on the first day there is anything to show; the end is named only once it has been reached.
            startLabel: FitnessStats.shortDate(statsWindowStart),
            endLabel: weeks.count > 1 ? FitnessStats.chartEndLabel : "",
            // From the first week on the left to this week on the right; a lone first week sits at the left.
            positions: weeks.indices.map { weeks.count > 1 ? Double($0) / Double(weeks.count - 1) : 0 },
            pointLabels: weeks.indices.map { index in
                let thisWeek = FitnessLog.calendar.dateInterval(of: .weekOfYear, for: Date())?.start ?? Date()
                let week = FitnessLog.calendar.date(byAdding: .weekOfYear, value: index - (weeks.count - 1), to: thisWeek) ?? thisWeek
                return "Week of \(FitnessStats.shortDate(week)) · \(Int(weeks[index].rounded())) kcal"
            },
            // This week's point stands right above today's weight point.
            reservesGoalSpace: hasWeight && goalWeightKg > 0,
            wholeNumberAxis: true
        )
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Calories burned this week, about \(Int(thisWeek.rounded())) kilocalories, \(change >= 0 ? "up" : "down") \(abs(change)) from last week")
    }

    /// More than last week is green, less is coral; with nothing to compare yet the point keeps the accent coral,
    /// like the first weigh-in's point.
    private func calorieColor(_ change: Int) -> Color {
        change > 0 ? Theme.fgPositive : Theme.coral
    }

    /// Where both Statistics charts begin: the first record, or eight weeks back with sample data on.
    private var statsWindowStart: Date {
        FitnessStats.statsWindowStart(log: showSampleData ? nil : log)
    }

    /// Weigh-ins inside the Statistics window, each with where its day falls across it. The last weigh-in before
    /// the window, if any, is carried in at the left edge so the line starts from what was known then.
    private var statsWeights: [(kg: Double, position: Double, day: String)] {
        let start = statsWindowStart
        let startKey = FitnessLog.key(for: start)
        let inside = log.weights.filter { $0.day >= startKey }.compactMap { entry in
            FitnessLog.date(from: entry.day).map { (kg: entry.kg, position: FitnessStats.statsPosition(of: $0, start: start), day: entry.day) }
        }
        let carried = log.weights.last { $0.day < startKey }.map { [(kg: $0.kg, position: 0.0, day: $0.day)] } ?? []
        return carried + inside
    }

    private var recentWeightValues: [Double?] {
        let recent = log.recentWeights().map { Optional(displayWeight($0.kg)) }
        return recent.isEmpty ? [nil] : recent
    }

    private var recentWeightStartLabel: String {
        guard let first = log.recentWeights().first,
              let date = FitnessLog.date(from: first.day) else { return FitnessStats.chartEndLabel }
        return FitnessStats.shortDate(date)
    }

    private func displayWeight(_ kg: Double) -> Double {
        weightUnit == "lb" ? kg * 2.2046226218 : kg
    }

    private func formattedWeight(_ kg: Double) -> String {
        "\(String(format: "%.1f", displayWeight(kg))) \(weightUnit)"
    }

    private func jumpToStatsStreak(_ proxy: ScrollViewProxy) {
        guard scrollToStatsStreak else { return }
        DispatchQueue.main.async {
            withAnimation(.easeInOut(duration: 0.35)) {
                proxy.scrollTo("statsStreak", anchor: .top)
            }
            scrollToStatsStreak = false
        }
    }

    private func startWorkout(move: Move? = nil) {
        guard !suppressWorkoutStart else { return }
        session.beginCountdown(move: move)
    }
}


private struct AppNote: Identifiable {
    let id: String
    let title: String
    let body: String
    let time: String
    let startsWorkout: Bool

    static let today: [AppNote] = [
        AppNote(
            id: "workout",
            title: "Don’t chicken out",
            body: "\(WorkoutCatalog.title) is waiting. \(WorkoutCatalog.durationLabel) on the mat.",
            time: "2h ago",
            startsWorkout: true
        ),
        AppNote(
            id: "streak",
            title: "4-day streak",
            body: "Peck today or the streak resets.",
            time: "5h ago",
            startsWorkout: false
        ),
    ]

    static let yesterday: [AppNote] = [
        AppNote(
            id: "weight",
            title: "Weight logged",
            body: "62.4 kg · −0.8 vs last week.",
            time: "Yesterday",
            startsWorkout: false
        ),
        AppNote(
            id: "club",
            title: "Joined Core Club",
            body: "Daily abs, 18 minutes. Hatch a habit.",
            time: "Yesterday",
            startsWorkout: false
        ),
    ]
}

private struct FitnessDay: Identifiable {
    let id: Int
    let day: Int?
    let workedOut: Bool
    /// Today or a later training day that still has its workout ahead.
    let plannedTraining: Bool
    let isToday: Bool
    let monthName: String

    var accessibilityLabel: String {
        guard let day else { return "Empty" }
        if workedOut { return "\(monthName) \(day), workout done" }
        if plannedTraining { return "\(monthName) \(day), workout planned" }
        return "\(monthName) \(day)"
    }
}

private struct FitnessMonth: Identifiable {
    let id: Int
    let name: String
    let cells: [FitnessDay]
}

enum FitnessStats {
    static let weekdayLetters = ["M", "T", "W", "T", "F", "S", "S"]
    static let monthNames = [
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    ]
    static let baselineWeightKg = 62.4
    static let baselineLastWeekKg = 63.2
    static let startWeightKg = 65.6
    static let baselineTrend: [Double] = [65.6, 65.4, 65.1, 64.8, 64.5, 64.1, 63.8, 63.3, 62.4]

    static func weightTrend(endingAt current: Double) -> [Double?] {
        [65.6, 65.4, 65.1, 64.8, 64.5, 64.1, 63.8, 63.3, current, nil, nil, nil]
    }
    private static let calendar: Calendar = {
        var cal = Calendar(identifier: .gregorian)
        cal.firstWeekday = 2
        return cal
    }()

    /// This month first, then the months after it: what is done so far and the workout days still ahead.
    fileprivate static func upcomingMonths(count: Int, log: FitnessLog, trainingDays: Set<String>, sample: Bool = false) -> [FitnessMonth] {
        let today = calendar.startOfDay(for: Date())
        return (0..<count).compactMap { offset in
            guard let date = calendar.date(byAdding: .month, value: offset, to: today) else { return nil }
            let year = calendar.component(.year, from: date)
            let month = calendar.component(.month, from: date)
            return FitnessMonth(
                id: year * 100 + month,
                name: monthNames[month - 1],
                cells: cells(year: year, month: month, log: log, trainingDays: trainingDays, sample: sample)
            )
        }
    }

    /// A workout really finished and logged that day.
    static func didWorkout(on date: Date, log: FitnessLog) -> Bool {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return log.didWorkout(year: parts.year ?? 0, month: parts.month ?? 0, day: parts.day ?? 0)
    }

    fileprivate static func cells(year: Int, month: Int, log: FitnessLog, trainingDays: Set<String>, sample: Bool = false) -> [FitnessDay] {
        var firstParts = DateComponents()
        firstParts.year = year
        firstParts.month = month
        firstParts.day = 1
        guard let first = calendar.date(from: firstParts),
              let dayRange = calendar.range(of: .day, in: .month, for: first) else { return [] }

        let weekday = calendar.component(.weekday, from: first)
        let leading = (weekday - calendar.firstWeekday + 7) % 7
        let monthName = monthNames[month - 1]
        let today = calendar.startOfDay(for: Date())
        let todayParts = calendar.dateComponents([.year, .month, .day], from: today)

        var result: [FitnessDay] = (0..<leading).map { blank in
            FitnessDay(
                id: year * 10000 + month * 100 - blank - 1,
                day: nil,
                workedOut: false,
                plannedTraining: false,
                isToday: false,
                monthName: monthName
            )
        }

        result += dayRange.map { day in
            var parts = DateComponents()
            parts.year = year
            parts.month = month
            parts.day = day
            let date = calendar.date(from: parts)
            let isToday = year == todayParts.year && month == todayParts.month && day == todayParts.day
            let done = date.map { d in
                didWorkout(on: d, log: log)
                    // Test data: every past workout day counts as done.
                    || (sample && calendar.startOfDay(for: d) < today && trainingDays.contains(FitnessLog.weekdayId(for: d)))
            } ?? false
            let planned = !done && (date.map { d in
                calendar.startOfDay(for: d) >= today && trainingDays.contains(FitnessLog.weekdayId(for: d))
            } ?? false)
            return FitnessDay(
                id: year * 10000 + month * 100 + day,
                day: day,
                workedOut: done,
                plannedTraining: planned,
                isToday: isToday,
                monthName: monthName
            )
        }
        return result
    }

    static var chartEndLabel: String { shortDate(Date()) }

    /// Both Statistics charts cover the same stretch: from the first weigh-in or workout up to today, at most the
    /// eight weeks up to today (starting on a Monday). With no `log` (sample data) it is always the full eight weeks.
    static func statsWindowStart(log: FitnessLog?) -> Date {
        let cal = FitnessLog.calendar
        let back = cal.date(byAdding: .weekOfYear, value: -7, to: Date()) ?? Date()
        let eightWeeks = cal.dateInterval(of: .weekOfYear, for: back)?.start ?? back
        guard let log else { return eightWeeks }
        let firstKey = ([log.weights.first?.day, log.workoutDays.min()].compactMap { $0 }).min()
        let first = firstKey.flatMap(FitnessLog.date(from:)).map { cal.startOfDay(for: $0) } ?? cal.startOfDay(for: Date())
        return max(eightWeeks, first)
    }

    /// Mondays-start weeks the window touches, this week included.
    static func statsWeekCount(from start: Date) -> Int {
        let cal = FitnessLog.calendar
        guard let first = cal.dateInterval(of: .weekOfYear, for: start)?.start,
              let now = cal.dateInterval(of: .weekOfYear, for: Date())?.start else { return 8 }
        let weeks = cal.dateComponents([.weekOfYear], from: first, to: now).weekOfYear ?? 7
        return min(max(weeks + 1, 1), 8)
    }

    /// Where a day falls across the Statistics window, 0 at its first day and 1 today.
    /// The window's right edge: always today, so the newest point ends the chart.
    static func statsWindowEnd(start: Date) -> Date {
        FitnessLog.calendar.startOfDay(for: Date())
    }

    /// Where each day falls between the first of them (0) and today (1), so points sit by date, not evenly.
    static func datePositions(_ days: [String]) -> [Double] {
        let cal = FitnessLog.calendar
        let dates = days.compactMap(FitnessLog.date(from:)).map { cal.startOfDay(for: $0) }
        guard let first = dates.first else { return [] }
        let whole = cal.startOfDay(for: Date()).timeIntervalSince(first)
        guard whole > 0 else { return dates.map { _ in 0 } }
        return dates.map { min(max($0.timeIntervalSince(first) / whole, 0), 1) }
    }

    /// Where a day falls across the Statistics window, 0 at its first day and 1 at its end.
    static func statsPosition(of date: Date, start: Date) -> Double {
        let cal = FitnessLog.calendar
        let whole = statsWindowEnd(start: start).timeIntervalSince(start)
        guard whole > 0 else { return 0 }
        return min(max(cal.startOfDay(for: date).timeIntervalSince(start) / whole, 0), 1)
    }

    static func shortDate(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "MMM d"
        return formatter.string(from: date)
    }

    /// The one scale a stats chart and its axis share, so a label always sits level with the value it names.
    /// Counts (`fromZero`) start at 0 and end on a round number; weights hug the data with at least 2 units of room,
    /// so one weigh-in or a flat week still gets three different labels. The span is always even: the middle label
    /// is a whole number too.
    static func chartScale(for values: [Double?], fromZero: Bool) -> ClosedRange<Double> {
        let known = values.compactMap { $0 }
        if fromZero {
            let top = max(20, ((known.max() ?? 0) / 20).rounded(.up) * 20)
            return 0...top
        }
        guard let minV = known.min(), let maxV = known.max() else { return 0...2 }
        var low = minV.rounded(.down)
        var high = maxV.rounded(.up)
        if high - low < 2 {
            let mid = ((low + high) / 2).rounded()
            low = mid - 1
            high = mid + 1
        }
        if Int(high - low) % 2 != 0 { high += 1 }
        return low...high
    }

    static func axisLabels(for scale: ClosedRange<Double>) -> [String] {
        [scale.upperBound, (scale.upperBound + scale.lowerBound) / 2, scale.lowerBound]
            .map { String(format: "%.0f", $0) }
    }

    // MARK: Calories (estimated)

    /// Strength work with light dumbbells, in METs (the Compendium of Physical Activities puts it at 3.5–6).
    private static let workoutMET = 5.0

    /// Estimated kcal for one finished workout: MET × 3.5 × kg ÷ 200 per minute, over the full workout's length.
    static func workoutCalories(weightKg: Double) -> Double {
        let minutes = WorkoutCatalog.moves.reduce(0) { $0 + $1.duration } / 60
        return workoutMET * 3.5 * weightKg / 200 * minutes
    }

    /// Estimated kcal per week (Monday start) for the last `weeks` weeks, oldest first; this week last.
    static func weeklyCalories(weeks: Int, log: FitnessLog, fallbackKg: Double, today: Date = .now) -> [Double] {
        let cal = FitnessLog.calendar
        guard let thisWeek = cal.dateInterval(of: .weekOfYear, for: today)?.start else { return [] }
        return (0..<weeks).reversed().map { back in
            guard let start = cal.date(byAdding: .weekOfYear, value: -back, to: thisWeek),
                  let end = cal.date(byAdding: .day, value: 7, to: start) else { return 0 }
            let from = FitnessLog.key(for: start), to = FitnessLog.key(for: end)
            return log.workoutDays
                .filter { $0 >= from && $0 < to }
                .reduce(0) { total, day in
                    // The weight logged on or before that day, else the latest known.
                    let kg = log.weights.last { $0.day <= day }?.kg ?? fallbackKg
                    return total + workoutCalories(weightKg: kg)
                }
        }
    }

}

private struct StatsTrendCard: View {
    let title: String
    let value: String
    let unit: String
    let delta: String
    let deltaColor: Color
    let chartColor: Color
    let values: [Double?]
    let startLabel: String
    var goal: Double? = nil
    var goalLabel: String? = nil
    var wholeNumberAxis = false
    /// Where each known value sits across the chart, 0…1; evenly spaced when not given.
    var positions: [Double]? = nil
    /// Under the chart's right edge; today's date unless the points are weeks.
    var endLabel: String = FitnessStats.chartEndLabel
    /// What the change is measured against.
    var deltaCaption = "vs last week"
    /// One per point, shown when it is tapped.
    var pointLabels: [String]? = nil
    /// Leaves the goal's room at the right edge though this chart has no goal, so its last point lines up with the
    /// weight chart's.
    var reservesGoalSpace = false

    init(title: String, value: String, unit: String, delta: String, deltaColor: Color = Theme.fgPositive, chartColor: Color = Theme.coral, values: [Double], startLabel: String, endLabel: String = FitnessStats.chartEndLabel, positions: [Double]? = nil, pointLabels: [String]? = nil, reservesGoalSpace: Bool = false, wholeNumberAxis: Bool = false) {
        self.init(title: title, value: value, unit: unit, delta: delta, deltaColor: deltaColor, chartColor: chartColor, values: values.map { Optional($0) }, startLabel: startLabel, endLabel: endLabel, positions: positions, pointLabels: pointLabels)
        self.wholeNumberAxis = wholeNumberAxis
        self.reservesGoalSpace = reservesGoalSpace
    }

    init(title: String, value: String, unit: String, delta: String, deltaColor: Color = Theme.fgPositive, chartColor: Color = Theme.coral, values: [Double?], startLabel: String, endLabel: String = FitnessStats.chartEndLabel, deltaCaption: String = "vs last week", goal: Double? = nil, goalLabel: String? = nil, positions: [Double]? = nil, pointLabels: [String]? = nil) {
        self.positions = positions
        self.deltaCaption = deltaCaption
        self.pointLabels = pointLabels
        self.endLabel = endLabel
        self.goal = goal
        self.goalLabel = goalLabel
        self.title = title
        self.value = value
        self.unit = unit
        self.delta = delta
        self.deltaColor = deltaColor
        self.chartColor = chartColor
        self.values = values
        self.startLabel = startLabel
    }

    private var scale: ClosedRange<Double> { FitnessStats.chartScale(for: values + [goal], fromZero: wholeNumberAxis) }
    /// The top label carries the unit, so the axis reads on its own ("20 kcal", "67 kg").
    private var ticks: [String] {
        var labels = FitnessStats.axisLabels(for: scale)
        if let top = labels.first { labels[0] = "\(top) \(axisUnit)" }
        return labels
    }
    /// The unit as a bare word: "kcal this week" still marks its axis as kcal.
    private var axisUnit: String { unit.components(separatedBy: " ").first ?? unit }
    /// With a goal, the chart always ends in it: a dashed line from the last weigh-in to the goal at the right edge,
    /// never a level line across the whole chart.
    private var goalAtEnd: Bool { goal != nil }
    private var startIsToday: Bool { startLabel == FitnessStats.chartEndLabel }

    /// Running to the goal: the first day on the left, today's date under today's point, and "Goal" at the edge.
    private var goalAxisLabels: some View {
        GeometryReader { proxy in
            let count = values.compactMap { $0 }.count
            let todayX = WeightTrendChart.xPosition(max(count - 1, 0), count: count, width: proxy.size.width, positions: positions, goalPoint: true)
            ZStack(alignment: .topLeading) {
                Text(count == 1 && startIsToday && goal != nil ? "Today" : startLabel)
                if count > 1 {
                    Text(endLabel)
                        .fixedSize()
                        .alignmentGuide(.leading) { d in
                            -min(max(todayX - d.width / 2, 0), proxy.size.width - d.width)
                        }
                }
                if goal != nil {
                    Text("Goal")
                        .frame(width: proxy.size.width, alignment: .trailing)
                }
            }
            .frame(width: proxy.size.width, alignment: .topLeading)
        }
        .frame(height: 16)
    }
    /// One reading has no span of dates: only today is named under it.
    private var showsStartLabel: Bool { !startLabel.isEmpty && startLabel != endLabel }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(alignment: .bottom, spacing: 4) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(Theme.Text.headline)
                        .foregroundStyle(Theme.fgPrimary)
                    Color.clear.frame(height: 2)
                    HStack(alignment: .firstTextBaseline, spacing: 4) {
                        Text(value)
                            .font(Theme.Text.stat)
                            .foregroundStyle(Theme.fgPrimary)
                            .minimumScaleFactor(0.7)
                            .lineLimit(1)
                        Text(unit)
                            .font(Theme.Text.body)
                            .foregroundStyle(Theme.fgSecondary)
                    }
                }
                Spacer(minLength: 4)
                VStack(alignment: .trailing, spacing: 2) {
                    if !delta.isEmpty {
                        Text(delta)
                            .font(Theme.Text.body)
                            .foregroundStyle(deltaColor)
                        Text(deltaCaption)
                            .font(Theme.Text.body)
                            .foregroundStyle(Theme.fgSecondary)
                    }
                }
                .padding(.bottom, 4)
            }

            HStack(alignment: .top, spacing: Theme.Space.sm) {
                VStack(spacing: 8) {
                    WeightTrendChart(
                        // A lone weigh-in and its way to the goal are coral, as on Home; a trend keeps its own colour.
                        values: values, line: goalAtEnd && values.compactMap { $0 }.count == 1 ? Theme.coral : chartColor, goal: goal,
                        goalAsPoint: goalAtEnd,
                        domain: scale, positions: positions, pointLabels: pointLabels,
                        reservesGoalSpace: reservesGoalSpace
                    )
                        .frame(height: 128)
                        .clipped()
                    if goalAtEnd || reservesGoalSpace {
                        goalAxisLabels
                            .font(Theme.Text.caption)
                            .foregroundStyle(Theme.fgSecondary)
                    } else {
                    HStack {
                        if showsStartLabel {
                            Text(startLabel)
                        }
                        Spacer()
                        if let goalLabel {
                            HStack(spacing: 4) {
                                GoalDash().frame(width: 14, height: 2)
                                Text(goalLabel)
                            }
                            Spacer()
                        }
                        Text(endLabel)
                    }
                    .font(Theme.Text.caption)
                    .foregroundStyle(Theme.fgSecondary)
                    }
                }
                // Each label is centred on the exact height of its value: the chart's 4pt inset, its middle, its foot.
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(Array(ticks.enumerated()), id: \.offset) { index, label in
                        Text(label)
                            .font(Theme.Text.caption)
                            .foregroundStyle(Theme.fgSecondary)
                            .fixedSize()
                            .frame(height: 0)
                        if index < ticks.count - 1 {
                            Spacer(minLength: 0)
                        }
                    }
                }
                .padding(.vertical, 4)
                // One width on every card, so the charts above one another end on the same line.
                .frame(width: 52, height: 128, alignment: .leading)
            }
        }
        .padding(.top, Theme.Space.xl)
        .padding(.horizontal, Theme.Space.xl)
        .padding(.bottom, Theme.Space.xl)
        .background { RoundedRectangle(cornerRadius: Theme.Radius.xl, style: .continuous).fill(Theme.surface).chickenShadow() }
    }
}

private struct WeightSparkline: View {
    let values: [Double]
    /// Where each weigh-in falls by date, 0…1; evenly spaced when not given.
    var positions: [Double]? = nil
    /// When set, the line ends in a dashed run to a goal ring at the right edge, as on Statistics.
    var goal: Double? = nil

    var body: some View {
        GeometryReader { geo in
            let scaled = points(in: geo.size)

            Path { path in
                guard let first = scaled.first else { return }
                path.move(to: first)
                scaled.dropFirst().forEach { path.addLine(to: $0) }
            }
            .stroke(
                .foreground,
                style: StrokeStyle(lineWidth: 1.5, lineCap: .round, lineJoin: .round)
            )

            if let goal, let last = scaled.last {
                let target = point(for: goal, x: geo.size.width - 6, in: geo.size)
                Path { path in
                    path.move(to: last)
                    path.addLine(to: target)
                }
                .stroke(.foreground, style: StrokeStyle(lineWidth: 1.5, lineCap: .round, dash: [3, 6]))
                Circle()
                    .fill(Theme.surface)
                    .overlay { Circle().stroke(.foreground, lineWidth: 1.5) }
                    .frame(width: 8, height: 8)
                    .position(target)
            }

            // Earlier weigh-ins as small dots, the newest as the full-size one.
            ForEach(Array(scaled.dropLast().enumerated()), id: \.offset) { _, point in
                Circle()
                    .fill(.foreground)
                    .frame(width: 4, height: 4)
                    .position(point)
            }

            if let last = scaled.last {
                Circle()
                    .fill(.foreground)
                    .frame(width: 8, height: 8)
                    .position(last)
            }
        }
        .accessibilityHidden(true)
    }

    /// The vertical range: the weights, and the goal when it is drawn.
    private var range: (mid: Double, span: Double) {
        let all = values + (goal.map { [$0] } ?? [])
        let minV = all.min() ?? 0, maxV = all.max() ?? 1
        return ((maxV + minV) / 2, max(maxV - minV, 0.5))
    }

    private func point(for value: Double, x: CGFloat, in size: CGSize) -> CGPoint {
        CGPoint(x: x, y: size.height / 2 - size.height * 0.5 * CGFloat((value - range.mid) / range.span))
    }

    private func points(in size: CGSize) -> [CGPoint] {
        guard values.count > 1 else { return [] }
        let inset: CGFloat = 6
        // Room on the right for the goal ring when there is one.
        let plotW = (size.width - 2 * inset) * (goal != nil ? WeightTrendChart.goalReserve : 1)
        return values.enumerated().map { index, value in
            let share = positions.flatMap { index < $0.count ? CGFloat($0[index]) : nil }
                ?? CGFloat(index) / CGFloat(values.count - 1)
            return point(for: value, x: inset + plotW * share, in: size)
        }
    }
}

/// Today's weight (a dot on the left) and the goal (a ring on the right), joined by the dashed line of the progress
/// sheet, sized like `WeightSparkline` so the card keeps its shape.
private struct WeightGoalSparkline: View {
    let currentKg: Double
    let goalKg: Double

    var body: some View {
        GeometryReader { geo in
            let inset: CGFloat = 6
            let plotH = geo.size.height * 0.5
            let up = goalKg > currentKg
            let start = CGPoint(x: inset, y: geo.size.height / 2 + (up ? plotH / 2 : -plotH / 2))
            let end = CGPoint(x: geo.size.width - inset, y: geo.size.height / 2 + (up ? -plotH / 2 : plotH / 2))

            Path { path in
                path.move(to: start)
                path.addLine(to: end)
            }
            .stroke(.foreground, style: StrokeStyle(lineWidth: 1.5, lineCap: .round, dash: [3, 6]))

            Circle()
                .fill(Theme.surface)
                .overlay { Circle().stroke(.foreground, lineWidth: 1.5) }
                .frame(width: 8, height: 8)
                .position(end)
            Circle()
                .fill(.foreground)
                .frame(width: 8, height: 8)
                .position(start)
        }
        .accessibilityHidden(true)
    }
}

/// Shown right after a weigh-in when a goal is set: the weight, how far it is from the goal, and the recent weights
/// drawn against the goal line.
private struct WeightProgressSheet: View {
    let values: [Double?]
    /// Where each weigh-in falls by date, 0…1; evenly spaced when not given.
    var positions: [Double]? = nil
    let currentKg: Double
    let goalKg: Double
    let unit: String
    let startLabel: String
    let onClose: () -> Void

    private func display(_ kg: Double) -> Double { unit == "lb" ? kg * 2.2046226218 : kg }
    private func formatted(_ kg: Double) -> String { "\(String(format: "%.1f", display(kg))) \(unit)" }

    private var remaining: String {
        let left = display(currentKg) - display(goalKg)
        if abs(left) < 0.05 { return "Goal reached!" }
        let amount = "\(String(format: "%.1f", abs(left))) \(unit)"
        return "\(amount) to your goal"
    }

    /// First weigh-in on the left, "Goal" on the right, and "Today" under today's point, which sits one slot before
    /// the goal (the chart places n weights and the goal on n equal steps).
    private var axisLabels: some View {
        let count = values.compactMap { $0 }.count
        return GeometryReader { proxy in
            let inset: CGFloat = 6
            let plotW = proxy.size.width - 2 * inset
            // Matches the chart: by date when known (kept clear of the goal at the edge), else on even steps.
            let todayX = positions?.last.map { inset + plotW * CGFloat($0) * WeightTrendChart.goalReserve }
                ?? inset + plotW * CGFloat(max(count - 1, 0)) / CGFloat(max(count, 1))
            ZStack(alignment: .topLeading) {
                if count > 1 {
                    Text(startLabel)
                }
                // Centred under today's point but kept inside the row, so a first weigh-in at the left edge
                // doesn't push the row wider and cut "Goal" off on the right.
                Text("Today")
                    .foregroundStyle(Theme.fgPrimary)
                    .fixedSize()
                    .alignmentGuide(.leading) { d in
                        -min(max(todayX - d.width / 2, 0), proxy.size.width - d.width)
                    }
                Text("Goal")
                    .frame(width: proxy.size.width, alignment: .trailing)
            }
            .frame(width: proxy.size.width, alignment: .topLeading)
        }
        .frame(height: 20)
    }

    var body: some View {
        ChickenSheet(title: "Your progress", onClose: onClose) {
            VStack(spacing: 8) {
                WeightTrendChart(
                    values: values,
                    line: Theme.coral,
                    goal: display(goalKg),
                    // "Goal" is written under the point, so the label on it is just the weight.
                    goalLabel: formatted(goalKg),
                    currentLabel: formatted(currentKg),
                    quietGrid: true,
                    goalAsPoint: true,
                    positions: positions
                )
                .frame(height: 140)
                .clipped()
                axisLabels
                    .font(Theme.Text.callout)
                    .foregroundStyle(Theme.fgSecondary)
            }
            .padding(.top, 8)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Your weight is \(formatted(currentKg)), \(remaining). Weight since \(startLabel), with your goal of \(formatted(goalKg))")

            ChickenPrimaryButton(title: "Done") {
                onClose()
            }
            .padding(.top, 28)
        }
    }
}

/// A short dashed stroke, the goal line's key under the chart.
private struct GoalDash: View {
    var body: some View {
        Canvas { context, size in
            var path = Path()
            path.move(to: CGPoint(x: 0, y: size.height / 2))
            path.addLine(to: CGPoint(x: size.width, y: size.height / 2))
            context.stroke(path, with: .color(Theme.fgPrimary.opacity(0.55)), style: StrokeStyle(lineWidth: 1.5, dash: [4, 3]))
        }
        .accessibilityHidden(true)
    }
}

private struct WeightTrendChart: View {
    let values: [Double?]
    let line: Color
    var goal: Double? = nil
    /// Written on the goal line itself, so the chart needs no legend.
    var goalLabel: String? = nil
    /// Only the major grid lines, faint, for small charts where the line should lead.
    var quietGrid = false
    /// The goal is drawn as the chart's last point, reached by a dashed line from today's weight, instead of a line
    /// across the whole chart.
    var goalAsPoint = false
    /// Written beside the last weight point.
    var currentLabel: String? = nil
    /// The value range the chart spans, shared with its axis labels; padded around the data when not given.
    var domain: ClosedRange<Double>? = nil
    /// Where each known value sits across the width, 0…1 (by date); evenly spaced when not given.
    var positions: [Double]? = nil
    /// One label per known value ("Dec 1 · 62.0 kg"); when given, tapping the chart shows the nearest one.
    var pointLabels: [String]? = nil
    /// Lays the points out as if a goal were drawn at the right edge, so this chart's last point lines up with one
    /// that has a goal (calories above weight on Statistics).
    var reservesGoalSpace = false
    @State private var selected: Int?

    init(values: [Double], line: Color = Theme.coral) {
        self.values = values.map { Optional($0) }
        self.line = line
    }

    init(values: [Double?], line: Color = Theme.coral, goal: Double? = nil, goalLabel: String? = nil, currentLabel: String? = nil, quietGrid: Bool = false, goalAsPoint: Bool = false, domain: ClosedRange<Double>? = nil, positions: [Double]? = nil, pointLabels: [String]? = nil, reservesGoalSpace: Bool = false) {
        self.values = values
        self.pointLabels = pointLabels
        self.reservesGoalSpace = reservesGoalSpace
        self.domain = domain
        self.positions = positions
        self.line = line
        self.goal = goal
        self.goalLabel = goalLabel
        self.quietGrid = quietGrid
        self.goalAsPoint = goalAsPoint
        self.currentLabel = currentLabel
    }

    var body: some View {
        Canvas { context, size in
            let known = values.compactMap { $0 }
            let ranged = known + (goal.map { [$0] } ?? [])
            let rawMin = ranged.min() ?? 0
            let rawMax = ranged.max() ?? 1
            // With a weight written beside today's point, leave a label's height of room above and below the line.
            let pad = max((rawMax - rawMin) * (currentLabel != nil ? 0.3 : 0.08), 0.2)
            let minV = domain?.lowerBound ?? rawMin - pad
            let maxV = domain?.upperBound ?? rawMax + pad
            let span = max(maxV - minV, 0.1)
            let goalPoint = goalAsPoint && goal != nil
            let goalLayout = goalPoint || reservesGoalSpace
            // The goal ring (4.5 pt and its stroke) needs a little more room than a dot at the plot's edge.
            let inset: CGFloat = goalLayout ? 6 : 4
            let plotW = size.width - 2 * inset
            let plotH = size.height - 2 * inset
            let weak = Theme.gridWeak
            let strong = Theme.gridStrong
            let cell: CGFloat = 8
            var x: CGFloat = 0
            var col = 0
            while x <= size.width {
                if !quietGrid || col % 4 == 0 {
                    var line = Path()
                    line.move(to: CGPoint(x: x, y: 0))
                    line.addLine(to: CGPoint(x: x, y: size.height))
                    context.stroke(line, with: .color(quietGrid ? weak : (col % 4 == 0 ? strong : weak)), lineWidth: quietGrid ? 1 : (col % 4 == 0 ? 2 : 1))
                }
                x += cell
                col += 1
            }
            var y: CGFloat = 0
            var row = 0
            while y <= size.height {
                if !quietGrid || row % 4 == 0 {
                    var line = Path()
                    line.move(to: CGPoint(x: 0, y: y))
                    line.addLine(to: CGPoint(x: size.width, y: y))
                    context.stroke(line, with: .color(quietGrid ? weak : (row % 4 == 0 ? strong : weak)), lineWidth: quietGrid ? 1 : (row % 4 == 0 ? 2 : 1))
                }
                y += cell
                row += 1
            }

            let plotted: [CGPoint] = known.enumerated().map { index, value in
                CGPoint(
                    x: Self.xPosition(index, count: known.count, width: size.width, positions: positions, goalPoint: goalLayout),
                    y: inset + plotH * (1 - CGFloat((value - minV) / span))
                )
            }
            let points = plotted
            if let goal, !goalPoint {
                let goalY = inset + plotH * (1 - CGFloat((goal - minV) / span))
                var goalLine = Path()
                goalLine.move(to: CGPoint(x: 0, y: goalY))
                goalLine.addLine(to: CGPoint(x: size.width, y: goalY))
                context.stroke(goalLine, with: .color(Theme.fgPrimary.opacity(0.55)), style: StrokeStyle(lineWidth: 1.5, dash: [4, 3]))
                if let goalLabel {
                    let above = goalY > 20
                    Self.drawLabel(
                        Text(goalLabel).font(Theme.Text.caption).foregroundStyle(Theme.fgSecondary),
                        at: CGPoint(x: size.width - 2, y: above ? goalY - 4 : goalY + 4),
                        anchor: above ? .bottomTrailing : .topTrailing,
                        in: &context, bounds: size
                    )
                }
            }

            guard let first = points.first, let last = points.last else { return }

            var fill = Path()
            fill.move(to: CGPoint(x: first.x, y: size.height))
            fill.addLine(to: first)
            points.dropFirst().forEach { fill.addLine(to: $0) }
            fill.addLine(to: CGPoint(x: last.x, y: size.height))
            fill.closeSubpath()
            context.fill(fill, with: .color(line.opacity(0.16)))

            var stroke = Path()
            stroke.move(to: first)
            points.dropFirst().forEach { stroke.addLine(to: $0) }
            context.stroke(stroke, with: .color(line), style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))

            if goalPoint, let goal {
                let target = CGPoint(
                    x: inset + plotW,
                    y: inset + plotH * (1 - CGFloat((goal - minV) / span))
                )
                var dash = Path()
                dash.move(to: last)
                dash.addLine(to: target)
                context.stroke(dash, with: .color(line), style: StrokeStyle(lineWidth: 2, lineCap: .round, dash: [4, 9]))

                let ring = Path(ellipseIn: CGRect(x: target.x - 4.5, y: target.y - 4.5, width: 9, height: 9))
                context.fill(ring, with: .color(Theme.surface))
                context.stroke(ring, with: .color(line), lineWidth: 2)
                if let goalLabel {
                    // Left of the point, level with it, clear of the dashed line rising from the left.
                    Self.drawLabel(
                        Text(goalLabel).font(Theme.Text.callout).foregroundStyle(Theme.fgSecondary),
                        at: CGPoint(x: target.x - 10, y: max(target.y, 10)),
                        anchor: .trailing,
                        in: &context, bounds: size
                    )
                }
            }

            // Every earlier reading is a small dot on the line; the newest keeps the full-size one.
            for point in points.dropLast() {
                context.fill(Path(ellipseIn: CGRect(x: point.x - 2.5, y: point.y - 2.5, width: 5, height: 5)), with: .color(line))
            }
            let dot = Path(ellipseIn: CGRect(x: last.x - 4.5, y: last.y - 4.5, width: 9, height: 9))
            context.fill(dot, with: .color(line))
            if let currentLabel {
                // On the side of the point away from the dashed line to the goal: above it when the line falls, below
                // when it rises. Right of the point when it stands at the left edge (a first weigh-in), else left of it.
                let goalY = goalPoint ? goal.map { inset + plotH * (1 - CGFloat(($0 - minV) / span)) } : nil
                let above = goalY.map { $0 >= last.y } ?? (last.y > 24)
                let nearLeft = last.x < size.width / 2
                Self.drawLabel(
                    Text(currentLabel).font(Theme.Text.row).foregroundStyle(Theme.fgPrimary),
                    at: CGPoint(x: nearLeft ? last.x + 8 : last.x - 4, y: above ? last.y - 8 : last.y + 8),
                    anchor: above ? (nearLeft ? .bottomLeading : .bottomTrailing) : (nearLeft ? .topLeading : .topTrailing),
                    in: &context, bounds: size
                )
            }

            // The tapped point: a ring around it and its date and value above it.
            if let selected, selected < points.count, let pointLabels, selected < pointLabels.count {
                let point = points[selected]
                let ring = Path(ellipseIn: CGRect(x: point.x - 7, y: point.y - 7, width: 14, height: 14))
                context.stroke(ring, with: .color(line), lineWidth: 2)
                let above = point.y > 28
                Self.drawLabel(
                    Text(pointLabels[selected]).font(Theme.Text.callout).foregroundStyle(Theme.fgPrimary),
                    at: CGPoint(x: point.x, y: above ? point.y - 12 : point.y + 12),
                    anchor: above ? .bottom : .top,
                    in: &context, bounds: size
                )
            }
        }
        .overlay {
            if let pointLabels, !pointLabels.isEmpty {
                GeometryReader { geo in
                    Color.clear
                        .contentShape(Rectangle())
                        .onTapGesture { location in
                            let count = values.compactMap { $0 }.count
                            let goalPoint = (goalAsPoint && goal != nil) || reservesGoalSpace
                            let nearest = (0..<count).min { a, b in
                                abs(Self.xPosition(a, count: count, width: geo.size.width, positions: positions, goalPoint: goalPoint) - location.x)
                                    < abs(Self.xPosition(b, count: count, width: geo.size.width, positions: positions, goalPoint: goalPoint) - location.x)
                            }
                            selected = nearest == selected ? nil : nearest
                        }
                }
            }
        }
        .accessibilityHidden(true)
    }

    /// With the goal drawn at the right edge, the dated points use this share of the width, leaving the rest for the
    /// dash to the goal and room for today's date and "Goal" side by side under it.
    static let goalReserve: CGFloat = 0.75

    /// Where the point at `index` of `count` known values sits across a chart `width` wide.
    static func xPosition(_ index: Int, count: Int, width: CGFloat, positions: [Double]?, goalPoint: Bool) -> CGFloat {
        // The goal ring (4.5 pt and its stroke) needs a little more room than a dot at the plot's edge.
        let inset: CGFloat = goalPoint ? 6 : 4
        let plotW = width - 2 * inset
        if let positions, index < positions.count {
            // With the goal at the right edge, dated points keep clear of it so the dash to the goal never stands
            // upright on today's point.
            return inset + plotW * CGFloat(positions[index]) * (goalPoint ? goalReserve : 1)
        }
        // The newest reading is always today, on the right edge, so a single weigh-in sits there too.
        if count == 1 && !goalPoint { return inset + plotW }
        // One more slot on the right for the goal point.
        let slots = max(count - (goalPoint ? 0 : 1), 1)
        return inset + plotW * CGFloat(index) / CGFloat(slots)
    }

    /// Draws a value label on a small patch of the card colour, so grid, goal and trend lines stop at its edge
    /// instead of running through the numbers.
    private static func drawLabel(
        _ text: Text,
        at point: CGPoint,
        anchor: UnitPoint,
        in context: inout GraphicsContext,
        bounds: CGSize
    ) {
        let resolved = context.resolve(text)
        let measured = resolved.measure(in: bounds)
        // Kept inside the canvas, so a label by a point at the edge is never cut off.
        let origin = CGPoint(
            x: min(max(point.x - anchor.x * measured.width, 4), bounds.width - measured.width - 4),
            y: min(max(point.y - anchor.y * measured.height, 1), bounds.height - measured.height - 1)
        )
        let frame = CGRect(origin: origin, size: measured)
        context.fill(
            RoundedRectangle(cornerRadius: 4, style: .continuous).path(in: frame.insetBy(dx: -4, dy: -1)),
            with: .color(Theme.surface)
        )
        context.draw(resolved, in: frame)
    }
}

private struct ExtraGear: Identifiable {
    let id: String
    let title: String
    let icon: String
}

private struct ExtraWorkout: Identifiable {
    let id: String
    let line1: String
    let line2: String
    let image: String
    var video: String? = nil
    var duration: String { WorkoutCatalog.durationLabel(seconds: move.duration) }
    let equipment: [ExtraGear]
    let move: Move

    static let all: [ExtraWorkout] = [
        ExtraWorkout(
            id: "press",
            line1: "Dumbbell",
            line2: "shoulder press",
            image: "ChickenShoulderPress",
            video: "Sequence04",
            equipment: [
                ExtraGear(id: "db", title: "Dumbbells", icon: "IconDumbbells"),
            ],
            move: Move(id: 2, name: "Dumbbell shoulder press", duration: 40, repInterval: 2, media: .video("Sequence04"))
        ),
        ExtraWorkout(
            id: "abs",
            line1: "Abs",
            line2: "",
            image: "ChickenAbs",
            video: "Sequence01",
            equipment: [
                ExtraGear(id: "db", title: "Dumbbells", icon: "IconDumbbells"),
                ExtraGear(id: "mat", title: "Mat", icon: "IconYogaMat"),
            ],
            move: WorkoutCatalog.moves[0]
        ),
    ]
}

/// Local reminders at 9:00 on the chosen workout days; nothing leaves the phone.
enum WorkoutReminders {
    private static let prefix = "workout-reminder-"
    private static let weekdayNumbers = ["Su": 1, "Mo": 2, "Tu": 3, "We": 4, "Th": 5, "Fr": 6, "Sa": 7]

    /// Replaces the scheduled reminders; returns false when the user has not allowed notifications.
    @discardableResult
    static func update(enabled: Bool, days: Set<String>) async -> Bool {
        let center = UNUserNotificationCenter.current()
        let ids = weekdayNumbers.keys.map { prefix + $0 }
        center.removePendingNotificationRequests(withIdentifiers: ids)
        guard enabled else { return true }
        let granted = (try? await center.requestAuthorization(options: [.alert, .sound])) ?? false
        guard granted else { return false }
        for day in days {
            guard let weekday = weekdayNumbers[day] else { continue }
            let content = UNMutableNotificationContent()
            content.title = "Don’t chicken out"
            content.body = "\(WorkoutCatalog.title) is waiting. \(WorkoutCatalog.durationLabel) on the mat."
            content.sound = .default
            var time = DateComponents()
            time.weekday = weekday
            time.hour = 9
            let trigger = UNCalendarNotificationTrigger(dateMatching: time, repeats: true)
            try? await center.add(UNNotificationRequest(identifier: prefix + day, content: content, trigger: trigger))
        }
        return true
    }
}

private enum DayPageKind {
    case train(live: Bool, title: String, image: String)
    case rest(title: String)
}

/// Made-up numbers for Settings → "Test data", so the screens can be looked at full before there is any history.
enum SampleData {
    static let storageKey = "showSampleData"
    static let streak = 5
    /// Estimated kcal per week, oldest first.
    static let weeklyCalories: [Double] = [42, 56, 28, 70, 56, 84, 70, 98]
}

/// The user's choice, in Settings, to feel a tick while scrolling. On unless turned off.
enum ScrollHaptics {
    static let storageKey = "scrollHapticsEnabled"
}

private struct ScrollTickHaptic: ViewModifier {
    @AppStorage(ScrollHaptics.storageKey) private var enabled = true
    var axis: Axis = .vertical
    /// Distance between ticks. `nil` on a horizontal scroller means one tick per page.
    var step: CGFloat? = nil
    var feedback: SensoryFeedback = .impact(flexibility: .soft, intensity: 0.5)
    @State private var lastBucket: Int?
    @State private var userScrolling = false
    @State private var tick = 0

    func body(content: Content) -> some View {
        if #available(iOS 18.0, *) {
            tracked(content)
        } else {
            content
        }
    }

    @available(iOS 18.0, *)
    private func tracked(_ content: Content) -> some View {
        content
            .sensoryFeedback(feedback, trigger: tick)
            .onScrollPhaseChange { _, phase in
                userScrolling = phase != .idle && phase != .animating
            }
            .onScrollGeometryChange(for: Int.self) { geo in
                let distance = axis == .horizontal ? geo.contentOffset.x : geo.contentOffset.y
                let unit = step ?? (axis == .horizontal ? geo.containerSize.width : 48)
                return Int((distance / max(unit, 1)).rounded(.down))
            } action: { _, bucket in
                let previous = lastBucket
                lastBucket = bucket
                guard enabled, userScrolling, let previous, previous != bucket else { return }
                tick += 1
            }
    }
}

extension View {
    fileprivate func scrollTickHaptic(
        axis: Axis = .vertical,
        step: CGFloat? = nil,
        feedback: SensoryFeedback = .impact(flexibility: .soft, intensity: 0.5)
    ) -> some View {
        modifier(ScrollTickHaptic(axis: axis, step: step, feedback: feedback))
    }
}

private struct DayStripScroll: Equatable {
    var offset: CGFloat
    var center: CGFloat
}

private struct DayStripFrame: Equatable {
    var id: String
    var minX: CGFloat
    var maxX: CGFloat
}

private struct DayStripFramesKey: PreferenceKey {
    static var defaultValue: [DayStripFrame] = []
    static func reduce(value: inout [DayStripFrame], nextValue: () -> [DayStripFrame]) {
        value.append(contentsOf: nextValue())
    }
}

private struct HomeDay: Identifiable {
    /// Local calendar day, `yyyy-MM-dd`.
    let id: String
    let label: String
    let dayNumber: String
    let isToday: Bool
    let isPast: Bool
}

#Preview {
    HomeView(session: WorkoutSession(), log: FitnessLog())
}
