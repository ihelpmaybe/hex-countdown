import Foundation

struct StakeRow: Codable, Identifiable {
    var stakeId: Int64
    var chain: String
    var address: String
    var lockedDay: Int
    var stakedDays: Int
    var unlockedDay: Int
    var endDay: Int
    var graceEndDay: Int
    var status: HexMath.Status

    var id: String { "\(chain)-\(stakeId)" }
}

struct SnapshotCache: Codable {
    var address: String
    var chain: String
    var currentDay: Int
    var observedAt: String
    var rpcUsed: String
    var stakes: [StakeRow]
}

struct CountdownFace {
    var primary: String
    var unit: String
    var caption: String
    var detail: String
    var urgent: Bool
}

enum NextStake {
    static func face(_ snap: SnapshotCache?, day: Int = HexMath.estimateHexDay()) -> CountdownFace {
        guard let snap else {
            return CountdownFace(
                primary: "—",
                unit: "days",
                caption: "until end",
                detail: "Paste a wallet to track your next HEX maturity (and 14-day grace).",
                urgent: false
            )
        }
        let open = dedupe(snap.stakes.filter { $0.unlockedDay == 0 })
        guard let next = open.min(by: { a, b in
            let ra = rank(a.status)
            let rb = rank(b.status)
            if ra != rb { return ra < rb }
            let ta = (a.status == .late || a.status == .mature) ? a.graceEndDay : a.endDay
            let tb = (b.status == .late || b.status == .mature) ? b.graceEndDay : b.endDay
            return ta < tb
        }) else {
            return CountdownFace(primary: "♥", unit: "", caption: "all clear", detail: "No open HEX stakes on this wallet.", urgent: false)
        }
        let countLine = open.count == 1 ? "1 open stake" : "\(open.count) open stakes"
        switch next.status {
        case .late:
            return CountdownFace(
                primary: "!",
                unit: "",
                caption: "end stake",
                detail: "Grace ended \(HexMath.formatDayDate(next.graceEndDay)) · late penalty ticking · \(countLine)",
                urgent: true
            )
        case .mature:
            let left = max(0, HexMath.daysUntil(next.graceEndDay, currentDay: day))
            return CountdownFace(
                primary: "\(left)",
                unit: "days",
                caption: "grace left",
                detail: "Matured \(HexMath.formatDayDate(next.endDay)) · grace ends \(HexMath.formatDayDate(next.graceEndDay)) · \(countLine)",
                urgent: true
            )
        default:
            let left = max(0, HexMath.daysUntil(next.endDay, currentDay: day))
            return CountdownFace(
                primary: "\(left)",
                unit: "days",
                caption: "until end",
                detail: "Next unlock \(HexMath.formatDayDate(next.endDay)) · then 14-day grace · \(countLine)",
                urgent: false
            )
        }
    }

    private static func rank(_ s: HexMath.Status) -> Int {
        switch s {
        case .late: return 0
        case .mature: return 1
        default: return 2
        }
    }

    private static func dedupe(_ rows: [StakeRow]) -> [StakeRow] {
        var seen = Set<String>()
        return rows.filter { seen.insert($0.id).inserted }
    }
}
