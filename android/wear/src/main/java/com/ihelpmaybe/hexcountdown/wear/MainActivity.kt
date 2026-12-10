package com.ihelpmaybe.hexcountdown.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.ihelpmaybe.hexcountdown.NextStake
import com.ihelpmaybe.hexcountdown.SnapshotCache
import com.ihelpmaybe.hexcountdown.StakeStore

private val Bg = Color(0xFF050308)
private val HexOrange = Color(0xFFFF851F)
private val PulsePink = Color(0xFFFE01FA)
private val PulseCyan = Color(0xFF9AE6FF)
private val Hot = Color(0xFFFF6B4A)
private val Ink = Color(0xFFFFFFFF)
private val Muted = Color(0xFFA898B0)
private val Card = Color(0xFF140E18)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StakePull.advertise(this)
        StakePull.requestFromPhone(this)
        setContent {
            MaterialTheme {
                CountdownApp(this)
            }
        }
    }
}

@Composable
private fun CountdownApp(activity: ComponentActivity) {
    var snap by remember {
        mutableStateOf(
            StakeStore.load(activity)?.let { StakeStore.refreshStatusesLocally(it) },
        )
    }

    fun reload() {
        snap = StakeStore.load(activity)?.let { StakeStore.refreshStatusesLocally(it) }
    }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                reload()
            }
        }
        val filter = IntentFilter(WearStakeService.ACTION_SNAPSHOT)
        if (Build.VERSION.SDK_INT >= 33) {
            activity.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            activity.registerReceiver(receiver, filter)
        }
        onDispose { activity.unregisterReceiver(receiver) }
    }

    val face = NextStake.face(snap)
    val accent = if (face.urgent) Hot else HexOrange

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Hex Countdown",
                color = HexOrange,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Card, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 14.dp),
            ) {
                Text(
                    text = face.primary,
                    color = if (face.urgent) Hot else Ink,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                if (face.unit.isNotBlank()) {
                    Text(text = face.unit, color = accent, fontSize = 12.sp)
                }
                Text(
                    text = face.caption,
                    color = if (face.urgent) Hot else PulsePink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
            Text(
                text = face.detail,
                color = Muted,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Chip(
                onClick = {
                    StakePull.requestFromPhone(activity)
                    reload()
                },
                label = {
                    Text("Sync from phone", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                },
                colors = ChipDefaults.primaryChipColors(
                    backgroundColor = HexOrange,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = walletHint(snap),
                color = PulseCyan.copy(alpha = 0.7f),
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun walletHint(snap: SnapshotCache?): String {
    val addr = snap?.address ?: return "Paste a wallet on the phone app"
    if (addr.length < 12) return addr
    return "${addr.take(6)}…${addr.takeLast(4)}"
}
