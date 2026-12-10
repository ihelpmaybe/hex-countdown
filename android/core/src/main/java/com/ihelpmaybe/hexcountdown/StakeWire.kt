package com.ihelpmaybe.hexcountdown

/** Phone ↔ Wear snapshot payload (open HEX stakes + next end/grace). */
object StakeWire {
    const val CAPABILITY_WATCH = "hex_countdown_watch"
    const val CAPABILITY_PHONE = "hex_countdown_phone"
    const val PATH_PUSH = "/hex_countdown/snapshot"
    const val PATH_REQUEST = "/hex_countdown/snapshot_request"

    fun encode(snap: SnapshotCache?): ByteArray {
        if (snap == null) return ByteArray(0)
        return StakeStore.toJson(snap).toByteArray(Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray?): SnapshotCache? {
        if (bytes == null || bytes.isEmpty()) return null
        return runCatching { StakeStore.fromJson(bytes.toString(Charsets.UTF_8)) }.getOrNull()
    }
}
