import AppIntents
import Foundation
import UIKit

struct WidgetState: Codable, Equatable {
	var Title = ""
	var Artist = ""
	var IsPlaying = false

	static var Folder: URL? {
		let Names = (Bundle.main.object(forInfoDictionaryKey: "ALTAppGroups") as? [String] ?? []) + ["group.com.sahur.app"]
		return Names.lazy.compactMap { FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: $0) }.first
	}

	static func Read() -> WidgetState {
		guard let Folder, let Data = try? Data(contentsOf: Folder.appendingPathComponent("widget.json")) else {
			return WidgetState()
		}
		return (try? JSONDecoder().decode(WidgetState.self, from: Data)) ?? WidgetState()
	}

	static func Cover() -> UIImage? {
		Folder.flatMap { UIImage(contentsOfFile: $0.appendingPathComponent("widget.jpg").path) }
	}

	func Save() {
		guard let Folder = WidgetState.Folder else {
			return
		}
		try? JSONEncoder().encode(self).write(to: Folder.appendingPathComponent("widget.json"), options: .atomic)
	}

	static func SaveCover(_ Image: UIImage?) {
		guard let File = Folder?.appendingPathComponent("widget.jpg") else {
			return
		}

		guard let Image else {
			try? FileManager.default.removeItem(at: File)
			return
		}

		let Side = CGSize(width: 480, height: 480)
		let Format = UIGraphicsImageRendererFormat()
		Format.scale = 1
		let Small = UIGraphicsImageRenderer(size: Side, format: Format).image { _ in Image.draw(in: CGRect(origin: .zero, size: Side)) }
		try? Small.jpegData(compressionQuality: 0.85)?.write(to: File, options: .atomic)
	}
}

enum WidgetCommands {
	static var Run: ((String) -> Void)?
}

@available(iOS 17.0, *)
struct PlayerIntent: AudioPlaybackIntent {
	static var title: LocalizedStringResource = "Control playback"
	static var isDiscoverable = false

	@Parameter(title: "Action")
	var Action: String

	init() {
		Action = "toggle"
	}

	init(_ Action: String) {
		self.Action = Action
	}

	@MainActor
	func perform() async throws -> some IntentResult {
		for _ in 0..<40 where WidgetCommands.Run == nil {
			try await Task.sleep(nanoseconds: 100_000_000)
		}

		WidgetCommands.Run?(Action)
		return .result()
	}
}
