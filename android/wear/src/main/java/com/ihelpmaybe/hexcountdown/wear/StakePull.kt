package com.ihelpmaybe.hexcountdown.wear

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import com.ihelpmaybe.hexcountdown.StakeWire
import java.util.concurrent.Executors

/** Ask the phone for its current stake snapshot. */
object StakePull {
    private const val TAG = "HexCountdownWear"
    private val io = Executors.newSingleThreadExecutor()

    fun advertise(context: Context) {
        val app = context.applicationContext
        Wearable.getCapabilityClient(app)
            .addLocalCapability(StakeWire.CAPABILITY_WATCH)
            .addOnSuccessListener { Log.i(TAG, "Advertised ${StakeWire.CAPABILITY_WATCH}") }
            .addOnFailureListener { err -> Log.w(TAG, "Advertise failed: ${err.message}") }
    }

    fun requestFromPhone(context: Context) {
        val app = context.applicationContext
        io.execute {
            try {
                val nodes = resolvePhoneNodes(app)
                if (nodes.isEmpty()) {
                    Log.i(TAG, "No reachable phone for Hex Countdown")
                    return@execute
                }
                val messages = Wearable.getMessageClient(app)
                for (node in nodes) {
                    try {
                        Tasks.await(messages.sendMessage(node.id, StakeWire.PATH_REQUEST, ByteArray(0)))
                        Log.i(TAG, "Requested snapshot from ${node.displayName}")
                    } catch (e: Exception) {
                        Log.w(TAG, "Request failed: ${e.message}")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Request failed: ${e.message}")
            }
        }
    }

    private fun resolvePhoneNodes(app: Context): List<Node> {
        val cap = Wearable.getCapabilityClient(app)
        val byCap = try {
            Tasks.await(
                cap.getCapability(StakeWire.CAPABILITY_PHONE, CapabilityClient.FILTER_REACHABLE),
            ).nodes
        } catch (_: Exception) {
            emptySet()
        }
        if (byCap.isNotEmpty()) return byCap.toList()
        val allCap = try {
            Tasks.await(
                cap.getCapability(StakeWire.CAPABILITY_PHONE, CapabilityClient.FILTER_ALL),
            ).nodes
        } catch (_: Exception) {
            emptySet()
        }
        if (allCap.isNotEmpty()) return allCap.toList()
        return try {
            Tasks.await(Wearable.getNodeClient(app).connectedNodes)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
