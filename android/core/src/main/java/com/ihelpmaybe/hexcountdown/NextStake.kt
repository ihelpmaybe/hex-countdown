package com.ihelpmaybe.hexcountdown

/** Pick one stake for the cute widget face — prefer Pulse, drop noise. */
object NextStake {
    data class Face(
        val primary: String,
        val unit: String,
        val caption: String,
        val detail: String,
        val urgent: Boolean,
    )

    fun face(snap: SnapshotCache?, day: Int = HexMath.estimateHexDay()): Face {
        if (snap == null) {
            return Face(
                primary = "—",
                unit = "days",
                caption = "until end",
                detail = "Paste a wallet to track your next HEX maturity (and 14-day grace).",
                urgent = false,
            )
        }
        val open = dedupe(snap.stakes.filter { it.unlockedDay == 0 })
        val next = open.minWithOrNull(
            compareBy<StakeRow> {
                when (it.status) {
                    HexMath.Status.LATE -> 0
                    HexMath.Status.MATURE -> 1
                    else -> 2
                }
            }.thenBy {
                when (it.status) {
                    HexMath.Status.LATE, HexMath.Status.MATURE -> it.graceEndDay
                    else -> it.endDay
                }
            },
        ) ?: return Face(
            primary = "♥",
            unit = "",
            caption = "all clear",
            detail = "No open HEX stakes on this wallet.",
            urgent = false,
        )

        val countLine = when (open.size) {
            1 -> "1 open stake"
            else -> "${open.size} open stakes"
        }

        return when (next.status) {
            HexMath.Status.LATE -> Face(
                primary = "!",
                unit = "",
                caption = "end stake",
                detail = "Grace ended ${HexMath.formatDayDate(next.graceEndDay)} · late penalty ticking · $countLine",
                urgent = true,
            )
            HexMath.Status.MATURE -> {
                val left = HexMath.daysUntil(next.graceEndDay, day).coerceAtLeast(0)
                Face(
                    primary = left.toString(),
                    unit = "days",
                    caption = "grace left",
                    detail = "Matured ${HexMath.formatDayDate(next.endDay)} · grace ends ${HexMath.formatDayDate(next.graceEndDay)} · $countLine",
                    urgent = true,
                )
            }
            else -> {
                val left = HexMath.daysUntil(next.endDay, day).coerceAtLeast(0)
                Face(
                    primary = left.toString(),
                    unit = "days",
                    caption = "until end",
                    detail = "Next unlock ${HexMath.formatDayDate(next.endDay)} · then 14-day grace · $countLine",
                    urgent = false,
                )
            }
        }
    }

    /** Same stake id on ETH+PLS → keep Pulse only. */
    fun dedupe(rows: List<StakeRow>): List<StakeRow> {
        val byId = LinkedHashMap<Long, StakeRow>()
        for (row in rows.sortedBy { if (it.chain == "pulsechain") 0 else 1 }) {
            val prev = byId[row.stakeId]
            if (prev == null || (prev.chain != "pulsechain" && row.chain == "pulsechain")) {
                byId[row.stakeId] = row
            }
        }
        return byId.values.toList()
    }
}
