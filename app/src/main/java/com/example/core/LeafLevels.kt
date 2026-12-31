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
    val prestigeTier: Int, // 1..10 drives richer Canvas badge ornaments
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
        LeafLevel(
            level = 1,
            requiredEarned = 0L,
            nameBn = "কুঁড়ি পাতা",
            nameEn = "Bud Leaf",
            primaryColor = Color(0xFF6B8F71),
            secondaryColor = Color(0xFF47694D),
            rimColor = Color(0xFFB7CBB9),
            glowColor = Color(0xFF6B8F71),
            prestigeTier = 1,
        ),
        LeafLevel(
            level = 2,
            requiredEarned = 1_000L,
            nameBn = "চারা পাতা",
            nameEn = "Sprout Leaf",
            primaryColor = Color(0xFF43A86C),
            secondaryColor = Color(0xFF1F6E43),
            rimColor = Color(0xFF9EE4B8),
            glowColor = Color(0xFF43A86C),
            prestigeTier = 2,
        ),
        LeafLevel(
            level = 3,
            requiredEarned = 2_000L,
            nameBn = "সবুজ পাতা",
            nameEn = "Green Leaf",
            primaryColor = Color(0xFF1E9B70),
            secondaryColor = Color(0xFF0E5E43),
            rimColor = Color(0xFF7BE8BE),
            glowColor = Color(0xFF1E9B70),
            prestigeTier = 3,
        ),
        LeafLevel(
            level = 4,
            requiredEarned = 3_000L,
            nameBn = "রুপালি পাতা",
            nameEn = "Silver Leaf",
            primaryColor = Color(0xFF64889E),
            secondaryColor = Color(0xFF334E61),
            rimColor = Color(0xFFE0EDF5),
            glowColor = Color(0xFF8AB4CF),
            prestigeTier = 4,
        ),
        LeafLevel(
            level = 5,
            requiredEarned = 4_000L,
            nameBn = "নীলকান্ত পাতা",
            nameEn = "Sapphire Leaf",
            primaryColor = Color(0xFF1F78D1),
            secondaryColor = Color(0xFF0F3F7A),
            rimColor = Color(0xFF8CCBFF),
            glowColor = Color(0xFF2F92F5),
            prestigeTier = 5,
        ),
        LeafLevel(
            level = 6,
            requiredEarned = 5_000L,
            nameBn = "বেগুনি পাতা",
            nameEn = "Amethyst Leaf",
            primaryColor = Color(0xFF8B4CE6),
            secondaryColor = Color(0xFF4A1E91),
            rimColor = Color(0xFFD9B8FF),
            glowColor = Color(0xFFA66BFF),
            prestigeTier = 6,
        ),
        LeafLevel(
            level = 7,
            requiredEarned = 6_000L,
            nameBn = "পান্না পাতা",
            nameEn = "Emerald Leaf",
            primaryColor = Color(0xFF06B47B),
            secondaryColor = Color(0xFF035E42),
            rimColor = Color(0xFF8EFFD2),
            glowColor = Color(0xFF1FE8A2),
            prestigeTier = 7,
        ),
        LeafLevel(
            level = 8,
            requiredEarned = 7_000L,
            nameBn = "স্বর্ণপাতা",
            nameEn = "Golden Leaf",
            primaryColor = Color(0xFFE6A71F),
            secondaryColor = Color(0xFF9C6005),
            rimColor = Color(0xFFFFEBA8),
            glowColor = Color(0xFFFFC947),
            prestigeTier = 8,
        ),
        LeafLevel(
            level = 9,
            requiredEarned = 8_000L,
            nameBn = "হীরক পাতা",
            nameEn = "Diamond Leaf",
            primaryColor = Color(0xFF2AD2E8),
            secondaryColor = Color(0xFF0B6285),
            rimColor = Color(0xFFE8FDFF),
            glowColor = Color(0xFF66EEFF),
            prestigeTier = 9,
        ),
        LeafLevel(
            level = 10,
            requiredEarned = 9_000L,
            nameBn = "মুকুট পাতা",
            nameEn = "Crown Leaf",
            primaryColor = Color(0xFFFF8F24),
            secondaryColor = Color(0xFF9C2034),
            rimColor = Color(0xFFFFF0A6),
            glowColor = Color(0xFFFFB53D),
            prestigeTier = 10,
        ),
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
