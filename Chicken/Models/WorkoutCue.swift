import AVFoundation

enum WorkoutCue {
    private static var player: AVAudioPlayer?
    private static var ready = false

    static func prepare() {
        guard !ready else { return }
        ready = true
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .spokenAudio, options: [.mixWithOthers])
        try? session.setActive(true)
    }

    static func stop() {
        player?.stop()
        player = nil
    }

    static func speakSet(_ number: Int) {
        play(resource: "\(number)", subdirectory: "sets")
    }

    static func speakDone() {
        play(resource: "done", subdirectory: "names")
    }

    static func speakCoco() {
        play(resource: "coco", subdirectory: "names", volume: 0.5)
    }

    static func speakName(_ name: String) async {
        prepare()
        let slug = slugify(name)
        guard let url = resourceURL(for: slug, subdirectory: "names") else {
            try? await Task.sleep(for: .milliseconds(350))
            return
        }
        player?.stop()
        player = try? AVAudioPlayer(contentsOf: url)
        player?.volume = 1
        player?.play()
        // Waits for the name to actually finish rather than trusting the file's reported length, which for a
        // compressed clip can come up short and let the first count cut a long name off.
        let started = Date()
        try? await Task.sleep(for: .milliseconds(300))
        while let current = player, current.isPlaying, Date().timeIntervalSince(started) < 5 {
            try? await Task.sleep(for: .milliseconds(50))
        }
        try? await Task.sleep(for: .milliseconds(250))
    }

    private static func play(resource: String, subdirectory: String, volume: Float = 1) {
        prepare()
        guard let url = resourceURL(for: resource, subdirectory: subdirectory) else { return }
        player?.stop()
        player = try? AVAudioPlayer(contentsOf: url)
        player?.volume = volume
        player?.play()
    }

    private static func resourceURL(for resource: String, subdirectory: String) -> URL? {
        for ext in ["m4a", "mp3", "wav"] {
            if let found = Bundle.main.url(forResource: resource, withExtension: ext, subdirectory: subdirectory) {
                return found
            }
        }
        return nil
    }

    private static func slugify(_ name: String) -> String {
        name.lowercased()
            .split(whereSeparator: { !$0.isLetter && !$0.isNumber })
            .joined(separator: "-")
    }
}
