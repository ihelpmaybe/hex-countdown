package com.ihelpmaybe.hexcountdown

import android.content.Context
import org.json.JSONObject

/**
 * Custom RPC first (SharedPreferences / optional local file), then shipped empty
 * rpc.json lists, then public failover. Personal nodes never ship in the tree.
 */
object RpcEndpoints {
    private const val PREFS = "hex_countdown_rpc"
    private const val KEY_PULSE = "pulsechain"
    private const val KEY_ETH = "ethereum"

    private val PUBLIC = mapOf(
        "pulsechain" to listOf(
            "https://rpc.pulsechain.com",
            "https://pulsechain.publicnode.com",
        ),
        "ethereum" to listOf(
            "https://ethereum.publicnode.com",
            "https://cloudflare-eth.com",
        ),
    )

    fun urls(context: Context?, chain: String): List<String> {
        val out = ArrayList<String>()
        val key = chain.lowercase()
        if (context != null) {
            prefs(context).getString(key, null)?.trim()?.takeIf { it.startsWith("http") }?.let {
                out.add(it)
            }
            // Optional desk-only file under app files dir (never committed)
            runCatching {
                val local = context.getFileStreamPath("rpc.local.json")
                if (local.exists()) {
                    val obj = JSONObject(local.readText())
                    val arr = obj.optJSONArray(key)
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val u = arr.optString(i).trim()
                            if (u.startsWith("http") && u !in out) out.add(u)
                        }
                    }
                }
            }
            runCatching {
                context.assets.open("rpc.json").bufferedReader().use { reader ->
                    val obj = JSONObject(reader.readText())
                    val arr = obj.optJSONArray(key)
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val u = arr.optString(i).trim()
                            if (u.startsWith("http") && u !in out) out.add(u)
                        }
                    }
                }
            }
        }
        PUBLIC[key]?.forEach { if (it !in out) out.add(it) }
        return out
    }

    fun saveCustom(context: Context, chain: String, url: String) {
        val trimmed = url.trim()
        val ed = prefs(context).edit()
        if (trimmed.isEmpty()) ed.remove(chain.lowercase())
        else ed.putString(chain.lowercase(), trimmed)
        ed.apply()
    }

    fun loadCustom(context: Context, chain: String): String =
        prefs(context).getString(chain.lowercase(), "") ?: ""

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
