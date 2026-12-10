package com.ihelpmaybe.hexcountdown

import android.app.Application

class HexCountdownApp : Application() {
    override fun onCreate() {
        super.onCreate()
        StakeBridge.advertise(this)
    }
}
