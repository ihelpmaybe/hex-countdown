package com.ihelpmaybe.hexcountdown

data class StakeRow(
    val stakeId: Long,
    val chain: String,
    val address: String,
    val lockedDay: Int,
    val stakedDays: Int,
    val unlockedDay: Int,
    val endDay: Int,
    val graceEndDay: Int,
    val status: HexMath.Status,
) {
    val key: String get() = "$chain:$address:$stakeId"
}

data class SnapshotCache(
    val address: String,
    val chain: String,
    val currentDay: Int,
    val observedAt: String,
    val rpcUsed: String,
    val stakes: List<StakeRow>,
)
