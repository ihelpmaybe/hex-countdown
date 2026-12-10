import Foundation

enum StakeStore {
    private static let key = "hex.countdown.snapshot"

    static func load() -> SnapshotCache? {
        guard let data = AppGroup.defaults.data(forKey: key) else { return nil }
        return try? JSONDecoder().decode(SnapshotCache.self, from: data)
    }

    static func save(_ snap: SnapshotCache) {
        if let data = try? JSONEncoder().encode(snap) {
            AppGroup.defaults.set(data, forKey: key)
        }
    }

    static func refreshStatusesLocally(_ snap: SnapshotCache) -> SnapshotCache {
        let day = HexMath.estimateHexDay()
        var copy = snap
        copy.currentDay = day
        copy.stakes = snap.stakes.map { row in
            var r = row
            r.status = HexMath.deriveStatus(
                currentDay: day,
                lockedDay: row.lockedDay,
                stakedDays: row.stakedDays,
                unlockedDay: row.unlockedDay
            )
            return r
        }
        return copy
    }
}
