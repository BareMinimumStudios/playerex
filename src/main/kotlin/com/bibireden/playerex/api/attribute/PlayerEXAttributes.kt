package com.bibireden.playerex.api.attribute

import com.bibireden.playerex.PlayerEX
import com.bibireden.playerex.compat.magic.IronMagicRules
import com.bibireden.playerex.compat.magic.MagicIntegration
import com.bibireden.playerex.config.PlayerExConfigState
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.ai.attributes.RangedAttribute
import net.minecraft.world.entity.player.Player

/**
 * Loader-neutral PlayerEx attribute definitions and registry lookups.
 * Registration itself belongs to the Fabric and NeoForge source sets.
 */
object PlayerEXAttributes {
    data class Definition(
        val id: ResourceLocation,
        val base: Double,
        val min: Double,
        val max: Double
    ) {
        fun create(): RangedAttribute {
            val key = "attribute.name.${PlayerEX.MOD_ID}.${id.path}"
            val attribute = if (id == LEVEL_ID || id in ALLOCATION_ATTRIBUTE_IDS || id in TradeSkillAttributes.IDS)
                ProgressionAttribute(id.path, key, max)
            else RangedAttribute(key, base, min, max)
            attribute.setSyncable(true)
            return attribute
        }
    }

    private class ProgressionAttribute(private val path: String, key: String, limit: Double) :
        RangedAttribute(key, 0.0, 0.0, limit) {
        // A spending limit below the native range must not suppress equipment bonuses.
        override fun getMaxValue(): Double {
            val inherited = super.getMaxValue()
            return maxOf(inherited, PlayerExConfigState.current().limits.maximum(path, inherited))
        }

        override fun sanitizeValue(value: Double): Double {
            // Keep earned points when the spending limit drops. Extend the native
            // range only when a pack explicitly allows more than the old ceiling.
            val sanitized = super.sanitizeValue(value)
            val inherited = super.getMaxValue()
            return if (value > inherited && sanitized == inherited && maxValue > inherited)
                value.coerceAtMost(maxValue)
            else sanitized
        }
    }

    @JvmField val LEVEL_ID = id("level")
    @JvmField val CONSTITUTION_ID = id("constitution")
    @JvmField val STRENGTH_ID = id("strength")
    @JvmField val DEXTERITY_ID = id("dexterity")
    @JvmField val INTELLIGENCE_ID = id("intelligence")
    @JvmField val LUCKINESS_ID = id("luckiness")
    @JvmField val FOCUS_ID = id("focus")

    @JvmField
    val PRIMARY_ATTRIBUTE_IDS: Set<ResourceLocation> = setOf(
        CONSTITUTION_ID,
        STRENGTH_ID,
        DEXTERITY_ID,
        INTELLIGENCE_ID,
        LUCKINESS_ID,
        FOCUS_ID
    )

    // Spell Power and More RPG Library register these magic-school attributes.
    @JvmField
    val RPG_SCHOOL_IDS: Map<ResourceLocation, ResourceLocation> =
        listOf("fire", "frost", "arcane", "healing", "lightning", "soul", "water", "earth", "air", "nature")
            .associate { id("spell_power_$it") to ResourceLocation.fromNamespaceAndPath("spell_power", it) }

    @JvmField
    val IRON_SCHOOL_IDS: Map<ResourceLocation, ResourceLocation> =
        IronMagicRules.schools.associate {
            id("iron_school_$it") to ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "${it}_spell_power")
        }
    @JvmField
    val SPELL_SCHOOL_IDS = RPG_SCHOOL_IDS + IRON_SCHOOL_IDS
    @JvmField
    val IRON_DEFINITIONS = IRON_SCHOOL_IDS.keys.map { Definition(it, 0.0, 0.0, 100.0) }

    @JvmField
    val ALLOCATION_ATTRIBUTE_IDS = PRIMARY_ATTRIBUTE_IDS + SPELL_SCHOOL_IDS.keys

    fun schoolAvailable(player: Player, allocation: ResourceLocation): Boolean {
        val magic = MagicIntegration
        if (allocation in IRON_SCHOOL_IDS && !magic.ironEnabled()) return false
        if (allocation in RPG_SCHOOL_IDS && !magic.rpgEnabled()) return false
        val powerId = SPELL_SCHOOL_IDS[allocation] ?: return false
        val power = BuiltInRegistries.ATTRIBUTE.get(powerId) ?: return false
        return player.getAttribute(BuiltInRegistries.ATTRIBUTE.wrapAsHolder(power)) != null
    }

    @JvmField
    val DEFINITIONS: List<Definition> = listOf(
        Definition(LEVEL_ID, 0.0, 0.0, 100.0),
        Definition(CONSTITUTION_ID, 0.0, 0.0, 100.0),
        Definition(STRENGTH_ID, 0.0, 0.0, 100.0),
        Definition(DEXTERITY_ID, 0.0, 0.0, 100.0),
        Definition(INTELLIGENCE_ID, 0.0, 0.0, 100.0),
        Definition(LUCKINESS_ID, 0.0, 0.0, 100.0),
        Definition(FOCUS_ID, 0.0, 0.0, 100.0),
        Definition(id("spell_critical_chance_factor"), 0.0, 0.0, 1.0),
        Definition(id("spell_critical_damage_factor"), 0.0, 0.0, 1.0),
        Definition(id("health_regeneration"), 0.0, 0.0, 1_000_000.0),
        Definition(id("heal_amplification"), 0.0, 0.0, 1.0),
        Definition(id("lifesteal"), 0.0, 0.0, 1.0),
        Definition(id("breaking_speed"), 0.0, 0.0, 100.0),
        Definition(id("fire_resistance"), 0.0, -1.0, 1.0),
        Definition(id("freeze_resistance"), 0.0, -1.0, 1.0),
        Definition(id("lightning_resistance"), 0.0, -1.0, 1.0),
        Definition(id("wither_resistance"), 0.0, -1.0, 1.0),
        Definition(id("poison_resistance"), 0.0, -1.0, 1.0),
        Definition(id("evasion"), 0.0, 0.0, 1.0),
        Definition(id("melee_crit_chance"), 0.0, 0.0, 1.0),
        Definition(id("melee_crit_damage"), 0.0, 0.0, 1.0),
        Definition(id("ranged_crit_chance"), 0.0, 0.0, 1.0),
        Definition(id("ranged_crit_damage"), 0.0, 0.0, 1.0),
        Definition(id("dropped_experience_multiplier"), 1.0, 0.0, 1024.0)
    ) + RPG_SCHOOL_IDS.keys.map { Definition(it, 0.0, 0.0, Int.MAX_VALUE.toDouble()) } + TradeSkillAttributes.IDS.map { Definition(it, 0.0, 0.0, 100.0) }

    fun cap(id: ResourceLocation): Int {
        val attribute = get(id) ?: return 0
        return PlayerExConfigState.current().limits.maximum(id.path, attribute.maxValue).toInt().coerceAtLeast(0)
    }

    /** Resolves a registered PlayerEx ranged attribute after loader registry setup. */
    @JvmStatic
    fun get(id: ResourceLocation): RangedAttribute? = BuiltInRegistries.ATTRIBUTE.get(id) as? RangedAttribute

    private fun id(path: String): ResourceLocation = ResourceLocation.fromNamespaceAndPath(PlayerEX.MOD_ID, path)
}
