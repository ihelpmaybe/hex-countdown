package com.ihelpmaybe.hexcountdown

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService

/** Watch asks for the current phone snapshot → push it back. */
class PhoneWearListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != StakeWire.PATH_REQUEST) return
        StakeBridge.replySnapshot(
            applicationContext,
            messageEvent.sourceNodeId,
            Wearable.getMessageClient(applicationContext),
        )
    }
}
