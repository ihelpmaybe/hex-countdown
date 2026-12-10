package com.ihelpmaybe.hexcountdown

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        paintFromCache()
        intent?.getStringExtra(EXTRA_ADDRESS)?.trim()?.takeIf { it.isNotEmpty() }?.let { addr ->
            findViewById<EditText>(R.id.input_address).setText(addr)
            importWallet()
        }
        findViewById<Button>(R.id.btn_import_wallet).setOnClickListener { importWallet() }
        findViewById<Button>(R.id.btn_refresh).setOnClickListener { refreshRpc() }
        findViewById<Button>(R.id.btn_sync_watch).setOnClickListener {
            StakeBridge.pushToWatch(this)
            status("Pushed to watch (if paired)")
        }
        findViewById<Button>(R.id.btn_import_ics).setOnClickListener { pickIcs() }
        findViewById<Button>(R.id.btn_clear).setOnClickListener {
            StakeStore.clear(this)
            paintFromCache()
            CountdownWidget.push(this, null)
            StakeBridge.pushToWatch(this, null)
            status("Cleared")
        }
        findViewById<EditText>(R.id.input_rpc_pulse).setText(RpcEndpoints.loadCustom(this, "pulsechain"))
        findViewById<EditText>(R.id.input_rpc_eth).setText(RpcEndpoints.loadCustom(this, "ethereum"))
        findViewById<Button>(R.id.btn_save_rpc).setOnClickListener {
            RpcEndpoints.saveCustom(
                this,
                "pulsechain",
                findViewById<EditText>(R.id.input_rpc_pulse).text?.toString().orEmpty(),
            )
            RpcEndpoints.saveCustom(
                this,
                "ethereum",
                findViewById<EditText>(R.id.input_rpc_eth).text?.toString().orEmpty(),
            )
            status("Custom RPC saved (empty = public failover)")
        }
        StakeBridge.advertise(this)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_ICS || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        Thread {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val rows = runCatching { IcsImport.parse(text) }.getOrElse { emptyList() }
            runOnUiThread {
                if (rows.isEmpty()) {
                    status("No stakes in that file")
                    return@runOnUiThread
                }
                val day = HexMath.estimateHexDay()
                val snap = SnapshotCache(
                    address = rows.first().address,
                    chain = rows.first().chain,
                    currentDay = day,
                    observedAt = java.time.Instant.now().toString(),
                    rpcUsed = "ics-import",
                    stakes = rows,
                )
                StakeStore.save(this, snap)
                EventAlarm.scheduleNext(this)
                paint(snap)
                CountdownWidget.push(this, snap)
                StakeBridge.pushToWatch(this, snap)
                status("Saved · add the widget on your home screen")
            }
        }.start()
    }

    private fun pickIcs() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/calendar", "text/plain", "*/*"))
        }
        startActivityForResult(intent, REQ_ICS)
    }

    private fun importWallet() {
        val raw = findViewById<EditText>(R.id.input_address).text?.toString().orEmpty().trim()
        if (raw.isEmpty()) {
            status("Paste a wallet first")
            return
        }
        busy(true)
        status("Loading…")
        Thread {
            val result = runCatching { HexRpc.loadOpenStakes(this, raw) }
            runOnUiThread {
                busy(false)
                result.onSuccess { snap ->
                    StakeStore.save(this, snap)
                    EventAlarm.scheduleNext(this)
                    paint(snap)
                    CountdownWidget.push(this, snap)
                    StakeBridge.pushToWatch(this, snap)
                    val n = NextStake.dedupe(snap.stakes).size
                    status(
                        if (n == 0) "No open stakes"
                        else "Saved · $n stake${if (n == 1) "" else "s"} · add widget to home",
                    )
                }.onFailure { err ->
                    status(err.message ?: "Couldn’t load")
                    Toast.makeText(this, err.message ?: "Couldn’t load", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun refreshRpc() {
        val snap = StakeStore.load(this)
        val address = snap?.address
            ?: findViewById<EditText>(R.id.input_address).text?.toString()?.trim().orEmpty()
        if (address.isEmpty() || address.startsWith("0ximported")) {
            val cached = StakeStore.load(this) ?: run {
                status("Nothing saved yet")
                return
            }
            if (cached.rpcUsed == "ics-import") {
                val local = StakeStore.refreshStatusesLocally(cached)
                StakeStore.save(this, local)
                paint(local)
                CountdownWidget.push(this, local)
                StakeBridge.pushToWatch(this, local)
                status("Updated")
                return
            }
        }
        findViewById<EditText>(R.id.input_address).setText(address)
        importWallet()
    }

    private fun paintFromCache() {
        val snap = StakeStore.load(this)?.let { StakeStore.refreshStatusesLocally(it) }
        if (snap != null) {
            findViewById<EditText>(R.id.input_address).setText(snap.address)
            paint(snap)
            CountdownWidget.push(this, snap)
        } else {
            paint(null)
        }
    }

    private fun paint(snap: SnapshotCache?) {
        val face = NextStake.face(snap)
        val headline = findViewById<TextView>(R.id.headline)
        headline.text = face.primary
        headline.setTextColor(
            getColor(if (face.urgent) R.color.hex_hot else R.color.ink),
        )
        findViewById<TextView>(R.id.headline_unit).text = face.unit
        val sub = findViewById<TextView>(R.id.subhead)
        sub.text = face.caption
        sub.setTextColor(getColor(if (face.urgent) R.color.hex_hot else R.color.pulse_pink))
        findViewById<TextView>(R.id.detail).text = face.detail
        findViewById<TextView>(R.id.setup_blurb).visibility =
            if (snap == null) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun busy(on: Boolean) {
        findViewById<Button>(R.id.btn_import_wallet).isEnabled = !on
        findViewById<Button>(R.id.btn_refresh).isEnabled = !on
        findViewById<Button>(R.id.btn_sync_watch).isEnabled = !on
        findViewById<Button>(R.id.btn_import_ics).isEnabled = !on
    }

    private fun status(msg: String) {
        findViewById<TextView>(R.id.status).text = msg
    }

    companion object {
        private const val REQ_ICS = 42
        const val EXTRA_ADDRESS = "address"
    }
}
