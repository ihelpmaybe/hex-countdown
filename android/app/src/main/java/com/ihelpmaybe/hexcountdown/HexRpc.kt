package com.ihelpmaybe.hexcountdown

import android.content.Context
import org.json.JSONObject
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Minimal HEX stake import — same reads HEX Watch uses for countdown:
 * currentDay, stakeCount, stakeLists. PulseChain first; Ethereum optional.
 * Custom RPC (prefs / rpc.local.json) tried before public failover.
 */
object HexRpc {
    const val HEX = "0x2b591e99afE9f32eAA6214f7B7629768c40Eeb39"
    private const val SEL_CURRENT_DAY = "5c9302c9"
    private const val SEL_STAKE_COUNT = "33060d90"
    private const val SEL_STAKE_LISTS = "2607443b"

    fun loadOpenStakes(
        context: Context,
        address: String,
        chains: List<String> = listOf("pulsechain", "ethereum"),
    ): SnapshotCache {
        val normalized = normalizeAddress(address)
        val all = ArrayList<StakeRow>()
        var day = HexMath.estimateHexDay()
        var rpcUsed = ""
        var chainUsed = chains.firstOrNull() ?: "pulsechain"
        for (chain in chains) {
            val urls = RpcEndpoints.urls(context, chain)
            if (urls.isEmpty()) continue
            var lastErr: Exception? = null
            for (rpc in urls) {
                try {
                    val d = readCurrentDay(rpc)
                    val count = readStakeCount(rpc, normalized)
                    val rows = ArrayList<StakeRow>(count)
                    for (i in 0 until count) {
                        val raw = readStakeLists(rpc, normalized, i) ?: continue
                        if (raw.unlockedDay > 0) continue
                        val status = HexMath.deriveStatus(d, raw.lockedDay, raw.stakedDays, raw.unlockedDay)
                        rows.add(
                            StakeRow(
                                stakeId = raw.stakeId,
                                chain = chain,
                                address = normalized,
                                lockedDay = raw.lockedDay,
                                stakedDays = raw.stakedDays,
                                unlockedDay = raw.unlockedDay,
                                endDay = HexMath.endDay(raw.lockedDay, raw.stakedDays),
                                graceEndDay = HexMath.graceEndDay(raw.lockedDay, raw.stakedDays),
                                status = status,
                            ),
                        )
                    }
                    all.addAll(rows)
                    day = d
                    rpcUsed = rpc
                    chainUsed = chain
                    lastErr = null
                    break
                } catch (e: Exception) {
                    lastErr = e
                }
            }
            if (lastErr != null && all.isEmpty() && chain == chains.last()) {
                // keep going; empty ok if other chain filled
            }
        }
        return SnapshotCache(
            address = normalized,
            chain = chainUsed,
            currentDay = day,
            observedAt = java.time.Instant.now().toString(),
            rpcUsed = rpcUsed.ifBlank { "none" },
            stakes = all.sortedWith(
                compareBy<StakeRow> { it.endDay }.thenBy { it.stakeId },
            ),
        )
    }

    fun normalizeAddress(raw: String): String {
        val t = raw.trim()
        require(t.matches(Regex("^0x[a-fA-F0-9]{40}$"))) { "Need a 0x wallet address" }
        return t.lowercase(Locale.US)
    }

    private data class RawStake(
        val stakeId: Long,
        val lockedDay: Int,
        val stakedDays: Int,
        val unlockedDay: Int,
    )

    private fun readCurrentDay(rpc: String): Int {
        val data = "0x$SEL_CURRENT_DAY"
        val hex = ethCall(rpc, HEX, data)
        return decodeUint(hex).toInt()
    }

    private fun readStakeCount(rpc: String, address: String): Int {
        val data = "0x$SEL_STAKE_COUNT" + padAddress(address)
        val hex = ethCall(rpc, HEX, data)
        return decodeUint(hex).toInt().coerceAtLeast(0)
    }

    private fun readStakeLists(rpc: String, address: String, index: Int): RawStake? {
        val data = "0x$SEL_STAKE_LISTS" + padAddress(address) + padUint(index.toLong())
        val hex = ethCall(rpc, HEX, data).removePrefix("0x")
        if (hex.length < 64 * 7) return null
        val words = hex.chunked(64)
        val stakeId = BigInteger(words[0], 16).toLong()
        val lockedDay = BigInteger(words[3], 16).toInt()
        val stakedDays = BigInteger(words[4], 16).toInt()
        val unlockedDay = BigInteger(words[5], 16).toInt()
        return RawStake(stakeId, lockedDay, stakedDays, unlockedDay)
    }

    private fun ethCall(rpc: String, to: String, data: String): String {
        val body = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put("method", "eth_call")
            .put(
                "params",
                org.json.JSONArray()
                    .put(JSONObject().put("to", to).put("data", data))
                    .put("latest"),
            )
            .toString()
        val text = http(rpc, body)
        val json = JSONObject(text)
        if (json.has("error")) error(json.getJSONObject("error").optString("message", "RPC error"))
        return json.getString("result")
    }

    private fun http(url: String, body: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "HexCountdown/0.4")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("HTTP $code")
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun padAddress(address: String): String =
        address.removePrefix("0x").lowercase(Locale.US).padStart(64, '0')

    private fun padUint(value: Long): String =
        BigInteger.valueOf(value).toString(16).padStart(64, '0')

    private fun decodeUint(hex: String): BigInteger {
        val clean = hex.removePrefix("0x")
        if (clean.isEmpty() || clean == "0") return BigInteger.ZERO
        return BigInteger(clean, 16)
    }
}
