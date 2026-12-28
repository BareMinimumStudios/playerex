package com.bibireden.playerex.math

import kotlin.test.Test
import kotlin.test.assertEquals

class ProgressionLimitsTest {
    @Test fun preservesPackLimitsByDefault() {
        val limits = ProgressionLimits()
        assertEquals(350.0, limits.maximum("level", 350.0))
        assertEquals(45.0, limits.maximum("strength", 45.0))
        assertEquals(Int.MAX_VALUE.toDouble(), limits.maximum("spell_power_fire", Int.MAX_VALUE.toDouble()))
    }

    @Test fun separatesSchoolsPrimaryAndIndividualLimits() {
        val limits = ProgressionLimits(200, 80, 40, mapOf("strength" to 150, "iron_school_ice" to 0))
        assertEquals(150.0, limits.maximum("strength", 100.0))
        assertEquals(80.0, limits.maximum("focus", 100.0))
        assertEquals(40.0, limits.maximum("spell_power_ice", 100.0))
        assertEquals(40.0, limits.maximum("iron_school_fire", 100.0))
        assertEquals(0.0, limits.maximum("iron_school_ice", 100.0))
        assertEquals(100.0, limits.maximum("mining", 100.0))
    }

    @Test fun negativeEntriesInheritTheGroupAndNamespacedKeysWork() {
        val limits = ProgressionLimits(primary = 50, overrides = mapOf(
            "strength" to -1, "playerex:dexterity" to 120
        )).normalized()
        assertEquals(50.0, limits.maximum("strength", 100.0))
        assertEquals(120.0, limits.maximum("dexterity", 100.0))
    }

    @Test fun dimensionUnlocksRespectRaisedPlayerLimit() {
        val global = ProgressionLimits(level = 250).maximum("level", 100.0).toInt()
        val rules = mapOf("minecraft:the_end" to -1)
        assertEquals(10, DimensionCapRules.maximum(emptyList(), true, 10, rules, global))
        assertEquals(250, DimensionCapRules.maximum(rules.keys, true, 10, rules, global))
    }
}
