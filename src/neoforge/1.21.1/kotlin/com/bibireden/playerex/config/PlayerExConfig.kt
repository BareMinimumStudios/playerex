package com.bibireden.playerex.config

import com.bibireden.playerex.PlayerEX
import com.bibireden.playerex.math.FormulaEngine
import com.bibireden.playerex.math.ProgressionLimits
import me.fzzyhmstrs.fzzy_config.annotations.RootConfig
import me.fzzyhmstrs.fzzy_config.annotations.Version
import me.fzzyhmstrs.fzzy_config.api.FileType
import me.fzzyhmstrs.fzzy_config.config.Config
import me.fzzyhmstrs.fzzy_config.config.ConfigGroup
import me.fzzyhmstrs.fzzy_config.event.api.ServerUpdateContext
import me.fzzyhmstrs.fzzy_config.util.Translatable
import me.fzzyhmstrs.fzzy_config.validation.misc.ValidatedString

@RootConfig
@Version(1)
@Translatable.Name("PlayerEx")
@Translatable.Desc("Server-authoritative PlayerEx progression and compatibility configuration.")
class PlayerExConfig : Config(PlayerEX.id("config")) {
    @Translatable.Name("Player progression")
    val progressionGroup = ConfigGroup("progression", false)
    @Translatable.Name("Maximum player level")
    @Translatable.Desc("Set a level such as 200, or use -1 for the pack default (normally 100). Zero stops leveling. Dimension unlocks cannot exceed this limit.")
    var maxPlayerLevel: Int = -1
    @Translatable.Name("Maximum points per primary attribute")
    @Translatable.Desc("Maximum points you can spend in each of the six attributes. Use -1 for pack defaults, 0 to stop new spending. Existing points are kept.")
    var maxAttributePoints: Int = -1
    @Translatable.Name("Maximum points per spell school")
    @Translatable.Desc("Each available school has its own allowance. -1 keeps pack defaults. Check Iron's casting requirements before lowering this.")
    var maxSchoolPoints: Int = -1
    @Translatable.Name("Individual point limits")
    @Translatable.Desc("Override one limit by name, e.g. strength = 150, spell_power_fire = 40 or iron_school_ice = 60. Remove the entry or use -1 to follow the group.")
    var pointLimits: Map<String, Int> = mapOf("strength" to -1)
    @Translatable.Name("Skill points per level up")
    @Translatable.Desc("Points earned for each PlayerEx level. Changing this affects future levels only.")
    var skillPointsPerLevelUp: Int = 1
    @Translatable.Name("Level formula")
    @Translatable.Desc("XP levels charged for each PlayerEx level. Variable x is the next level. Invalid expressions retain the previous valid formula.")
    var levelFormula = ValidatedString(FormulaEngine.DEFAULT_LEVEL_FORMULA)
    @Translatable.Name("Reset progression on death")
    @Translatable.Desc("Clear levels, allocations and unspent points on death. Visited dimensions stay unlocked.")
    var resetOnDeath: Boolean = false
    @Translatable.Name("Disable PlayerEx menu")
    @ConfigGroup.Pop
    @Translatable.Desc("Hide the character menu for everyone on this server. Saved progress is kept.")
    var disableUI: Boolean = false

    @Translatable.Name("Dimension-unlocked level caps")
    val dimensionCapsGroup = ConfigGroup("dimensionCaps", true)
    @Translatable.Name("Enable dimension level caps")
    @Translatable.Desc("Use visited dimensions to unlock higher PlayerEx levels. Returning home or dying does not remove an unlock. Existing levels are never reduced.")
    var dimensionCapsEnabled: Boolean = false
    @Translatable.Name("Starting level cap")
    @Translatable.Desc("Cap before any dimension rule unlocks a higher value. Maximum player level still applies.")
    var startingDimensionCap: Int = 10
    @Translatable.Name("Dimension level caps")
    @Translatable.Desc("Dimension ID -> unlocked maximum level. Example: minecraft:overworld=10, minecraft:the_nether=20. Use -1 to unlock the global maximum. Unlisted dimensions leave the cap unchanged. Config edits re-evaluate saved visits.")
    @ConfigGroup.Pop
    var dimensionLevelCaps: Map<String, Int> = mapOf("minecraft:overworld" to 10, "minecraft:the_nether" to 20, "minecraft:the_end" to -1)

    @Translatable.Name("Weapon leveling")
    val weaponsGroup = ConfigGroup("weapons", true)
    @Translatable.Name("Enable weapon leveling")
    var weaponLevelingEnabled: Boolean = true
    @Translatable.Name("Weapon max level")
    @Translatable.Desc("Highest level a weapon can earn (0 to 10000). This is separate from your character level.")
    var weaponMaxLevel: Int = 500
    @Translatable.Name("Damage gained per level")
    var weaponDamagePerLevel: Double = 0.1
    @Translatable.Name("Weapon formula")
    @Translatable.Desc("Item XP needed for the next weapon level; x is the next level.")
    var weaponFormula = ValidatedString(FormulaEngine.DEFAULT_ITEM_FORMULA)
    @Translatable.Name("Passive mob XP")
    @Translatable.Desc("-1 inherits the shared kill reward in Advanced. Zero disables this reward; positive values set item XP per kill.")
    var weaponXpFromPassive: Int = -1
    @Translatable.Name("Hostile mob XP")
    @Translatable.Desc("-1 inherits the shared kill reward in Advanced. Zero disables this reward; positive values set item XP per kill.")
    var weaponXpFromHostile: Int = -1
    @Translatable.Name("Boss XP")
    @Translatable.Desc("-1 inherits the shared kill reward in Advanced. Zero disables this reward; positive values set item XP per kill.")
    @ConfigGroup.Pop
    var weaponXpFromBoss: Int = -1

    @Translatable.Name("Armor leveling")
    val armorGroup = ConfigGroup("armor", true)
    @Translatable.Name("Enable armor leveling")
    var armorLevelingEnabled: Boolean = true
    @Translatable.Name("Armor max level")
    @Translatable.Desc("Highest level each armor piece can earn (0 to 10000).")
    var armorMaxLevel: Int = 500
    @Translatable.Name("Armor gained per level")
    var armorPerLevel: Double = 0.1
    @Translatable.Name("Damage reduction per level (%)")
    var armorReductionPerLevel: Double = 0.1
    @Translatable.Name("Maximum reduction per armor piece (%)")
    @Translatable.Desc("Each worn piece contributes one quarter of this capped value to total damage reduction.")
    var armorMaxReduction: Double = 25.0
    @Translatable.Name("Armor formula")
    @Translatable.Desc("Item XP needed for the next armor level; x is the next level.")
    var armorFormula = ValidatedString(FormulaEngine.DEFAULT_ITEM_FORMULA)
    @Translatable.Name("Passive mob XP")
    @Translatable.Desc("-1 inherits the shared kill reward in Advanced. Zero disables this reward; positive values set item XP per kill.")
    var armorXpFromPassive: Int = -1
    @Translatable.Name("Hostile mob XP")
    @Translatable.Desc("-1 inherits the shared kill reward in Advanced. Zero disables this reward; positive values set item XP per kill.")
    var armorXpFromHostile: Int = -1
    @Translatable.Name("Boss XP")
    @Translatable.Desc("-1 inherits the shared kill reward in Advanced. Zero disables this reward; positive values set item XP per kill.")
    @ConfigGroup.Pop
    var armorXpFromBoss: Int = -1

    @Translatable.Name("Item breaking and repair")
    val breakageGroup = ConfigGroup("breakage", true)
    @Translatable.Name("Preserve eligible broken items")
    @Translatable.Desc("Items in playerex:unbreakable remain unusable at zero durability until repaired, while allowed preserved breaks remain.")
    var itemBreakingEnabled: Boolean = true
    @Translatable.Name("Unlimited preserved breaks")
    var infiniteItemBreaking: Boolean = false
    @Translatable.Name("Preserved breaks before destruction")
    @Translatable.Desc("How many times a repairable item survives breaking. Unlimited preserved breaks takes priority.")
    var timesItemCanBreak: Int = 3
    @Translatable.Name("Destroy broken Binding-cursed armor")
    var destroyCurseOfBinding: Boolean = true
    @Translatable.Name("Notify player when an item breaks")
    @ConfigGroup.Pop
    var messageOnItemBreak: Boolean = true

    @Translatable.Name("Health regeneration")
    val regenerationGroup = ConfigGroup("regeneration", true)
    @Translatable.Name("Regeneration interval")
    @Translatable.Desc("Once per second applies the regeneration attribute every 20 ticks. Every tick applies it 20 times as often.")
    @ConfigGroup.Pop
    var healthRegenerationLifecycle = HealthRegenerationLifecycle.ON_EVERY_SECOND

    @Translatable.Name("Relics: chest loot")
    val chestLootGroup = ConfigGroup("chestLoot", true)
    @Translatable.Name("Enable chest drops")
    var relicChestsHaveLoot: Boolean = true
    @Translatable.Name("Relic drop chance (%)")
    var relicChestChance: Int = 15
    @Translatable.Name("Lesser refund orb chance (%)")
    var relicChestLesserOrbChance: Int = 5
    @Translatable.Name("Greater refund orb chance (%)")
    var relicChestGreaterOrbChance: Int = 1
    @Translatable.Name("Tome chance (%)")
    @ConfigGroup.Pop
    var relicChestTomeChance: Int = 5

    @Translatable.Name("Relics: mob loot")
    val mobLootGroup = ConfigGroup("mobLoot", true)
    @Translatable.Name("Mob drop chance (%)")
    @Translatable.Desc("Chance per eligible kill, from 0 to 100. The weights below decide which reward drops.")
    var relicMobLootChance: Int = 5
    @Translatable.Name("Require a player kill")
    var relicOnlyPlayerKills: Boolean = false
    @Translatable.Name("Dragon drops reset stone")
    var relicDragonDropsStone: Boolean = true
    @Translatable.Name("Excluded mob IDs")
    @Translatable.Desc("Enter entity IDs such as minecraft:zombie to exclude those mobs from relic rolls.")
    var relicMobBlacklist: List<String> = emptyList()
    @Translatable.Name("Relic relative weight")
    @Translatable.Desc("Relative share of a successful mob drop, not a percentage chance. Zero removes this outcome.")
    var relicMobRelicWeight: Int = 50
    @Translatable.Name("Potion relative weight")
    @Translatable.Desc("Relative share of a successful mob drop, not a percentage chance. Zero removes this outcome.")
    var relicMobPotionWeight: Int = 30
    @Translatable.Name("Lesser Orb relative weight")
    @Translatable.Desc("Relative share of a successful mob drop, not a percentage chance. Zero removes this outcome.")
    var relicMobLesserOrbWeight: Int = 5
    @Translatable.Name("Greater Orb relative weight")
    @Translatable.Desc("Relative share of a successful mob drop, not a percentage chance. Zero removes this outcome.")
    var relicMobGreaterOrbWeight: Int = 1
    @Translatable.Name("Tome relative weight")
    @Translatable.Desc("Relative share of a successful mob drop, not a percentage chance. Zero removes this outcome.")
    @ConfigGroup.Pop
    var relicMobTomeWeight: Int = 10

    @Translatable.Name("Relics: dimension rarity rules")
    val dimensionLootGroup = ConfigGroup("dimensionLoot", true)
    @Translatable.Name("Enable dimension rules")
    var relicDimensionRulesEnabled: Boolean = true
    @Translatable.Name("Dimension rules")
    @Translatable.Desc("Each dimension uses eight values: mob drop multiplier %, then Common, Uncommon, Rare, Epic, Mythical, Legendary and Immortal acceptance %. Affects mob drops only.")
    @ConfigGroup.Pop
    var relicDimensionRules: Map<String, List<Int>> = mapOf("minecraft:overworld" to listOf(100, 100, 80, 50, 30, 15, 5, 1), "minecraft:the_nether" to listOf(100, 50, 70, 90, 80, 60, 30, 10), "minecraft:the_end" to listOf(100, 10, 30, 60, 90, 100, 80, 50))

    @Translatable.Name("Advanced: XP recovery and shared kill rewards")
    val advancedXpGroup = ConfigGroup("advancedXp", true)
    @Translatable.Name("Recovery interval (ticks)")
    var restorativeForceTicks: Int = 600
    @Translatable.Name("Recovery multiplier (%)")
    var restorativeForceMultiplier: Int = 110
    @Translatable.Name("XP retained by a chunk after collection (%)")
    @Translatable.Desc("95 retains 95% of the previous factor after an accepted orb; lower values reduce repeated XP farming more strongly.")
    var expNegationFactor: Int = 95
    @Translatable.Name("Passive mob XP")
    var itemXpFromPassive: Int = 10
    @Translatable.Name("Hostile mob XP")
    var itemXpFromHostile: Int = 20
    @Translatable.Name("Boss XP")
    @ConfigGroup.Pop
    var itemXpFromBoss: Int = 100

    fun toSnapshot(): PlayerExConfigSnapshot = PlayerExConfigSnapshot(
        limits = ProgressionLimits(maxPlayerLevel, maxAttributePoints, maxSchoolPoints, pointLimits),
        dimensionCapsEnabled = dimensionCapsEnabled,
        startingDimensionCap = startingDimensionCap,
        dimensionLevelCaps = dimensionLevelCaps.toMap(),
        relicDimensionRulesEnabled = relicDimensionRulesEnabled,
        relicDimensionRules = relicDimensionRules,
        relicChestsHaveLoot = relicChestsHaveLoot,
        relicChestChance = relicChestChance,
        relicChestLesserOrbChance = relicChestLesserOrbChance,
        relicChestGreaterOrbChance = relicChestGreaterOrbChance,
        relicChestTomeChance = relicChestTomeChance,
        relicOnlyPlayerKills = relicOnlyPlayerKills,
        relicDragonDropsStone = relicDragonDropsStone,
        relicMobLootChance = relicMobLootChance,
        relicMobRelicWeight = relicMobRelicWeight,
        relicMobPotionWeight = relicMobPotionWeight,
        relicMobLesserOrbWeight = relicMobLesserOrbWeight,
        relicMobGreaterOrbWeight = relicMobGreaterOrbWeight,
        relicMobTomeWeight = relicMobTomeWeight,
        relicMobBlacklist = relicMobBlacklist,
        disableUI = disableUI,
        resetOnDeath = resetOnDeath,
        weaponLevelingEnabled = weaponLevelingEnabled,
        armorLevelingEnabled = armorLevelingEnabled,
        weaponMaxLevel = weaponMaxLevel,
        armorMaxLevel = armorMaxLevel,
        weaponDamagePerLevel = weaponDamagePerLevel,
        armorPerLevel = armorPerLevel,
        armorReductionPerLevel = armorReductionPerLevel,
        armorMaxReduction = armorMaxReduction,
        weaponXpFromPassive = weaponXpFromPassive,
        weaponXpFromHostile = weaponXpFromHostile,
        weaponXpFromBoss = weaponXpFromBoss,
        armorXpFromPassive = armorXpFromPassive,
        armorXpFromHostile = armorXpFromHostile,
        armorXpFromBoss = armorXpFromBoss,
        itemXpFromPassive = itemXpFromPassive,
        itemXpFromHostile = itemXpFromHostile,
        itemXpFromBoss = itemXpFromBoss,
        healthRegenerationLifecycle = healthRegenerationLifecycle,
        messageOnItemBreak = messageOnItemBreak,
        destroyCurseOfBinding = destroyCurseOfBinding,
        itemBreakingEnabled = itemBreakingEnabled,
        infiniteItemBreaking = infiniteItemBreaking,
        timesItemCanBreak = timesItemCanBreak,
        skillPointsPerLevelUp = skillPointsPerLevelUp,
        restorativeForceTicks = restorativeForceTicks,
        restorativeForceMultiplier = restorativeForceMultiplier,
        expNegationFactor = expNegationFactor,
        levelFormula = levelFormula.get(),
        weaponFormula = weaponFormula.get(),
        armorFormula = armorFormula.get()
    )

    override fun onSyncClient() {
        PlayerExConfigState.replace(toSnapshot())
    }

    override fun onUpdateClient() {
        PlayerExConfigState.replace(toSnapshot())
    }

    override fun onUpdateServer(context: ServerUpdateContext) {
        PlayerExConfigState.replace(toSnapshot())
    }

    override fun fileType(): FileType = FileType.JSON5
}
