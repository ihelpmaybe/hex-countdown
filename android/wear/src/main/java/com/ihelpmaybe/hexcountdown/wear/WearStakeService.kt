package com.ihelpmaybe.hexcountdown.wear

import android.content.Intent
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.ihelpmaybe.hexcountdown.StakeStore
import com.ihelpmaybe.hexcountdown.StakeWire

/** Receive stake snapshot pushes from the phone. */
class WearStakeService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != StakeWire.PATH_PUSH) return
        val snap = StakeWire.decode(messageEvent.data)
        if (snap == null) {
            StakeStore.clear(applicationContext)
        } else {
            StakeStore.save(applicationContext, snap)
        }
        sendBroadcast(
            Intent(ACTION_SNAPSHOT).setPackage(packageName),
        )
    }

    companion object {
        const val ACTION_SNAPSHOT = "com.ihelpmaybe.hexcountdown.wear.SNAPSHOT"
    }
}
