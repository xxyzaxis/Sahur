import SwiftUI
import WidgetKit

struct PlayerEntry: TimelineEntry {
	let date: Date
	let State: WidgetState
	let Cover: UIImage?
}

struct PlayerProvider: TimelineProvider {
	func placeholder(in context: Context) -> PlayerEntry {
		PlayerEntry(date: Date(), State: WidgetState(Title: "Сахур", Artist: "", IsPlaying: false), Cover: nil)
	}

	func getSnapshot(in context: Context, completion: @escaping (PlayerEntry) -> Void) {
		completion(PlayerEntry(date: Date(), State: WidgetState.Read(), Cover: WidgetState.Cover()))
	}

	func getTimeline(in context: Context, completion: @escaping (Timeline<PlayerEntry>) -> Void) {
		getSnapshot(in: context) { completion(Timeline(entries: [$0], policy: .never)) }
	}
}

struct PlayerWidgetView: View {
	let Entry: PlayerEntry
	@Environment(\.widgetFamily) private var Family

	private var Title: String { Entry.State.Title.isEmpty ? "Сахур" : Entry.State.Title }

	private var Tone: Color {
		guard let Image = Entry.Cover?.cgImage else {
			return Color(red: 0.08, green: 0.09, blue: 0.1)
		}

		var Pixel = [UInt8](repeating: 0, count: 4)
		let Space = CGColorSpaceCreateDeviceRGB()
		let Board = CGContext(data: &Pixel, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4, space: Space, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)
		Board?.interpolationQuality = .medium
		Board?.draw(Image, in: CGRect(x: 0, y: 0, width: 1, height: 1))

		var (Hue, Saturation, Brightness): (CGFloat, CGFloat, CGFloat) = (0, 0, 0)
		UIColor(red: CGFloat(Pixel[0]) / 255, green: CGFloat(Pixel[1]) / 255, blue: CGFloat(Pixel[2]) / 255, alpha: 1).getHue(&Hue, saturation: &Saturation, brightness: &Brightness, alpha: nil)
		return Color(hue: Hue, saturation: min(Saturation * 1.1, 0.62), brightness: min(max(Brightness, 0.2), 0.36))
	}

	var body: some View {
		switch Family {
		case .accessoryCircular:
			ZStack {
				AccessoryWidgetBackground()
				Image(systemName: Entry.State.IsPlaying ? "waveform" : "play.fill").font(.title2)
			}
			.modifier(Backdrop(Tone: .clear))
		case .accessoryRectangular:
			VStack(alignment: .leading, spacing: 1) {
				Label("Сахур", systemImage: "waveform").font(.caption2)
				Text(Title).font(.headline).lineLimit(1)
				Text(Entry.State.Artist).font(.caption).lineLimit(1)
			}
			.frame(maxWidth: .infinity, alignment: .leading)
			.modifier(Backdrop(Tone: .clear))
		case .systemSmall:
			VStack(alignment: .leading, spacing: 0) {
				HStack(alignment: .top) {
					Art(Side: 62)
					Spacer()
					Control("toggle", Entry.State.IsPlaying ? "pause.fill" : "play.fill", 34, true)
				}
				Spacer(minLength: 8)
				Names
			}
			.modifier(Backdrop(Tone: Tone))
		default:
			HStack(spacing: 14) {
				Art(Side: 112)
				VStack(alignment: .leading, spacing: 0) {
					Names
					Spacer(minLength: 6)
					HStack(spacing: 6) {
						Control("previous", "backward.end.fill", 40, false)
						Control("toggle", Entry.State.IsPlaying ? "pause.fill" : "play.fill", 44, true)
						Control("next", "forward.end.fill", 40, false)
					}
				}
				.frame(maxWidth: .infinity, alignment: .leading)
			}
			.frame(maxHeight: 112)
			.modifier(Backdrop(Tone: Tone))
		}
	}

	private var Names: some View {
		VStack(alignment: .leading, spacing: 2) {
			Text(Title).font(.system(size: 15, weight: .bold)).foregroundColor(.white).lineLimit(Family == .systemSmall ? 1 : 2)
			Text(Entry.State.Artist).font(.system(size: 13)).foregroundColor(.white.opacity(0.74)).lineLimit(1)
		}
	}

	private func Art(Side: CGFloat) -> some View {
		Group {
			if let Cover = Entry.Cover {
				Image(uiImage: Cover).resizable().scaledToFill()
			} else {
				ZStack {
					Color.white.opacity(0.08)
					Image(systemName: "music.note").font(.system(size: Side * 0.34)).foregroundColor(.white.opacity(0.6))
				}
			}
		}
		.frame(width: Side, height: Side)
		.clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
	}

	@ViewBuilder
	private func Control(_ Action: String, _ Symbol: String, _ Side: CGFloat, _ IsRound: Bool) -> some View {
		let Face = Image(systemName: Symbol)
			.font(.system(size: Side * 0.42, weight: .bold))
			.foregroundColor(IsRound ? .black : .white)
			.frame(width: Side, height: Side)
			.background(Circle().fill(IsRound ? Color.white : Color.clear))

		if #available(iOS 17.0, *) {
			Button(intent: PlayerIntent(Action)) { Face }.buttonStyle(.plain)
		} else {
			Face
		}
	}
}

struct Backdrop: ViewModifier {
	let Tone: Color

	func body(content: Content) -> some View {
		if #available(iOS 17.0, *) {
			content.containerBackground(Tone, for: .widget)
		} else {
			content.padding(Tone == .clear ? 0 : 16).frame(maxWidth: .infinity, maxHeight: .infinity).background(Tone)
		}
	}
}

@main
struct SahurWidget: Widget {
	var body: some WidgetConfiguration {
		StaticConfiguration(kind: "SahurPlayer", provider: PlayerProvider()) { PlayerWidgetView(Entry: $0) }
			.configurationDisplayName("Сахур")
			.description("What's playing, with its controls")
			.supportedFamilies([.systemSmall, .systemMedium, .accessoryCircular, .accessoryRectangular])
	}
}
