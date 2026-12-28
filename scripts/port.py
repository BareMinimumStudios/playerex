"""Assemble loader sources and resources from the shared tree plus version overrides."""

import json
import re
import sys
from pathlib import Path

mc = sys.argv[1]
if mc not in ("1.20.1", "26.3"):
    raise SystemExit("Expected 1.20.1 or 26.3")
modern = mc == "26.3"
src = Path("src")
out = Path("build") / mc / "port"
out.mkdir(parents=True, exist_ok=True)
seen = set()


def write(dest, content):
    seen.add(dest)
    dest.parent.mkdir(parents=True, exist_ok=True)
    if not dest.exists() or dest.read_bytes() != content:
        dest.write_bytes(content)


def legacy(name, s):
    if name.endswith(".kt"):
        s = (
            s.replace("RegistryFriendlyByteBuf", "FriendlyByteBuf")
            .replace(
                "net.minecraft.network.codec.StreamCodec", "com.bibireden.playerex.networking.StreamCodec"
            )
            .replace(
                "net.minecraft.network.protocol.common.custom.CustomPacketPayload",
                "com.bibireden.playerex.networking.CustomPacketPayload",
            )
        )
        s = s.replace("ResourceLocation.withDefaultNamespace(", "ResourceLocation(")
        s = re.sub(r"BuiltInRegistries.ATTRIBUTE.wrapAsHolder\((.*?)(?:\)(?=[)?,\s]|$))", r"\1", s)
        s = s.replace("getHolder(value.attribute).orElse(null)", "get(value.attribute)").replace(
            "getHolder(PlayerEXAttributes.LEVEL_ID).orElse(null)", "get(PlayerEXAttributes.LEVEL_ID)"
        )
        s = s.replace("snapshot.attribute().value()", "snapshot.attribute").replace(
            "snapshot.attribute()", "snapshot.attribute"
        )
        if name in ("PlayerExScreen.kt", "AttributePresentation.kt"):
            s = re.sub(r"\.withColor\((\w+)\)", r".withStyle { it.withColor(\1) }", s)
        s = s.replace(
            "renderBackground(g: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float)",
            "renderBackground(g: GuiGraphics)",
        ).replace("super.renderBackground(g, mouseX, mouseY, partialTick)", "super.renderBackground(g)")
        s = s.replace("import net.minecraft.world.item.enchantment.EnchantmentEffectComponents", "").replace(
            "EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)",
            "EnchantmentHelper.hasBindingCurse(stack)",
        )
        s = s.replace("import net.minecraft.core.component.DataComponents", "").replace(
            " || stack.has(DataComponents.HIDE_TOOLTIP) || stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)",
            "",
        )
        s = s.replace(
            ".serializedName",
            ".name.lowercase()" if name in ("ItemProgression.kt", "RelicEquipment.kt") else ".serializedName",
        )
        s = s.replace("context: TooltipContext", "context: Level?")
        if name == "RelicUtilityItems.kt" and "import net.minecraft.world.level.Level" not in s:
            s = s.replace(
                "import com.bibireden.playerex.PlayerEX",
                "import net.minecraft.world.level.Level\nimport com.bibireden.playerex.PlayerEX",
            )
        if name in ("RelicModels.kt", "PlayerExCommands.kt", "RelicUtilityItems.kt"):
            s = s.replace("\n\nimport ", "\n\nimport com.bibireden.playerex.item.*\nimport ", 1)
        if name == "ItemProgression.kt":
            s = s.replace("AttributeModifier(weaponBonus", "modifier(weaponBonus").replace(
                "AttributeModifier(armorBonus", "modifier(armorBonus"
            )
        if name == "RelicEquipment.kt":
            s = s.replace(
                "import net.minecraft.world.item.component.ItemAttributeModifiers",
                "import com.google.common.collect.ImmutableMultimap",
            )
            s = (
                s.replace("AttributeModifier(PlayerEX.id", "modifier(PlayerEX.id")
                .replace(".amount()", ".amount")
                .replace(".operation()", ".operation")
                .replace("AttributeModifier(original.id(),", "AttributeModifier(original.id, original.name,")
            )
            s = (
                s.replace(".durability(type.getDurability(15))", "")
                .replace(
                    "override fun getDefaultAttributeModifiers(): ItemAttributeModifiers = ItemAttributeModifiers.EMPTY",
                    "override fun getDefaultAttributeModifiers(slot: EquipmentSlot) = ImmutableMultimap.of<Attribute, AttributeModifier>()",
                )
                .replace(
                    "ArmorMaterials.GOLD.value().enchantmentValue()", "ArmorMaterials.GOLD.enchantmentValue"
                )
            )
        if name == "PlayerAttributeReconciler.kt":
            s = s.replace(
                "\n\nimport ",
                "\n\nimport com.bibireden.playerex.item.modifierUuid\nimport com.bibireden.playerex.item.modifier\nimport ",
                1,
            )
            s = (
                s.replace("removeModifier(modifierId)", "removeModifier(modifierId.modifierUuid())")
                .replace(
                    "instance.addOrUpdateTransientModifier(",
                    "if (instance.getModifier(modifierId.modifierUuid())?.amount == sanitized) return\n        instance.removeModifier(modifierId.modifierUuid())\n        instance.addTransientModifier(",
                )
                .replace("AttributeModifier(modifierId,", "modifier(modifierId,")
            )
        if name == "FabricAttachments.kt":
            s = re.sub(
                r'AttachmentRegistry.create\((PlayerEX.id\("(\w+)"\))\) \{ builder ->\s*builder(.*?)\n    }',
                lambda m: (
                    "AttachmentRegistry.builder<"
                    + ("PlayerExState" if m[2] == "player_state" else "ChunkExperienceState")
                    + ">()"
                    + m[3]
                    + ".buildAndRegister("
                    + m[1]
                    + ")"
                ),
                s,
                flags=re.DOTALL,
            )
        if name == "PlayerExFabricEntrypoint.kt":
            s = re.sub(".*DATA_COMPONENT_TYPE.*\n", "", s)
        s = (
            s.replace("net.neoforged.bus.api", "net.minecraftforge.eventbus.api")
            .replace("net.neoforged.neoforge", "net.minecraftforge")
            .replace("net.neoforged.", "net.minecraftforge.")
        )
        s = s.replace(
            "net.minecraftforge.common.NeoForge", "net.minecraftforge.common.MinecraftForge"
        ).replace("NeoForge.EVENT_BUS", "MinecraftForge.EVENT_BUS")
        if name == "PlayerExNeoForgeEntrypoint.kt":
            s = re.sub(
                ".*(?:NeoForgeIronSpells|RegisterPayloadHandlersEvent|addListener\\(::registerPayloads).*\\n",
                "",
                s,
            )
            s = (
                s[: s.index("        val components =")]
                + "        val relicItems = DeferredRegister.create(Registries.ITEM, PlayerEX.MOD_ID)\n"
                + s[s.index("        val relicFactories") :]
            )
            s = re.sub(r"        NeoForgeNetworking.registerPayloads\(event\)\s*}", "", s)
            s = s.replace(
                "class PlayerExNeoForgeEntrypoint(modBus: IEventBus) {",
                "class PlayerExNeoForgeEntrypoint {\n    private val modBus = thedarkcolour.kotlinforforge.forge.MOD_BUS",
            )
        if name == "NeoForgePlayerExAttributes.kt":
            s = s.replace(
                "BuiltInRegistries.ATTRIBUTE,\n", "net.minecraft.core.registries.Registries.ATTRIBUTE,\n"
            )
        if name == "NeoForgePlayerExClient.kt":
            s = (
                s.replace("common.EventBusSubscriber", "common.Mod.EventBusSubscriber")
                .replace("client.event.ClientTickEvent", "event.TickEvent")
                .replace(
                    "event: ClientTickEvent.Post) {",
                    "event: TickEvent.ClientTickEvent) { if (event.phase != TickEvent.Phase.END) return;",
                )
            )
    return s


def newer(name, s):
    s = s.replace("minecraft:generic.", "minecraft:").replace("minecraft:player.", "minecraft:")
    s = (
        s.replace("BuiltInRegistries.ATTRIBUTE.get(", "BuiltInRegistries.ATTRIBUTE.getValue(")
        .replace("BuiltInRegistries.ITEM.get(", "BuiltInRegistries.ITEM.getValue(")
        .replace("ATTRIBUTE.getHolder(", "ATTRIBUTE.get(")
    )
    s = s.replace(".dimension().location()", ".dimension().identifier()")
    s = (
        s.replace("projectile.AbstractArrow", "projectile.arrow.AbstractArrow")
        .replace("projectile.ThrownPotion", "projectile.throwableitemprojectile.ThrownPotion")
        .replace("ThrownPotion", "AbstractThrownPotion")
    )
    s = s.replace(
        ".requires { it.hasPermission(2) }", ".requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))"
    )
    s = s.replace("EntityType.ENDER_DRAGON", "net.minecraft.world.entity.EntityTypes.ENDER_DRAGON").replace(
        "EntityType.PLAYER", "net.minecraft.world.entity.EntityTypes.PLAYER"
    )
    if name in ("InventoryLinkButton.kt", "PlayerExScreen.kt"):
        s = (
            s.replace("renderWidget(", "extractWidgetRenderState(")
            .replace("renderBackground(", "extractBackground(")
            .replace("fun render(", "fun extractRenderState(")
            .replace("super.render(", "super.extractRenderState(")
        )
        s = (
            s.replace(".setScreen(", ".gui.setScreen(")
            .replace(".pushPose()", ".pushMatrix()")
            .replace(".popPose()", ".popMatrix()")
        )
        s = re.sub(r"(\.pose\(\)\.(?:translate|scale)\(.*?), (?:0|1|400)f\)", r"\1)", s)
        s = re.sub(
            r"(\btooltip) = Tooltip.create\((when \{.*?\n +\}|tr\(.*?\))\)",
            r"setTooltip(Tooltip.create(\2))",
            s,
            flags=re.DOTALL,
        )
        s = s.replace(
            'tooltip = Tooltip.create(Component.translatable("playerex.screen.title"))',
            'setTooltip(Tooltip.create(Component.translatable("playerex.screen.title")))',
        )
        s = s.replace("g.drawString(", "g.text(")
        s = re.sub(
            r"(g\.text\(.*?, )(color|if \(i == 0\) IVORY else WHITE)(, [a-z]+\))", r"\1opaque(\2)\3", s
        )
        s = s.replace("g.blit(", "g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ")
        s = (
            s.replace("w, h, 0f, 0f, tw, th, tw, th", "0f, 0f, w, h, tw, th, tw, th")
            .replace("w, h, u.toFloat(), v.toFloat(), sw, sh", "u.toFloat(), v.toFloat(), w, h, sw, sh")
            .replace("19, 55, 0f, 0f, 19, 55", "0f, 0f, 19, 55, 19, 55")
            .replace("9, 9, 0f, 0f, 13, 13", "0f, 0f, 9, 9, 13, 13")
        )
        s = (
            s.replace(
                'setTooltipForNextRenderPass(tr("level_progress", ClientPlayerExState.current().level, currentLevelCap()))',
                'g.setTooltipForNextFrame(tr("level_progress", ClientPlayerExState.current().level, currentLevelCap()), mouseX, mouseY)',
            )
            .replace(
                "setTooltipForNextRenderPass(attributeTooltip)",
                "setTooltipForNextRenderPass(attributeTooltip, net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner.INSTANCE, true)",
            )
            .replace("override fun setTooltipForNextRenderPass", "private fun setTooltipForNextRenderPass")
        )
    s = (
        s.replace("import org.lwjgl.glfw.GLFW", "")
        .replace(
            'InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, "key.categories.playerex"',
            '80, KeyMapping.Category.register(com.bibireden.playerex.PlayerEX.id("playerex"))',
        )
        .replace("client.screen == null", "client.gui.screen() == null")
    )
    s = s.replace(
        "it.withFont(font)", "it.withFont(net.minecraft.network.chat.FontDescription.Resource(font))"
    )
    s = s.replace(
        "HumanoidModel<LivingEntity>",
        "HumanoidModel<net.minecraft.client.renderer.entity.state.HumanoidRenderState>",
    )
    s = s.replace(
        'SimpleJsonResourceReloadListener(gson, "playerex/relic_weights")',
        'SimpleJsonResourceReloadListener<JsonElement>(net.minecraft.util.ExtraCodecs.JSON, net.minecraft.resources.FileToIdConverter.json("playerex/relic_weights"))',
    )
    s = s.replace("victim.spawnAtLocation(stack)", "victim.spawnAtLocation(level,stack)")
    s = s.replace(
        " || stack.has(DataComponents.HIDE_TOOLTIP) || stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)",
        " || stack.get(DataComponents.TOOLTIP_DISPLAY)?.hideTooltip() == true",
    )
    if name == "ItemProgression.kt":
        s = (
            s.replace("stack.item is SwordItem", "stack.`is`(net.minecraft.tags.ItemTags.SWORDS)")
            .replace(
                "stack.item is ArmorItem",
                "stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE)?.slot()?.isArmor == true",
            )
            .replace(
                "Equipable.get(stack)?.equipmentSlot",
                "stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE)?.slot()",
            )
        )
        for who in ["entity", "player"]:
            s = s.replace(
                who + ".armorSlots",
                "EquipmentSlot.entries.filter { it.isArmor }.map { " + who + ".getItemBySlot(it) }",
            )
    if name in ["RelicEquipment.kt", "RelicUtilityItems.kt"]:
        s = s.replace(
            "level: Level, entity: Entity, slot: Int, selected: Boolean",
            "level: net.minecraft.server.level.ServerLevel, entity: Entity, slot: net.minecraft.world.entity.EquipmentSlot?",
        )
        s = s.replace(
            "tooltip: MutableList<Component>, flag: TooltipFlag",
            "display: net.minecraft.world.item.component.TooltipDisplay, tooltip: java.util.function.Consumer<Component>, flag: TooltipFlag",
        )
        s = re.sub(r"tooltip \+= Component.translatable(.*)", r"tooltip.accept(Component.translatable\1)", s)
        s = s.replace(
            "RelicEquipment.tooltip(stack, tooltip)",
            "val lines = mutableListOf<Component>(); RelicEquipment.tooltip(stack, lines); lines.forEach(tooltip::accept)",
        )
        s = s.replace(
            "import net.minecraft.world.InteractionResultHolder",
            "import net.minecraft.world.InteractionResult",
        ).replace("InteractionResultHolder<ItemStack>", "InteractionResult")
        s = (
            re.sub(
                r"InteractionResultHolder.sidedSuccess\(stack, (?:true|false)\)",
                "InteractionResult.SUCCESS",
                s,
            )
            .replace("InteractionResultHolder.pass(stack)", "InteractionResult.PASS")
            .replace("InteractionResultHolder.fail(stack)", "InteractionResult.FAIL")
        )
        s = (
            s.replace("player.cooldowns.addCooldown(this,", "player.cooldowns.addCooldown(stack,")
            .replace(
                'player.displayClientMessage(Component.translatable("message.playerex.dragon_stone"), true)',
                'player.sendOverlayMessage(Component.translatable("message.playerex.dragon_stone"))',
            )
            .replace("player.serverLevel()", "player.level()")
        )
        s = s.replace(
            "(stack.item as? ArmorItem)?.equipmentSlot",
            "stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE)?.slot()",
        )
        s = s.replace("ArmorItem.Type.", "net.minecraft.world.item.equipment.ArmorType.")
        s = re.sub(
            r"class Armor\(type: ArmorItem.Type\).*?\n        override fun inventoryTick",
            """class Armor(id: String, type: net.minecraft.world.item.equipment.ArmorType) : Item(properties(id)
        .humanoidArmor(net.minecraft.world.item.equipment.ArmorMaterials.CHAINMAIL, type)
        .attributes(ItemAttributeModifiers.EMPTY).enchantable(25)) {
        override fun inventoryTick""",
            s,
            flags=re.DOTALL,
        )
        s = (
            s.replace(
                "class Accessory : Item(Properties()", "class Accessory(id: String) : Item(properties(id)"
            )
            .replace("class UtilityItem(private", "class UtilityItem(id: String, private")
            .replace("class HealthPotionItem(private", "class HealthPotionItem(id: String, private")
            .replace("Properties().rarity", "properties(id).rarity")
            .replace("Item(Properties().stacksTo", "Item(properties(id).stacksTo")
        )
        s = re.sub(
            r'"(\w+)" to \{ (UtilityItem|HealthPotionItem|Accessory|Armor)\(', r'"\1" to { \2("\1", ', s
        ).replace('", )', '")')
        s = s.replace(
            "    val factories:",
            """    private fun properties(id: String) = Item.Properties().setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, com.bibireden.playerex.PlayerEX.id(id)))
    val factories:""",
        )
        if name == "RelicEquipment.kt":
            s = s.replace(
                "import net.minecraft.world.item.*\n",
                "import net.minecraft.world.item.*\nimport net.minecraft.core.component.DataComponents\nimport net.minecraft.world.item.component.CustomModelData\n",
            )
        s = s.replace(
            "stack.set(PlayerExItemComponents.RELIC, state)",
            """assign(stack, state)
    }
    fun assign(stack: ItemStack, state: RelicState) {
        stack.set(PlayerExItemComponents.RELIC, state)
        stack.set(DataComponents.CUSTOM_MODEL_DATA, CustomModelData(listOf(state.rarity.toFloat()), emptyList(), emptyList(), emptyList()))""",
        )
    if name == "RelicUtilityItems.kt":
        s = s.replace("level !is ServerLevel || entity !is LivingEntity", "entity !is LivingEntity")
    if name == "RelicLoot.kt":
        s = s.replace("set(PlayerExItemComponents.RELIC, state)", "RelicEquipment.assign(this, state)")
    if name == "RelicArmorModels.kt":
        # Modern HumanoidModel resolves the hat as a child of the head.
        s = s.replace('"head", "hat", "body"', '"head", "body"').replace(
            'for (boneElement in geometry',
            'parts.getValue("head").addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO)\n'
            '            for (boneElement in geometry',
        )
        # Submission is deferred. Keep independent models so rendering the chest
        # cannot change part visibility on a previously submitted helmet.
        s = (
            s.replace("arrayOfNulls<Models>(7)", "arrayOfNulls<Models>(14)")
            .replace("get(rarity: Int)", "get(rarity: Int, helmet: Boolean)")
            .replace(
                "val index = rarity.coerceIn(0, 6)",
                "val index = rarity.coerceIn(0, 6) + if (helmet) 7 else 0",
            )
            .replace("bake(index).also", "bake(index % 7).also")
        )
        s = s.replace(
            "import net.minecraft.world.entity.LivingEntity",
            "import net.minecraft.client.renderer.entity.state.HumanoidRenderState",
        ).replace(
            "HumanoidModel<net.minecraft.client.renderer.entity.state.HumanoidRenderState>",
            "HumanoidModel<HumanoidRenderState>",
        )
    s = s.replace("playC2S()", "serverboundPlay()").replace("playS2C()", "clientboundPlay()")
    s = (
        s.replace("client.keybinding", "client.keymapping")
        .replace("KeyBindingHelper", "KeyMappingHelper")
        .replace("registerKeyBinding", "registerKeyMapping")
    )
    s = s.replace("itemgroup.v1.ItemGroupEvents", "creativetab.v1.CreativeModeTabEvents").replace(
        "ItemGroupEvents.modifyEntriesEvent", "CreativeModeTabEvents.modifyOutputEvent"
    )
    s = (
        s.replace("RegisterClientReloadListenersEvent", "AddClientReloadListenersEvent")
        .replace("event.registerReloadListener(", 'event.addListener(PlayerEX.id("armor"), ')
        .replace(", bus = EventBusSubscriber.Bus.MOD", "")
    )
    s = s.replace("AddReloadListenerEvent", "AddServerReloadListenersEvent").replace(
        "event.addListener(RelicWeights.Reload())",
        'event.addListener(PlayerEX.id("relic_weights"), RelicWeights.Reload())',
    )
    s = s.replace(
        "createDataComponents(PlayerEX.MOD_ID)",
        "createDataComponents(Registries.DATA_COMPONENT_TYPE, PlayerEX.MOD_ID)",
    )
    s = s.replace(
        "PacketDistributor.sendToServer(payload)",
        "net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(payload)",
    )
    if name == "NeoForgeAttachments.kt":
        s = s.replace(".CODEC)", '.CODEC.fieldOf("state"))')
    s = re.sub(".*NeoForgeIronSpells.*\n", "", s)
    s = re.sub("import .*RelicModels\n", "", s).replace("RelicModels.register()", "")
    return s


def adapt(name, s):
    if name == "MagicIntegration.kt":
        s = s.replace("import com.bibireden.playerex.platform.Platform", "")
        s = re.sub(
            r"fun ironEnabled\(\): Boolean = .*?\n +settings.mode .*", "fun ironEnabled(): Boolean = false", s
        )
    s = s.replace("PlayerEx 1.21.1 common", "PlayerEx " + mc + " common")
    if modern:
        s = s.replace("ResourceLocation", "Identifier").replace("GuiGraphics", "GuiGraphicsExtractor")
        s = newer(name, s)
        s = s.replace("extractWidgetRenderState(", "extractContents(").replace(
            "minecraft?.gui.setScreen", "minecraft?.gui?.setScreen"
        )
        s = s.replace("victim.type.`is`(bosses)", "victim.type.builtInRegistryHolder().`is`(bosses)").replace(
            "EntityType.WITHER", "net.minecraft.world.entity.EntityTypes.WITHER"
        )
        s = s.replace("victim.spawnAtLocation(item(", "victim.spawnAtLocation(level, item(")
    else:
        s = s.replace("ResourceLocation.fromNamespaceAndPath(", "ResourceLocation(").replace(
            "ResourceLocation.parse(", "ResourceLocation("
        )
        s = s.replace("Holder<Attribute>", "Attribute").replace("Holder<Attribute!>", "Attribute")
        s = (
            s.replace("ADD_VALUE", "ADDITION")
            .replace("ADD_MULTIPLIED_BASE", "MULTIPLY_BASE")
            .replace("ADD_MULTIPLIED_TOTAL", "MULTIPLY_TOTAL")
        )
        s = legacy(name, s)
    return s


for folder, part in [
    ("main", "common"),
    ("client", "common"),
    ("fabric/1.21.1", "fabric"),
    ("neoforge/1.21.1", "neoforge" if modern else "forge"),
]:
    for lang in ("java", "kotlin"):
        base = src / folder / lang
        for f in base.rglob("*"):
            if f.suffix not in (".kt", ".java") or f.name.startswith(
                (
                    "NeoForgeIronSpells",
                    "IronSpellsConfig",
                    "FabricSpellMana",
                    "SpellMana",
                    "FabricOptionalMixinPlugin",
                )
            ):
                continue
            if not modern and f.name in (
                "EquipmentTooltipPresentation.kt",
                "NeoForgeDurabilityMixin.java",
                "FabricDurabilityMixin.java",
            ):
                continue
            if modern and f.name in (
                "RelicModels.kt",
                "NeoForgeDurabilityMixin.java",
                "FabricDurabilityMixin.java",
                "NeoForgePlayerCombatMixin.java",
                "FabricPlayerCombatMixin.java",
            ):
                continue
            dest = out / part / f.relative_to(base)
            # Both ports use the baseline config until a compatible casting API is available.
            if f.name == "Configs.kt":
                f = src / "fabric/1.21.1" / lang / f.relative_to(base)
            if (src / mc / dest.relative_to(out)).is_file():
                continue
            write(dest, adapt(f.name, f.read_text(encoding="utf8")).encode())


def resource(f):
    path = f.relative_to(src / "main/resources").as_posix()
    data = f.read_bytes()
    if path.startswith("data/"):
        if not modern:
            path = path.replace("/tags/item/", "/tags/items/").replace("/recipe/", "/recipes/")
            if path.endswith("/tags/items/unbreakable.json"):
                tag = json.loads(data)
                tag["values"] = [
                    v
                    for v in tag["values"]
                    if v not in ["#minecraft:" + slot + "_armor" for slot in ["head", "chest", "leg", "foot"]]
                ]
                tag["values"].extend(["#playerex:armor", "playerex:head_relic", "playerex:chest_relic"])
                data = json.dumps(tag).encode()
            if path.endswith("/recipes/relic_shard.json"):
                recipe = json.loads(data)
                recipe["result"] = recipe["result"]["id"]
                data = json.dumps(recipe).encode()
        else:
            data = data.replace(b"minecraft:generic.", b"minecraft:").replace(
                b"minecraft:player.", b"minecraft:"
            )
            if path.endswith("/recipe/relic_shard.json"):
                recipe = json.loads(data)
                recipe["ingredient"] = "#playerex:relics"
                data = json.dumps(recipe).encode()
    if modern and path.startswith("assets/playerex/models/item/") and path.count("/") == 4:
        model = json.loads(data)
        item = {"type": "minecraft:model", "model": "playerex:item/" + f.stem}
        if "overrides" in model:
            variants = model.pop("overrides")
            item = {
                "type": "minecraft:range_dispatch",
                "property": "minecraft:custom_model_data",
                "fallback": item,
                "entries": [
                    {"threshold": i, "model": {"type": "minecraft:model", "model": v["model"]}}
                    for i, v in enumerate(variants, 1)
                ],
            }
            data = json.dumps(model).encode()
        write(out / "resources/assets/playerex/items" / f.name, json.dumps({"model": item}).encode())
    write(out / "resources" / path, data)


if not modern:
    write(
        out / "resources/pack.mcmeta",
        json.dumps({"pack": {"pack_format": 15, "description": "PlayerEx"}}).encode(),
    )


for f in (src / "main/resources").rglob("*"):
    if f.is_file():
        resource(f)
for f in (src / mc).rglob("*"):
    if f.is_file() and f.suffix in (".java", ".kt"):
        write(out / f.relative_to(src / mc), f.read_bytes())
for f in out.rglob("*"):
    if f.is_file() and f not in seen:
        f.unlink()
