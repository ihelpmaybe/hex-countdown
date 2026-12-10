package com.ihelpmaybe.hexcountdown

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object StakeStore {
    private const val PREFS = "hex_countdown"
    private const val KEY = "snapshot_v1"

    fun load(context: Context): SnapshotCache? {
        val raw = prefs(context).getString(KEY, null) ?: return null
        return runCatching { parse(raw) }.getOrNull()
    }

    fun save(context: Context, snap: SnapshotCache) {
        prefs(context).edit().putString(KEY, encode(snap)).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
    }

    /** Recompute status from local HEX day — no RPC. */
    fun refreshStatusesLocally(snap: SnapshotCache): SnapshotCache {
        val day = HexMath.estimateHexDay()
        val stakes = snap.stakes.map { s ->
            s.copy(
                status = HexMath.deriveStatus(day, s.lockedDay, s.stakedDays, s.unlockedDay),
            )
        }
        return snap.copy(currentDay = day, stakes = stakes)
    }

    fun nextAction(snap: SnapshotCache): StakeRow? {
        val day = HexMath.estimateHexDay()
        return snap.stakes
            .filter { it.unlockedDay == 0 }
            .minByOrNull { row ->
                when (row.status) {
                    HexMath.Status.LATE, HexMath.Status.MATURE -> 0
                    else -> HexMath.daysUntil(row.endDay, day).coerceAtLeast(0) + 1_000_000
                }.let { urgency ->
                    // prefer soonest grace/end among urgent
                    urgency * 10_000L + row.endDay
                }
            }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun toJson(snap: SnapshotCache): String = encode(snap)

    fun fromJson(raw: String): SnapshotCache = parse(raw)

    private fun encode(snap: SnapshotCache): String {
        val arr = JSONArray()
        snap.stakes.forEach { s ->
            arr.put(
                JSONObject()
                    .put("stakeId", s.stakeId)
                    .put("chain", s.chain)
                    .put("address", s.address)
                    .put("lockedDay", s.lockedDay)
                    .put("stakedDays", s.stakedDays)
                    .put("unlockedDay", s.unlockedDay)
                    .put("endDay", s.endDay)
                    .put("graceEndDay", s.graceEndDay)
                    .put("status", s.status.name),
            )
        }
        return JSONObject()
            .put("address", snap.address)
            .put("chain", snap.chain)
            .put("currentDay", snap.currentDay)
            .put("observedAt", snap.observedAt)
            .put("rpcUsed", snap.rpcUsed)
            .put("stakes", arr)
            .toString()
    }

    private fun parse(raw: String): SnapshotCache {
        val obj = JSONObject(raw)
        val arr = obj.getJSONArray("stakes")
        val stakes = ArrayList<StakeRow>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            stakes.add(
                StakeRow(
                    stakeId = s.getLong("stakeId"),
                    chain = s.getString("chain"),
                    address = s.getString("address"),
                    lockedDay = s.getInt("lockedDay"),
                    stakedDays = s.getInt("stakedDays"),
                    unlockedDay = s.getInt("unlockedDay"),
                    endDay = s.getInt("endDay"),
                    graceEndDay = s.getInt("graceEndDay"),
                    status = runCatching {
                        HexMath.Status.valueOf(s.getString("status"))
                    }.getOrDefault(HexMath.Status.ACTIVE),
                ),
            )
        }
        return SnapshotCache(
            address = obj.getString("address"),
            chain = obj.getString("chain"),
            currentDay = obj.getInt("currentDay"),
            observedAt = obj.getString("observedAt"),
            rpcUsed = obj.optString("rpcUsed", ""),
            stakes = stakes,
        )
    }
}
