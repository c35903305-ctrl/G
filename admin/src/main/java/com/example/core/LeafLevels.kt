package com.example.core

import androidx.compose.ui.graphics.Color

data class LeafLevel(
    val level: Int,
    val requiredEarned: Long,
    val nameBn: String,
    val nameEn: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val rimColor: Color,
    val glowColor: Color,
    val prestigeTier: Int,
) {
    fun displayName(isBengali: Boolean): String = if (isBengali) nameBn else nameEn
}

data class LeafLevelProgress(
    val current: LeafLevel,
    val next: LeafLevel?,
    val progress: Float,
    val leavesToNext: Double,
    val totalEarned: Double,
) {
    val isMax: Boolean get() = next == null
}

object LeafLevels {
    val ALL: List<LeafLevel> = listOf(
        LeafLevel(1, 0L, "কুঁড়ি পাতা", "Bud Leaf", Color(0xFF6B8F71), Color(0xFF47694D), Color(0xFFB7CBB9), Color(0xFF6B8F71), 1),
        LeafLevel(2, 1_000L, "চারা পাতা", "Sprout Leaf", Color(0xFF43A86C), Color(0xFF1F6E43), Color(0xFF9EE4B8), Color(0xFF43A86C), 2),
        LeafLevel(3, 2_000L, "সবুজ পাতা", "Green Leaf", Color(0xFF1E9B70), Color(0xFF0E5E43), Color(0xFF7BE8BE), Color(0xFF1E9B70), 3),
        LeafLevel(4, 3_000L, "রুপালি পাতা", "Silver Leaf", Color(0xFF64889E), Color(0xFF334E61), Color(0xFFE0EDF5), Color(0xFF8AB4CF), 4),
        LeafLevel(5, 4_000L, "নীলকান্ত পাতা", "Sapphire Leaf", Color(0xFF1F78D1), Color(0xFF0F3F7A), Color(0xFF8CCBFF), Color(0xFF2F92F5), 5),
        LeafLevel(6, 5_000L, "বেগুনি পাতা", "Amethyst Leaf", Color(0xFF8B4CE6), Color(0xFF4A1E91), Color(0xFFD9B8FF), Color(0xFFA66BFF), 6),
        LeafLevel(7, 6_000L, "পান্না পাতা", "Emerald Leaf", Color(0xFF06B47B), Color(0xFF035E42), Color(0xFF8EFFD2), Color(0xFF1FE8A2), 7),
        LeafLevel(8, 7_000L, "স্বর্ণপাতা", "Golden Leaf", Color(0xFFE6A71F), Color(0xFF9C6005), Color(0xFFFFEBA8), Color(0xFFFFC947), 8),
        LeafLevel(9, 8_000L, "হীরক পাতা", "Diamond Leaf", Color(0xFF2AD2E8), Color(0xFF0B6285), Color(0xFFE8FDFF), Color(0xFF66EEFF), 9),
        LeafLevel(10, 9_000L, "মুকুট পাতা", "Crown Leaf", Color(0xFFFF8F24), Color(0xFF9C2034), Color(0xFFFFF0A6), Color(0xFFFFB53D), 10),
    )

    fun resolve(totalEarned: Long): LeafLevelProgress = resolve(totalEarned.toDouble())

    fun resolve(totalEarned: Double): LeafLevelProgress {
        val safeEarned = if (totalEarned.isFinite()) totalEarned.coerceAtLeast(0.0) else 0.0
        val currentIdx = ALL.indexOfLast { safeEarned >= it.requiredEarned.toDouble() }.coerceAtLeast(0)
        val current = ALL[currentIdx]
        val next = ALL.getOrNull(currentIdx + 1)
        return if (next == null) {
            LeafLevelProgress(current = current, next = null, progress = 1f, leavesToNext = 0.0, totalEarned = safeEarned)
        } else {
            val span = (next.requiredEarned - current.requiredEarned).toDouble().coerceAtLeast(1.0)
            val gained = (safeEarned - current.requiredEarned.toDouble()).coerceIn(0.0, span)
            LeafLevelProgress(
                current = current,
                next = next,
                progress = (gained / span).toFloat(),
                leavesToNext = (next.requiredEarned.toDouble() - safeEarned).coerceAtLeast(0.0),
                totalEarned = safeEarned,
            )
        }
    }
}
