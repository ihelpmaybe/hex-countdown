package com.ihelpmaybe.hexcountdown

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import java.util.concurrent.Executors

/** Push the phone stake snapshot to a paired Hex Countdown Wear app. */
object StakeBridge {
    private const val TAG = "HexCountdownBridge"
    private val io = Executors.newSingleThreadExecutor()

    fun advertise(context: Context) {
        val app = context.applicationContext
        Wearable.getCapabilityClient(app)
            .addLocalCapability(StakeWire.CAPABILITY_PHONE)
            .addOnSuccessListener { Log.i(TAG, "Advertised ${StakeWire.CAPABILITY_PHONE}") }
            .addOnFailureListener { err -> Log.w(TAG, "Advertise failed: ${err.message}") }
    }

    fun pushToWatch(context: Context, snap: SnapshotCache? = StakeStore.load(context)) {
        val app = context.applicationContext
        val payload = StakeWire.encode(snap)
        io.execute {
            try {
                val nodes = resolveWatchNodes(app)
                if (nodes.isEmpty()) {
                    Log.i(TAG, "No Wear nodes for Hex Countdown")
                    return@execute
                }
                val messages = Wearable.getMessageClient(app)
                for (node in nodes) {
                    try {
                        Tasks.await(messages.sendMessage(node.id, StakeWire.PATH_PUSH, payload))
                        Log.i(TAG, "Pushed snapshot to ${node.displayName}")
                    } catch (e: Exception) {
                        Log.w(TAG, "Push failed to ${node.displayName}: ${e.message}")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Push failed: ${e.message}")
            }
        }
    }

    fun replySnapshot(context: Context, nodeId: String, messages: MessageClient) {
        val payload = StakeWire.encode(StakeStore.load(context))
        messages
            .sendMessage(nodeId, StakeWire.PATH_PUSH, payload)
            .addOnFailureListener { err ->
                Log.w(TAG, "Reply push failed: ${err.message}")
            }
    }

    private fun resolveWatchNodes(app: Context): List<Node> {
        val cap = Wearable.getCapabilityClient(app)
        val byCap = try {
            Tasks.await(
                cap.getCapability(StakeWire.CAPABILITY_WATCH, CapabilityClient.FILTER_REACHABLE),
            ).nodes
        } catch (_: Exception) {
            emptySet()
        }
        if (byCap.isNotEmpty()) return byCap.toList()
        val allCap = try {
            Tasks.await(
                cap.getCapability(StakeWire.CAPABILITY_WATCH, CapabilityClient.FILTER_ALL),
            ).nodes
        } catch (_: Exception) {
            emptySet()
        }
        if (allCap.isNotEmpty()) return allCap.toList()
        // Last resort: any connected Wear node (paired Galaxy Watch / emulator)
        return try {
            Tasks.await(Wearable.getNodeClient(app).connectedNodes)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
