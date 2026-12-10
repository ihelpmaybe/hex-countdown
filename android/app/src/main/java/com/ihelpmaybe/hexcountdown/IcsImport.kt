package com.ihelpmaybe.hexcountdown

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.regex.Pattern

/** Import HEX Watch maturity .ics → open stake rows (end day + optional grace). */
object IcsImport {
    private val DTSTART_DAY = Pattern.compile(
        "(?im)^DTSTART(?:;VALUE=DATE)?:(\\d{8})",
    )
    private val DTSTART_UTC = Pattern.compile(
        "(?im)^DTSTART(?:;[^:]*)?:(\\d{8})T",
    )
    private val SUMMARY = Pattern.compile("(?im)^SUMMARY:(.+)$")
    private val DESCRIPTION = Pattern.compile("(?im)^DESCRIPTION:([\\s\\S]*?)(?=\\r?\\n[A-Z][A-Z0-9-]+:|\\r?\\nEND:VEVENT)")
    private val STAKE_ID = Pattern.compile("(?i)stake\\s*#?\\s*(\\d+)|id\\s*(\\d{1,12})")
    private val ADDR = Pattern.compile("(0x[a-fA-F0-9]{40})")
    private val CHAIN = Pattern.compile("(?i)\\b(pulsechain|ethereum|pls|eth)\\b")

    fun parse(icsText: String): List<StakeRow> {
        val blocks = icsText.split("BEGIN:VEVENT").drop(1)
        val byStake = LinkedHashMap<String, MutableStake>()
        val today = HexMath.estimateHexDay()
        for (block in blocks) {
            val body = block.substringBefore("END:VEVENT")
            val day = parseDay(body) ?: continue
            val summary = match(SUMMARY, body)?.trim().orEmpty()
            val desc = unfold(match(DESCRIPTION, body).orEmpty())
            val blob = "$summary\n$desc"
            val isGrace = summary.contains("grace", ignoreCase = true) ||
                desc.contains("grace", ignoreCase = true) ||
                desc.contains("late penalty", ignoreCase = true)
            val stakeId = STAKE_ID.matcher(blob).let { m ->
                if (m.find()) (m.group(1) ?: m.group(2))?.toLongOrNull() else null
            } ?: day.toLong()
            val address = ADDR.matcher(blob).let { m ->
                if (m.find()) m.group(1).lowercase(Locale.US) else "0ximported000000000000000000000000000001"
            }
            val chainRaw = CHAIN.matcher(blob).let { m -> if (m.find()) m.group(1) else "pulsechain" }
            val chain = when (chainRaw.lowercase(Locale.US)) {
                "eth", "ethereum" -> "ethereum"
                else -> "pulsechain"
            }
            val key = "$chain:$address:$stakeId"
            val row = byStake.getOrPut(key) {
                MutableStake(stakeId, chain, address, endDay = null, graceEndDay = null)
            }
            if (isGrace) row.graceEndDay = day else row.endDay = day
        }
        return byStake.values.mapNotNull { m ->
            val end = m.endDay ?: return@mapNotNull null
            val grace = m.graceEndDay ?: (end + HexMath.LATE_PENALTY_GRACE_DAYS)
            val locked = (end - 1).coerceAtLeast(0)
            val status = HexMath.deriveStatus(today, locked, end - locked, 0)
            StakeRow(
                stakeId = m.stakeId,
                chain = m.chain,
                address = m.address,
                lockedDay = locked,
                stakedDays = end - locked,
                unlockedDay = 0,
                endDay = end,
                graceEndDay = grace,
                status = status,
            )
        }.sortedBy { it.endDay }
    }

    private data class MutableStake(
        val stakeId: Long,
        val chain: String,
        val address: String,
        var endDay: Int?,
        var graceEndDay: Int?,
    )

    private fun parseDay(body: String): Int? {
        val ymd = match(DTSTART_DAY, body) ?: match(DTSTART_UTC, body) ?: return null
        if (ymd.length != 8) return null
        val y = ymd.substring(0, 4).toInt()
        val mo = ymd.substring(4, 6).toInt()
        val d = ymd.substring(6, 8).toInt()
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(y, mo - 1, d)
        val ms = cal.timeInMillis
        return HexMath.estimateHexDay(ms)
    }

    private fun match(p: Pattern, text: String): String? {
        val m = p.matcher(text)
        return if (m.find()) m.group(1) else null
    }

    private fun unfold(text: String): String =
        text.replace(Regex("\\r?\\n[ \\t]"), "").replace("\\n", "\n").replace("\\,", ",")
}
