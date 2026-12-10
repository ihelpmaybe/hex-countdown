import Foundation

enum HexRpc {
    static let hex = "0x2b591e99afE9f32eAA6214f7B7629768c40Eeb39"
    private static let selCurrentDay = "5c9302c9"
    private static let selStakeCount = "33060d90"
    private static let selStakeLists = "2607443b"

    private static let rpcs: [String: [String]] = [
        "pulsechain": [
            "https://rpc.pulsechain.com",
            "https://pulsechain.publicnode.com",
        ],
        "ethereum": [
            "https://ethereum.publicnode.com",
            "https://cloudflare-eth.com",
        ],
    ]

    static func loadOpenStakes(address: String, chains: [String] = ["pulsechain", "ethereum"]) async throws -> SnapshotCache {
        let normalized = try normalizeAddress(address)
        var all: [StakeRow] = []
        var day = HexMath.estimateHexDay()
        var rpcUsed = ""
        var chainUsed = chains.first ?? "pulsechain"

        for chain in chains {
            guard let urls = rpcs[chain] else { continue }
            for rpc in urls {
                do {
                    let d = try await readCurrentDay(rpc: rpc)
                    let count = try await readStakeCount(rpc: rpc, address: normalized)
                    var rows: [StakeRow] = []
                    if count > 0 {
                        for i in 0..<count {
                            guard let raw = try await readStakeLists(rpc: rpc, address: normalized, index: i) else { continue }
                            if raw.unlockedDay > 0 { continue }
                            let status = HexMath.deriveStatus(
                                currentDay: d,
                                lockedDay: raw.lockedDay,
                                stakedDays: raw.stakedDays,
                                unlockedDay: raw.unlockedDay
                            )
                            rows.append(
                                StakeRow(
                                    stakeId: raw.stakeId,
                                    chain: chain,
                                    address: normalized,
                                    lockedDay: raw.lockedDay,
                                    stakedDays: raw.stakedDays,
                                    unlockedDay: raw.unlockedDay,
                                    endDay: HexMath.endDay(lockedDay: raw.lockedDay, stakedDays: raw.stakedDays),
                                    graceEndDay: HexMath.graceEndDay(lockedDay: raw.lockedDay, stakedDays: raw.stakedDays),
                                    status: status
                                )
                            )
                        }
                    }
                    all.append(contentsOf: rows)
                    day = d
                    rpcUsed = rpc
                    chainUsed = chain
                    break
                } catch {
                    continue
                }
            }
        }

        let iso = ISO8601DateFormatter().string(from: Date())
        return SnapshotCache(
            address: normalized,
            chain: chainUsed,
            currentDay: day,
            observedAt: iso,
            rpcUsed: rpcUsed.isEmpty ? "none" : rpcUsed,
            stakes: all.sorted { a, b in
                if a.endDay != b.endDay { return a.endDay < b.endDay }
                return a.stakeId < b.stakeId
            }
        )
    }

    static func normalizeAddress(_ raw: String) throws -> String {
        let t = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        let re = try! NSRegularExpression(pattern: "^0x[a-fA-F0-9]{40}$")
        let r = NSRange(t.startIndex..., in: t)
        guard re.firstMatch(in: t, range: r) != nil else {
            throw HexError.message("Need a 0x wallet address")
        }
        return t.lowercased()
    }

    private struct RawStake {
        var stakeId: Int64
        var lockedDay: Int
        var stakedDays: Int
        var unlockedDay: Int
    }

    private static func readCurrentDay(rpc: String) async throws -> Int {
        let hex = try await ethCall(rpc: rpc, to: Self.hex, data: "0x\(selCurrentDay)")
        return Int(decodeUint(hex))
    }

    private static func readStakeCount(rpc: String, address: String) async throws -> Int {
        let data = "0x\(selStakeCount)" + padAddress(address)
        let hex = try await ethCall(rpc: rpc, to: Self.hex, data: data)
        return max(0, Int(decodeUint(hex)))
    }

    private static func readStakeLists(rpc: String, address: String, index: Int) async throws -> RawStake? {
        let data = "0x\(selStakeLists)" + padAddress(address) + padUint(UInt64(index))
        var hex = try await ethCall(rpc: rpc, to: Self.hex, data: data)
        if hex.hasPrefix("0x") { hex = String(hex.dropFirst(2)) }
        guard hex.count >= 64 * 7 else { return nil }
        let words = stride(from: 0, to: hex.count, by: 64).map { i -> String in
            let start = hex.index(hex.startIndex, offsetBy: i)
            let end = hex.index(start, offsetBy: 64, limitedBy: hex.endIndex) ?? hex.endIndex
            return String(hex[start..<end])
        }
        guard words.count >= 6 else { return nil }
        return RawStake(
            stakeId: Int64(decodeUint("0x" + words[0])),
            lockedDay: Int(decodeUint("0x" + words[3])),
            stakedDays: Int(decodeUint("0x" + words[4])),
            unlockedDay: Int(decodeUint("0x" + words[5]))
        )
    }

    private static func ethCall(rpc: String, to: String, data: String) async throws -> String {
        let body = """
        {"jsonrpc":"2.0","method":"eth_call","params":[{"to":"\(to)","data":"\(data)"},"latest"],"id":1}
        """
        var req = URLRequest(url: URL(string: rpc)!, timeoutInterval: 20)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue("HexCountdown/0.3-ios", forHTTPHeaderField: "User-Agent")
        req.httpBody = body.data(using: .utf8)
        let (respData, resp) = try await URLSession.shared.data(for: req)
        let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
        guard (200...299).contains(code) else { throw HexError.message("HTTP \(code)") }
        let json = try JSONSerialization.jsonObject(with: respData) as? [String: Any] ?? [:]
        if let err = json["error"] as? [String: Any] {
            throw HexError.message((err["message"] as? String) ?? "RPC error")
        }
        guard let result = json["result"] as? String else { throw HexError.message("Bad RPC result") }
        return result
    }

    private static func padAddress(_ address: String) -> String {
        let hex = address.lowercased().replacingOccurrences(of: "0x", with: "")
        return String(repeating: "0", count: max(0, 64 - hex.count)) + hex
    }

    private static func padUint(_ n: UInt64) -> String {
        String(format: "%064llx", n)
    }

    private static func decodeUint(_ hexIn: String) -> UInt64 {
        var h = hexIn.lowercased()
        if h.hasPrefix("0x") { h = String(h.dropFirst(2)) }
        h = String(h.drop(while: { $0 == "0" }))
        if h.isEmpty { return 0 }
        return UInt64(h, radix: 16) ?? 0
    }
}

enum HexError: LocalizedError {
    case message(String)
    var errorDescription: String? {
        switch self {
        case .message(let m): return m
        }
    }
}
