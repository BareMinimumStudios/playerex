# PlayerEx settings and compatibility

## Change the level cap

Open **PlayerEx** in your mod settings and look for **Maximum player level**. Enter the level you want and choose **Done**. On a server, ask the host to make the change. You can do this in PlayerEx without editing Data Attributes.

For example, the settings below let you reach **level 150**, earn **two points per level**, and put up to **40 points in each attribute** and **20 in each spell school**.

<p align="center">
<a href="images/playerex-settings.webp"><img src="images/playerex-settings.webp" alt="Changing Maximum player level from 100 to 150 in PlayerEx" width="520"></a>
</p>

If you prefer editing files, these are the same four settings in `config/playerex/config.json5`. Update the matching lines in your existing file.

```json
{
  "maxPlayerLevel": 150,
  "maxAttributePoints": 40,
  "maxSchoolPoints": 20,
  "skillPointsPerLevelUp": 2
}
```

- Set a limit to `-1` to use your pack’s default. A limit of `0` stops new levels or spending in that category. Lowering a limit keeps the points you already spent.
- Want more room for Strength alone? Open **Individual point limits** and set `strength` to `60`. The other attributes keep their limit of 40.
- **Skill points per level up** only affects future levels.
- **Enable dimension level caps** lets you unlock a higher cap as you explore. The default route goes from level 10 in the Overworld to 20 in the Nether and then to your full cap in the End. You keep each unlock when you return home.

## Required dependencies

Use matching client and server builds. Every version needs Fzzy Config. Fabric also needs Fabric API and Fabric Language Kotlin. Forge and NeoForge need Kotlin for Forge.

| Minecraft | Java | Loaders | Data Attributes | Bundled Remnant |
| --- | --- | --- | --- | --- |
| 1.20.1 | 17 | Fabric, Forge | 3.2.0+ | 3.1.0 |
| 1.21.1 | 21 | Fabric, NeoForge | 3.1.1+ | 3.0.1 |
| 26.3 | 25 | Fabric, NeoForge | 3.2.0+ | 3.1.0 |

PlayerEx bundles Remnant and Crunch. You don’t need to install them separately.

WizardEx and RelicEx are deprecated as standalone addons because their content is built into PlayerEx 5.0.0. The old addon JARs are not compatible with this port.

## Optional integrations on 1.21.1

The 1.20.1 and 26.3 builds do not include the Iron’s casting adapter or the Fabric Spell Engine mana and rune hooks.

- Iron's Spells 'n Spellbooks 1.21.1-3.16.4 or newer: optional NeoForge-only native school progression, configurable attribute bonuses and server-side spell-level requirements. The API is compile-only; install Iron's and its own dependencies separately.
- Spell Power: external power/critical attributes and built-in WizardEx school progression.
- More RPG Library: additional Water, Earth, Air and Nature school attributes, alongside core Fire, Frost, Arcane, Healing, Lightning and Soul.
- Spell Engine: spell integration. Fabric mana substitution was verified against Spell Engine 1.10.9, Spell Power 1.6.0 and More RPG Library 2.7.2.
- Mana Attributes 2.9.1: Fabric-only mana capacity, regeneration, persistence and native networking/HUD. PlayerEx substitutes mana for missing consumable runes and eligible More RPG stones; ordinary reagents/arrows are not substituted. Minimum automatic cost is 20; external default capacity 10 is unchanged. Rune, infinity, creative and native exemptions take precedence. Mana-only spells without consumable rune costs are unchanged. No mana debt or spending damage bonus is added.
- Trinkets on Fabric / Curios on NeoForge: relic ring and amulet slots. Accessories is not used.
- Critical Strike: owns critical-hit execution when installed, avoiding duplicate PlayerEx critical rolls.
- Ranged Weapon API: external ranged attributes; absent values remain unavailable in the GUI.

Missing optional schools reject new allocations but retain saved owned points for refunds. Optional mod classloading remains isolated. Native relic armor rendering supports armor trims and does not require AzureLib, GeckoLib or Armor Model Lib.

Old binary addons and old owo UI extensions require a source port. No live CCA, Endec, owo networking, Additional Entity Attributes or Offline Player Cache dependency is restored.

Background integrated-server checks on Fabric and NeoForge covered Data Attributes 3.1.1, bundled Remnant 3.0.1, attribute allocation, death resets and saved dimension unlocks. The packaged NeoForge client also displayed both optional magic tabs together. Fabric used a development client. The optional Fabric mana layout and dedicated multiplayer were outside these checks.

## Configurable magic and dimension progression (5.1.0)

NeoForge's `config/playerex/magic.json5` is server-synced through Fzzy Config, including mode, per-school thresholds, casting exemptions and per-point native attribute bonus maps. Values for percentage-style Iron's attributes use 1.0 = 100%; maximum mana uses whole mana units. Defaults add 2 maximum mana, 0.5 percentage points of general spell power and summon damage, and 0.25 percentage points of cast-time reduction per effective Intelligence point; Focus adds 1 percentage point of mana regeneration and 0.25 percentage points of cooldown reduction. Each owned school point adds 1 percentage point of that school's power. Targets must be registered `irons_spellbooks:*` attribute IDs. Changing, removing or disabling rules removes obsolete PlayerEx modifiers on the next one-second update. PlayerEx modifiers are transient and use stable IDs, so reconnects do not stack bonuses. Native reductions may have additional diminishing returns inside Iron's.

Spell-level restrictions default off; scroll restrictions default off and creative bypass defaults on. If enabled, checks run on the server's cancellable pre-cast event for spellbooks, swords and optionally scrolls. Command/non-player casts and unrecognized addon schools are left alone. Owned allocation counts determine access independently of gear. A requirements list entry corresponds to each spell level, and higher levels than the configured list remain locked. Invalid lists fall back to the default. Nine built-in Iron's schools are supported; adding a completely new allocation school requires a registration change. Existing RPG Series relationships continue to use Data Attributes.

Open **PlayerEx > Player progression** on either loader. The server controls these settings. Leave a field at `-1` to inherit the pack default. Set it to `0` to stop new purchases. Lowering a limit keeps saved levels and allocations.

| Setting | Example | Effect |
| --- | --- | --- |
| `maxPlayerLevel` | 200 | Players can level past the usual 100. |
| `maxAttributePoints` | 80 | Each primary attribute can take 80 points. |
| `maxSchoolPoints` | 40 | Each RPG or Iron's school can take 40 points. |
| `pointLimits` | `{strength: 150, iron_school_ice: 20}` | Individual entries take priority. Remove an entry or set it to -1 to use its group limit. |

Use allocation names such as `spell_power_fire` for RPG Fire and `iron_school_fire` for Iron's Fire. Check casting thresholds before limiting a school. These settings govern progression, while Data Attributes still defines relationships and derived stats.

Both loaders expose `dimensionCapsEnabled`, `startingDimensionCap` and `dimensionLevelCaps` in the existing server config. Rules are re-evaluated from saved visits, bounded by the maximum player level. Visits survive death, reset stones and progression resets. Current dimensions are recorded on login and during play even while caps are disabled. Historical visits from before the update cannot be reconstructed. The feature does not grant levels or XP, alter the Nether portal, or lower existing levels.

## Pufferfish's Skills on NeoForge

PlayerEx 5.1.0 registers its base attributes in NeoForge's default player attribute supplier. This lets Pufferfish's Skills validate rewards such as `playerex:strength` without a dedicated adapter or an additional required dependency. Data Attributes still controls configured values, bounds and derived relationships. PlayerEx reconciliation changes only its own modifiers, retaining bonuses awarded by other mods; external bonuses do not become owned allocation points.
