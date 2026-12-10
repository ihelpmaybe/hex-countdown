import SwiftUI
import WidgetKit

struct CountdownEntry: TimelineEntry {
    let date: Date
    let face: CountdownFace
}

struct CountdownProvider: TimelineProvider {
    func placeholder(in context: Context) -> CountdownEntry {
        CountdownEntry(date: Date(), face: NextStake.face(nil))
    }

    func getSnapshot(in context: Context, completion: @escaping (CountdownEntry) -> Void) {
        let snap = StakeStore.load().map { StakeStore.refreshStatusesLocally($0) }
        completion(CountdownEntry(date: Date(), face: NextStake.face(snap)))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<CountdownEntry>) -> Void) {
        let snap = StakeStore.load().map { StakeStore.refreshStatusesLocally($0) }
        let entry = CountdownEntry(date: Date(), face: NextStake.face(snap))
        // Local day math only — no background RPC. Next paint ~ midnight UTC-ish + hourly refresh.
        let next = Calendar.current.date(byAdding: .hour, value: 1, to: Date()) ?? Date().addingTimeInterval(3600)
        completion(Timeline(entries: [entry], policy: .after(next)))
    }
}

struct HexCountdownWidgetView: View {
    var entry: CountdownEntry

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("HEX")
                .font(.caption.weight(.bold))
                .foregroundStyle(Color(red: 1, green: 0.45, blue: 0.1))
            HStack(alignment: .firstTextBaseline, spacing: 4) {
                Text(entry.face.primary)
                    .font(.system(size: 36, weight: .bold, design: .rounded))
                    .foregroundStyle(entry.face.urgent ? Color.red : Color.primary)
                Text(entry.face.unit)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Text(entry.face.caption)
                .font(.caption)
                .foregroundStyle(entry.face.urgent ? Color.red : Color.pink)
            Text(entry.face.detail)
                .font(.caption2)
                .foregroundStyle(.secondary)
                .lineLimit(3)
        }
        .padding(12)
        .containerBackground(for: .widget) {
            Color.black
        }
    }
}

@main
struct HexCountdownWidgetBundle: WidgetBundle {
    var body: some Widget {
        HexCountdownWidget()
    }
}

struct HexCountdownWidget: Widget {
    let kind = "HexCountdownWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: CountdownProvider()) { entry in
            HexCountdownWidgetView(entry: entry)
        }
        .configurationDisplayName("Hex Countdown")
        .description("Days to HEX stake end and 14-day grace.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
