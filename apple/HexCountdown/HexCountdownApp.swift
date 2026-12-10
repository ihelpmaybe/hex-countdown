import SwiftUI

@main
struct HexCountdownApp: App {
    var body: some Scene {
        WindowGroup {
            CountdownRootView()
                .preferredColorScheme(.dark)
        }
    }
}

struct CountdownRootView: View {
    @State private var wallet = ""
    @State private var snap: SnapshotCache? = StakeStore.load().map { StakeStore.refreshStatusesLocally($0) }
    @State private var status = "Paste a HEX wallet (0x…)."
    @State private var busy = false

    var body: some View {
        NavigationStack {
            let face = NextStake.face(snap)
            List {
                Section("Headline") {
                    HStack(alignment: .firstTextBaseline, spacing: 6) {
                        Text(face.primary)
                            .font(.system(size: 44, weight: .bold, design: .rounded))
                            .foregroundStyle(face.urgent ? Color.red : Color.primary)
                        Text(face.unit)
                            .font(.title3)
                            .foregroundStyle(.secondary)
                    }
                    Text(face.caption)
                        .foregroundStyle(face.urgent ? Color.red : Color.pink)
                    Text(face.detail)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
                Section("Wallet") {
                    TextField("0x…", text: $wallet)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    Button("Refresh stakes") { Task { await refresh() } }
                        .disabled(busy || wallet.trimmingCharacters(in: .whitespaces).isEmpty)
                }
                if let snap {
                    Section("Open stakes (\(snap.stakes.filter { $0.unlockedDay == 0 }.count))") {
                        ForEach(snap.stakes.filter { $0.unlockedDay == 0 }.prefix(20)) { row in
                            VStack(alignment: .leading, spacing: 2) {
                                Text("#\(row.stakeId) · \(row.chain)")
                                    .font(.headline)
                                Text("End \(HexMath.formatDayDate(row.endDay)) · grace \(HexMath.formatDayDate(row.graceEndDay)) · \(row.status.rawValue)")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                }
                Section {
                    Text(status).font(.footnote).foregroundStyle(.secondary)
                    Text("Add the Hex Countdown widget from the home screen. Unofficial. Not financial advice.")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
            }
            .navigationTitle("Hex Countdown")
        }
        .onAppear {
            if let a = snap?.address { wallet = a }
        }
    }

    private func refresh() async {
        busy = true
        defer { busy = false }
        do {
            let loaded = try await HexRpc.loadOpenStakes(address: wallet)
            snap = loaded
            StakeStore.save(loaded)
            status = "Loaded \(loaded.stakes.filter { $0.unlockedDay == 0 }.count) open stakes · day \(loaded.currentDay)."
        } catch {
            status = error.localizedDescription
        }
    }
}
