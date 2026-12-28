package com.bibireden.playerex.math

/** -1 inherits the registered range, including any datapack override. */
data class ProgressionLimits(
    val level: Int = -1,
    val primary: Int = -1,
    val school: Int = -1,
    val overrides: Map<String, Int> = emptyMap()
) {
    fun normalized() = copy(
        overrides = overrides.filterValues { it >= 0 }.mapKeys { it.key.trim().removePrefix("playerex:") }
    )

    fun maximum(path: String, inherited: Double): Double {
        val configured = when {
            path == "level" -> level
            path in overrides -> overrides.getValue(path)
            path.startsWith("spell_power_") || path.startsWith("iron_school_") -> school
            path in primaryNames -> primary
            else -> -1
        }
        return if (configured < 0) inherited else configured.toDouble()
    }

    companion object {
        private val primaryNames = setOf("constitution", "strength", "dexterity", "intelligence", "luckiness", "focus")
    }
}
