import SwiftUI
import UIKit

struct RootView: View {
    @State private var session = WorkoutSession()
    @State private var log = FitnessLog()
    @State private var showSplash = true
    /// Onboarding shows once, on the first launch, after the splash.
    @AppStorage("onboardingDone") private var onboardingDone = false

    var body: some View {
        phaseStack
            .animation(.spring(duration: 0.5, bounce: 0.08), value: session.currentIndex)
            .animation(session.phase == .countdown ? nil : .spring(duration: 0.5, bounce: 0.08), value: session.phase)
            .animation(.easeInOut(duration: 0.45), value: showSplash)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background { rootBackground }
            .overlay {
                HomeBar()
                    .ignoresSafeArea()
            }
            .task { await runSplash() }
            .onChange(of: session.phase) { _, phase in
                if phase == .complete { log.recordWorkout() }
                keepScreenAwake(phase)
            }
            .onAppear { keepScreenAwake(session.phase) }
    }

    private var phaseStack: some View {
        ZStack {
            switch session.phase {
            case .home:
                if onboardingDone {
                    HomeView(session: session, log: log)
                        .transition(.asymmetric(
                            insertion: .move(edge: .leading).combined(with: .opacity),
                            removal: .identity
                        ))
                } else {
                    OnboardingView(log: log) {
                        withAnimation(.easeInOut(duration: 0.35)) { onboardingDone = true }
                    }
                    .transition(.opacity)
                }
            case .countdown:
                CountdownView(session: session)
                    .background { BoilingPaperBackground() }
                    .transition(.asymmetric(insertion: .identity, removal: .opacity))
                    .zIndex(2)
            case .workout:
                WorkoutView(session: session)
                    .transition(.asymmetric(
                        insertion: .move(edge: .trailing).combined(with: .opacity),
                        removal: .move(edge: .leading).combined(with: .opacity)
                    ))
            case .complete:
                CompletionView(onRestart: {
                    withAnimation(.spring(duration: 0.5, bounce: 0.08)) {
                        session.restart()
                    }
                })
                // Fades out in place while home slides in from the left; sliding it left too made both screens
                // travel the same way, so home looked like it was pushing the chicken off.
                .transition(.asymmetric(
                    insertion: .move(edge: .trailing).combined(with: .opacity),
                    removal: .opacity
                ))
            }

            if showSplash {
                SplashView(beforeOnboarding: !onboardingDone)
                    .transition(.opacity)
                    .zIndex(10)
            }
        }
    }

    @ViewBuilder
    private var rootBackground: some View {
        if session.phase != .home {
            // From the countdown to the finish the paper grain boils, as it does behind the chicken on home.
            BoilingPaperBackground()
        } else {
            PaperBackground()
        }
    }

    private func keepScreenAwake(_ phase: WorkoutSession.Phase) {
        UIApplication.shared.isIdleTimerDisabled = phase == .countdown || phase == .workout
    }

    private func runSplash() async {
        async let voice: Void = playLaunchVoice()
        async let away: Void = dismissSplash()
        _ = await (voice, away)
    }

    /// Says “Coco” once the app is actually on screen. Launch-time audio is otherwise dropped.
    private func playLaunchVoice() async {
        while UIApplication.shared.applicationState != .active, !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(50))
        }
        guard !Task.isCancelled, session.soundsEnabled else { return }
        try? await Task.sleep(for: .milliseconds(1280))
        guard !Task.isCancelled, session.soundsEnabled, UIApplication.shared.applicationState == .active else { return }
        WorkoutCue.speakCoco()
    }

    private func dismissSplash() async {
        try? await Task.sleep(for: .milliseconds(2000))
        let leave = UIImpactFeedbackGenerator(style: .soft)
        leave.impactOccurred(intensity: 0.55)
        withAnimation(.easeInOut(duration: 0.45)) {
            showSplash = false
        }
    }
}

#Preview {
    RootView()
}

private struct HomeBar: View {
    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 0)
            Capsule()
                .fill(Color.black)
                .frame(width: 140, height: 5)
                .frame(maxWidth: .infinity, alignment: .center)
                .padding(.bottom, 8)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

private struct SplashView: View {
    /// First launch: the chicken takes the welcome screen's spot instead of the centre.
    var beforeOnboarding = false
    @State private var popped = false

    var body: some View {
        Group {
            if beforeOnboarding {
                // On the very first launch the chicken already stands where the welcome screen puts it, so the splash
                // fades into onboarding without the chicken moving.
                WelcomeChicken()
                    .scaleEffect(popped ? 1 : 0.86)
                    .padding(.top, WelcomeChicken.topInset)
                    .padding(.horizontal, Theme.Space.gutter)
                    .frame(maxWidth: 480)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            } else {
                VStack(spacing: 20) {
                    ChickenMediaView(media: .video("SequenceAbs"), isPlaying: true)
                        .frame(width: 288, height: 336)
                        .offset(x: -34)
                        .scaleEffect(popped ? 1 : 0.86)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .background { PaperBackground() }
        .onAppear {
            withAnimation(.spring(duration: 0.7, bounce: 0.18)) {
                popped = true
            }
        }
        .task { await playOpenHaptic() }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Fit Coco")
    }

    /// Plays only after the app is active. Impacts in the first moments of launch are dropped.
    private func playOpenHaptic() async {
        while UIApplication.shared.applicationState != .active, !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(50))
        }
        guard !Task.isCancelled else { return }
        let opened = UIImpactFeedbackGenerator(style: .medium)
        opened.prepare()
        try? await Task.sleep(for: .milliseconds(350))
        guard !Task.isCancelled, UIApplication.shared.applicationState == .active else { return }
        opened.impactOccurred(intensity: 1)
        try? await Task.sleep(for: .milliseconds(80))
        guard !Task.isCancelled, UIApplication.shared.applicationState == .active else { return }
        opened.impactOccurred(intensity: 0.75)
    }
}

private struct CountdownView: View {
    let session: WorkoutSession
    @State private var count = 3
    @State private var runID = UUID()

    var body: some View {
        Text("\(count)")
            .font(Theme.Text.countdown)
            .foregroundStyle(Theme.fgPrimary)
            .id(count)
            .transition(.asymmetric(
                insertion: .scale(scale: 0.55).combined(with: .opacity),
                removal: .scale(scale: 1.18).combined(with: .opacity)
            ))
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .animation(.frameByFrame(.spring(duration: 0.38, bounce: 0.18)), value: count)
            .task(id: runID) {
                for n in [3, 2, 1] {
                    withAnimation(.frameByFrame(.spring(duration: 0.38, bounce: 0.18))) {
                        count = n
                    }
                    if session.soundsEnabled {
                        WorkoutCue.speakSet(n)
                    }
                    try? await Task.sleep(for: .seconds(1))
                    guard !Task.isCancelled else { return }
                }
                withAnimation(.spring(duration: 0.5, bounce: 0.08)) {
                    session.startWorkout()
                }
            }
            .accessibilityLabel("Countdown \(count)")
    }
}
