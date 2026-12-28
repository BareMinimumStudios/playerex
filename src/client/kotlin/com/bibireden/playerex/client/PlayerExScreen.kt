package com.bibireden.playerex.client

import com.bibireden.playerex.api.attribute.PlayerEXAttributes
import com.bibireden.playerex.compat.magic.IronMagicRules
import com.bibireden.playerex.compat.magic.MagicIntegration
import com.bibireden.playerex.config.PlayerExConfigSnapshot
import com.bibireden.playerex.config.PlayerExConfigState
import com.bibireden.playerex.math.ProgressionMath
import com.bibireden.playerex.networking.PlayerExClientRequests
import com.bibireden.playerex.progression.DimensionProgression
import com.bibireden.playerex.state.ClientPlayerExState
import com.bibireden.playerex.state.PlayerExState
import java.util.Locale
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.FormattedCharSequence

class PlayerExScreen : Screen(tr("title")) {
    private enum class Page(val key: String, val icon: String) {
        COMBAT("combat", "icon_swords"), ATTRIBUTES("attributes", "icon_helix"), SPELLS("rpg_spells", "icon_bandage"), IRON("irons_spells", "icon_eye")
    }
    private enum class Control { TAB, SPEND, REFUND, MULTIPLIER, CLOSE, LEVEL, INVENTORY }
    private var displayedCost = 0
    private var costLevel = -1
    private var costAmount = -1
    private var costFormula: String? = null
    private var valuesTick = -1
    private data class StatText(val name: Component, val value: Component, val width: Int, val available: Boolean, val icon: Component?)
    private val shownValues = mutableMapOf<ResourceLocation, StatText>()
    private val primary = PlayerEXAttributes.PRIMARY_ATTRIBUTE_IDS.toList()
    private var allocationTargets = primary
    private var mana: ManaPresentation.Value? = null
    private val magicPage: Boolean get() = page == Page.SPELLS || page == Page.IRON
    private var activePages = emptyList<Page>()
    private val schoolCount get() = allocationTargets.size.coerceAtLeast(1)
    private val panelHeight: Int get() = when (page) {
        Page.IRON -> 328
        Page.SPELLS -> 288 + (schoolCount - 7).coerceAtLeast(0) * 13 + if (ManaPresentation.available) 26 else 0
        else -> 288
    }
    private val summaryY: Int get() = when (page) {
        Page.IRON -> panelHeight - 102
        else -> panelHeight - 86 - if (ManaPresentation.available) 26 else 0
    }

    // The label, its arrows and the matching power stat share one baseline.
    private fun allocationY(index: Int): Int {
        if (!magicPage) return 76 + index * 22
        val intervals = (schoolCount - 1).coerceAtLeast(1)
        // Leave the last bar clear of the centered summary heading.
        val lastRow = summaryY - if (schoolCount <= 6) 25 else 21
        return 74 + index * min(lastRow - 74, intervals * 24) / intervals
    }

    private fun availableSchools(target: Page = page) = minecraft?.player?.let { player ->
        val schools = if (target == Page.IRON) PlayerEXAttributes.IRON_SCHOOL_IDS else PlayerEXAttributes.RPG_SCHOOL_IDS
        schools.keys.filter { PlayerEXAttributes.schoolAvailable(player, it) }
    } ?: emptyList()
    private fun availablePages() = listOf(Page.COMBAT, Page.ATTRIBUTES) +
        listOf(Page.SPELLS, Page.IRON).filter { availableSchools(it).isNotEmpty() }
    private val icons = listOf("icon_heart", "icon_arm", "icon_bow", "icon_helix", "icon_clover", "icon_eye")
    private val spend = mutableListOf<Button>()
    private val refunds = mutableListOf<Button>()
    private lateinit var levelButton: Button
    private var page = Page.ATTRIBUTES
    private var pageTitle: Component = Component.empty()
    private var playerName: Component = Component.empty()
    private var originX = 0
    private var originY = 0
    private var scale = 1f
    private var ticks = 0
    private var nextRequestTick = 0
    private var flashedAllocation: ResourceLocation? = null
    private var flashEnd = 0
    private var allocationAmount = 1
    private var levelAmount = 1
    private val ids = mutableMapOf<String, ResourceLocation>()
    private var hoveredAttribute: ResourceLocation? = null
    private var tooltipId: ResourceLocation? = null
    private var tooltipTick = -1
    private var attributeTooltip = emptyList<FormattedCharSequence>()
    private var tipLines = emptyList<FormattedCharSequence>()
    private var tipPositioner: ClientTooltipPositioner? = null

    override fun init() {
        activePages = availablePages()
        if (page !in activePages) page = Page.ATTRIBUTES
        pageTitle = tr(page.key)
        playerName = Component.literal(minecraft?.player?.gameProfile?.name.orEmpty())
        allocationTargets = if (magicPage) availableSchools() else primary
        // Fit whole physical pixels per glyph pixel, even when the GUI scale is too large.
        val window = minecraft!!.window
        val guiScale = window.guiScale.toFloat()
        // Reserve the outer margin in physical pixels so it does not grow with GUI scale.
        val fit = min((window.width - 10f) / (PANEL_WIDTH + 20), (window.height - 8f) / (panelHeight + TAB_HEIGHT))
        val pixels = min(guiScale, fit).toInt()
        scale = if (pixels > 0) pixels / guiScale else (fit / guiScale).coerceAtLeast(0.25f)
        originX = ((width - PANEL_WIDTH * scale) / 2).toInt()
        originY = ((height - (panelHeight - TAB_HEIGHT) * scale) / 2).toInt()
        lastState = null
        spend.clear()
        refunds.clear()
        tooltipId = null
        shownValues.clear()
        val tabGap = 4
        // Reserve more space for Attributes when both magic systems are present.
        val widths = activePages.map { tab ->
            if (activePages.size < 4) 102 else when (tab) {
                Page.ATTRIBUTES -> 88
                Page.COMBAT -> 76
                else -> 70
            }
        }
        var tabX = (PANEL_WIDTH - widths.sum() - tabGap * (activePages.size - 1)) / 2
        activePages.forEachIndexed { i, tab ->
            val label = if (activePages.size == 4 && tab == Page.SPELLS) tr("tab_rpg") else tr("tab_${tab.key}")
            button(tabX, -TAB_HEIGHT, widths[i], TAB_HEIGHT, label, control = Control.TAB, tab = tab) {
                page = tab; tooltipId = null; rebuildWidgets()
            }.tooltip = Tooltip.create(tr(tab.key))
            tabX += widths[i] + tabGap
        }
        button(PANEL_WIDTH - 20, 5, 14, 16, tr("close"), control = Control.CLOSE) { onClose() }
            .tooltip = Tooltip.create(tr("close_hint"))
        button(PANEL_WIDTH + 1, 63, 12, 21, tr("inventory"), control = Control.INVENTORY) {
            minecraft?.player?.let { minecraft?.setScreen(InventoryScreen(it)) }
        }.tooltip = Tooltip.create(tr("inventory"))
        if (page != Page.COMBAT) {
            button(LEFT_END - 25, 49, 25, 16, Component.literal("×$allocationAmount"), control = Control.MULTIPLIER) {
                allocationAmount = nextAmount(allocationAmount); rebuildWidgets()
            }.tooltip = Tooltip.create(tr("amount_hint"))
            allocationTargets.forEachIndexed { i, id ->
                val y = allocationY(i)
                refunds += button(REFUND_X, y - 3, ARROW_SIZE, ARROW_SIZE, tr("refund_hint"), control = Control.REFUND) {
                    request { PlayerExClientRequests.refund(id, allocationAmount) }
                }
                spend += button(SPEND_X, y - 3, ARROW_SIZE, ARROW_SIZE, tr("spend_hint"), control = Control.SPEND) {
                    request { PlayerExClientRequests.skill(id, allocationAmount) }
                }
            }
        }
        button(PANEL_WIDTH - 68, panelHeight - 38, 25, 16, Component.literal("×$levelAmount"), control = Control.MULTIPLIER) {
            levelAmount = nextAmount(levelAmount); rebuildWidgets()
        }.tooltip = Tooltip.create(tr("level_amount_hint"))
        levelButton = button(PANEL_WIDTH - 35, panelHeight - 24, 16, 20, tr("level_hint"), control = Control.LEVEL) {
            request { PlayerExClientRequests.level(levelAmount) }
        }.also { it.tooltip = Tooltip.create(tr("level_hint")) }
        updateButtons()
    }

    /** Keep native input/focus/narration; draw asset-backed controls instead of vanilla rectangles. */
    private inner class ArtButton(private val lx: Int, private val ly: Int, private val lw: Int, private val lh: Int,
        label: Component, private val tab: Page?, private val control: Control, action: () -> Unit) :
        Button(originX + (lx * scale).toInt(), originY + (ly * scale).toInt(),
            (lw * scale).toInt().coerceAtLeast(1), (lh * scale).toInt().coerceAtLeast(1),
            label, OnPress { action() }, DEFAULT_NARRATION) {
        override fun renderWidget(g: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
            g.pose().pushPose(); g.pose().translate(originX + lx * scale, originY + ly * scale, 0f); g.pose().scale(scale, scale, 1f)
            val selected = tab == page
            val arrow = control == Control.SPEND || control == Control.REFUND
            val color = when {
                control == Control.CLOSE -> if (isHoveredOrFocused) 0xFF9182 else 0xDE6750
                !active && arrow -> 0x79796F
                !active -> MUTED
                isHoveredOrFocused -> 0xFFF8DD
                control == Control.LEVEL -> 0xFFDB73
                arrow -> GOLD
                selected -> IVORY
                else -> WHITE
            }
            when (control) {
                Control.SPEND, Control.REFUND -> {
                    val direction = if (control == Control.SPEND) 1 else -1
                    for (i in 0..3) {
                        val x = lw / 2 + (i - 1) * direction
                        g.fill(x, lh / 2 - 3 + i, x + 1, lh / 2 + 4 - i, opaque(color))
                    }
                }
                Control.CLOSE -> {
                    for (i in -3..3) {
                        g.fill(lw / 2 + i, lh / 2 + i, lw / 2 + i + 1, lh / 2 + i + 1, opaque(color))
                        g.fill(lw / 2 + i, lh / 2 - i, lw / 2 + i + 1, lh / 2 - i + 1, opaque(color))
                    }
                }
                Control.LEVEL -> {
                    // Center the vanilla glyph and its one-pixel shadow inside the stone inset.
                    g.drawString(font, "+", (lw - font.width("+")) / 2, (lh - 6) / 2, color, true)
                }
                Control.INVENTORY -> InventoryLinkButton.drawIcon(g, lw, lh)
                Control.MULTIPLIER -> {
                    centered(g, message, lw / 2, 1, if (isHoveredOrFocused) GOLD else WHITE)
                    assetSlice(g, "small_divider", 1, lh - 6, 4, 6, 0, 0, 4, 6, 79, 6)
                    assetSlice(g, "small_divider", 5, lh - 6, lw - 10, 6, 40, 0, 1, 6, 79, 6)
                    assetSlice(g, "small_divider", lw - 5, lh - 6, 4, 6, 75, 0, 4, 6, 79, 6)
                }
                Control.TAB -> if (tab != null) {
                    drawTab(g, lw)
                    if (selected) {
                        g.fillGradient(9, 5, lw - 9, lh - 2, 0x04FFB541, 0x3FFFB541)
                        g.fill(11, lh - 2, lw - 11, lh - 1, opaque(GOLD))
                    }
                    val caption = fitLabel(message, lw - 30)
                    val start = (lw - 16 - font.width(caption)) / 2
                    texture(g, tab.icon, start, 6, 13, 13, 13, 13)
                    g.drawString(font, caption, start + 16, 9, color, true)
                }
            }
            g.pose().popPose()
        }
    }
    private fun button(x: Int, y: Int, w: Int, h: Int, label: Component,
        control: Control, tab: Page? = null, action: () -> Unit): Button = addRenderableWidget(ArtButton(x, y, w, h, label, tab, control, action))
    private fun request(action: () -> Unit) {
        if (ticks < nextRequestTick) return
        action(); nextRequestTick = ticks + 5; updateButtons()
    }
    override fun tick() {
        ticks++
        if (PlayerExConfigState.current().disableUI) { onClose(); return }
        if (minecraft?.player == null) onClose()
        else if (activePages != availablePages() || (magicPage && allocationTargets != availableSchools())) rebuildWidgets()
        else updateButtons()
        mana = minecraft?.player?.let(ManaPresentation::value)
    }
    private var lastState: PlayerExState? = null
    private var lastConfig: PlayerExConfigSnapshot? = null
    private var lastXp = -1
    private var lastReady = false

    private fun updateButtons() {
        val state = ClientPlayerExState.current()
        val ready = minecraft?.player != null && ticks >= nextRequestTick
        val config = PlayerExConfigState.current()
        val xp = minecraft?.player?.experienceLevel ?: 0
        // Refresh periodically for datapack changes that do not replace the player state.
        if (lastState === state && lastConfig === config && lastXp == xp && lastReady == ready && ticks % 20 != 0) return
        // A rejected request never changes the synced allocation, so it never flashes.
        val previous = lastState
        if (previous != null && previous !== state) {
            val increased = allocationTargets.firstOrNull { id ->
                (state.allocations[id] ?: 0) > (previous.allocations[id] ?: 0)
            }
            if (increased != null) {
                flashedAllocation = increased
                flashEnd = ticks + FLASH_TICKS
            } else if (state.allocations != previous.allocations) {
                flashedAllocation = null
            }
        }
        lastState = state
        lastConfig = config
        lastXp = xp
        lastReady = ready
        displayedCost = cost()
        allocationTargets.forEachIndexed { i, id ->
            if (i < spend.size) {
                val count = state.allocations[id] ?: 0
                val limit = PlayerEXAttributes.cap(id)
                val remaining = (limit - count).coerceAtLeast(0)
                spend[i].active = ready && state.skillPoints >= allocationAmount && remaining >= allocationAmount
                spend[i].tooltip = Tooltip.create(when {
                    remaining < allocationAmount -> tr("points_left", remaining, limit)
                    state.skillPoints < allocationAmount -> tr("missing_points", allocationAmount - state.skillPoints)
                    allocationAmount == 1 -> tr("spend_one")
                    else -> tr("spend_count", allocationAmount)
                })
                refunds[i].active = ready && state.refundablePoints >= allocationAmount && count >= allocationAmount
                refunds[i].tooltip = Tooltip.create(when {
                    count < allocationAmount -> tr("owned_points", count)
                    state.refundablePoints < allocationAmount -> tr("missing_refunds", allocationAmount - state.refundablePoints)
                    else -> tr("refund_hint")
                })
            }
        }
        val cap = currentLevelCap()
        val remaining = (cap - state.level).coerceAtLeast(0)
        levelButton.active = ready && remaining >= levelAmount && xp >= displayedCost
        levelButton.tooltip = Tooltip.create(when {
            remaining == 0 && cap < PlayerEXAttributes.cap(PlayerEXAttributes.LEVEL_ID) -> tr("dimension_cap_hint", cap)
            remaining == 0 -> tr("level_limit", cap)
            remaining < levelAmount -> tr("smaller_batch", remaining)
            xp < displayedCost -> tr("missing_xp", displayedCost - xp)
            levelAmount == 1 -> tr("buy_level", displayedCost)
            else -> tr("buy_levels", levelAmount, displayedCost)
        })
    }

    private fun currentLevelCap(): Int = DimensionProgression.maximum(
        ClientPlayerExState.current(), PlayerEXAttributes.cap(PlayerEXAttributes.LEVEL_ID))

    private fun cost(): Int {
        val level = ClientPlayerExState.current().level
        val formula = PlayerExConfigState.current().levelFormula
        if (costLevel == level && costAmount == levelAmount && costFormula == formula) return displayedCost
        costLevel = level; costAmount = levelAmount; costFormula = formula
        val target = (level.toLong() + levelAmount).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return ProgressionMath.costBetweenLevels(level, target) {
            PlayerExConfigState.formulaEngine().levelCost(it.toDouble())
        }
    }
    private fun nextAmount(current: Int): Int = AMOUNTS[(AMOUNTS.indexOf(current) + 1) % AMOUNTS.size]

    // Screen.render normally draws the background before widgets. Do that pass BEFORE our artwork.
    override fun renderBackground(g: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) { }
    override fun render(g: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.renderBackground(g, mouseX, mouseY, partialTick)
        hoveredAttribute = null
        if (valuesTick != ticks) { shownValues.clear(); valuesTick = ticks }
        g.pose().pushPose(); g.pose().translate(originX.toFloat(), originY.toFloat(), 0f); g.pose().scale(scale, scale, 1f)
        frame(g)
        texture(g, "ivy", PANEL_WIDTH - 45, -12, 61, 89, 61, 89)
        texture(g, "right_tab", PANEL_WIDTH - 1, 45, 19, 55, 19, 55)
        displayText(g, pageTitle, PANEL_WIDTH / 4 - 4, 9, 146, GOLD, shadow = true)
        displayText(g, playerName, PANEL_WIDTH * 3 / 4 - 15, 10, 126, 0x302519)
        if (page != Page.COMBAT) pointBalance(g)
        when (page) {
            Page.ATTRIBUTES -> attributes(g, mouseX, mouseY)
            Page.COMBAT -> combat(g, mouseX, mouseY)
            Page.SPELLS, Page.IRON -> spells(g, mouseX, mouseY)
        }
        footer(g); g.pose().popPose()
        super.render(g, mouseX, mouseY, partialTick)
        if (inside(mouseX, mouseY, 7, panelHeight - 37, 36, 33)) {
            setTooltipForNextRenderPass(tr("level_progress", ClientPlayerExState.current().level, currentLevelCap()))
        }
        hoveredAttribute?.let { id -> minecraft?.player?.let { player ->
            if (tooltipId != id || tooltipTick != ticks) {
                tooltipId = id
                tooltipTick = ticks
                val wrap = min(256, (width / scale).toInt() - 24).coerceAtLeast(80)
                val lines = AttributePresentation.tooltip(player, id) + pointTooltip(id) + schoolRequirementTooltip(id)
                attributeTooltip = lines.flatMap { font.split(it, wrap) }
            }
            setTooltipForNextRenderPass(attributeTooltip)
        } }
        tipPositioner?.let { drawTooltip(g, it, mouseX, mouseY) }
        tipPositioner = null
        tipLines = emptyList()
    }

    // Both native button hints and attribute details use the screen's deferred tooltip
    // queue. Preserve the supplied positioner for keyboard focus and mouse hover.
    override fun setTooltipForNextRenderPass(
        lines: List<FormattedCharSequence>, positioner: ClientTooltipPositioner, replace: Boolean
    ) {
        if (replace || tipPositioner == null) {
            tipLines = lines
            tipPositioner = positioner
        }
    }

    private fun drawTooltip(g: GuiGraphics, positioner: ClientTooltipPositioner, mx: Int, my: Int) {
        if (tipLines.isEmpty()) return
        val lineHeight = font.lineHeight + 1
        val gap = if (tipLines.size > 1) 3 else 0
        val w = tipLines.maxOf { font.width(it) } + 12
        val h = tipLines.size * lineHeight + gap + 8
        val fit = minOf(scale, (width - 8f) / w, (height - 8f) / h)
        val scaledWidth = (w * fit).toInt()
        val scaledHeight = (h * fit).toInt()
        val pos = positioner.positionTooltip(width, height, mx, my, scaledWidth, scaledHeight)
        val x = pos.x().coerceIn(3, width - scaledWidth - 3)
        val y = pos.y().coerceIn(3, height - scaledHeight - 3)
        g.pose().pushPose()
        g.pose().translate(x.toFloat(), y.toFloat(), 400f)
        g.pose().scale(fit, fit, 1f)
        g.fill(1, 2, w + 2, h + 2, 0x60000000)
        g.fillGradient(0, 0, w, h, 0xFFB29965.toInt(), 0xFF796343.toInt())
        g.fillGradient(1, 1, w - 1, h - 1, 0xFF282521.toInt(), 0xFF15181A.toInt())
        tipLines.forEachIndexed { i, line ->
            val top = 5 + i * lineHeight + if (i == 0) 0 else gap
            g.drawString(font, line, 6, top, if (i == 0) IVORY else WHITE, false)
        }
        g.pose().popPose()
    }
    private fun pointTooltip(id: ResourceLocation): List<Component> {
        if (id !in PlayerEXAttributes.ALLOCATION_ATTRIBUTE_IDS) return emptyList()
        val count = ClientPlayerExState.current().allocations[id] ?: 0
        val cap = PlayerEXAttributes.cap(id)
        if (cap == Int.MAX_VALUE) return emptyList()
        val hint = when {
            count > cap -> tr("points_retained")
            cap == 0 -> tr("points_locked")
            count == cap -> tr("points_full")
            count == cap - 1 -> tr("point_available")
            else -> tr("points_available", cap - count)
        }
        return listOf(tr("allocation_status", count, cap).copy().withColor(GOLD), hint)
    }

    private fun schoolRequirementTooltip(id: ResourceLocation): List<Component> {
        if (id !in PlayerEXAttributes.IRON_SCHOOL_IDS) return emptyList()
        val settings = MagicIntegration.settings
        if (!settings.restrictSpellLevels) return listOf(tr("iron_requirements_off"))
        val points = ClientPlayerExState.current().allocations[id] ?: 0
        val thresholds = settings.requirements("irons_spellbooks:" + id.path.removePrefix("iron_school_"))
        val allowed = IronMagicRules.allowedLevel(points, thresholds)
        return listOf(tr("iron_unlocked_level", allowed)) +
            if (allowed < thresholds.size) listOf(tr("iron_next_level", allowed + 1, thresholds[allowed])) else emptyList()
    }
    private fun drawTab(g: GuiGraphics, width: Int) {
        // Preserve the original bevels. Extend only the flat central column and side rails.
        fun strip(x: Int, w: Int, u: Int, sourceWidth: Int) {
            assetSlice(g, "top_tab", x, 0, w, 10, u, 0, sourceWidth, 10, 36, 19)
            assetSlice(g, "top_tab", x, 10, w, TAB_HEIGHT - 19, u, 10, sourceWidth, 1, 36, 19)
            assetSlice(g, "top_tab", x, TAB_HEIGHT - 9, w, 9, u, 10, sourceWidth, 9, 36, 19)
        }
        strip(0, 10, 0, 10)
        strip(10, width - 20, 18, 1)
        strip(width - 10, 10, 26, 10)
    }

    private fun panelBackground(g: GuiGraphics) {
        val left = 5
        val right = PANEL_WIDTH - left
        val top = 25
        val bottom = panelHeight - 5
        val mid = PANEL_WIDTH / 2

        // Tile the vanilla advancements stone at its native scale under a dark wash.
        // Leave the frame, crest, header plates and controls in their original colours.
        g.blit(STONE, left, top, 0f, 0f, right - left, bottom - top, 16, 16)
        g.fillGradient(left, top, right, bottom, 0xCE18150F.toInt(), 0xDF060D10.toInt())
        g.fillGradient(left, top, right, top + 19, 0x99000000.toInt(), 0)
        g.fillGradient(left, bottom - 48, right, bottom, 0, 0x94000000.toInt())

        // Taper a short shadow inward from each corner, beneath the original frame.
        for (step in 1..5) {
            val inset = step * 7
            g.fillGradient(left, top, left + inset, top + 56, 0x15000000, 0)
            g.fillGradient(right - inset, top, right, top + 56, 0x15000000, 0)
            g.fillGradient(left, bottom - 68, left + inset, bottom, 0, 0x15000000)
            g.fillGradient(right - inset, bottom - 68, right, bottom, 0, 0x15000000)
        }

        // Stop before the full-width magic summary or the health and oxygen bars.
        val end = when (page) {
            Page.ATTRIBUTES -> panelHeight - 76
            Page.COMBAT -> panelHeight - 44
            else -> summaryY - 8
        }
        g.fillGradient(mid - 1, 49, mid + 1, end, 0x60B7975D, 0x16B7975D)
        g.fill(mid - 2, end - 2, mid + 2, end, 0x669F895D)
        g.fill(mid - 1, end - 3, mid + 1, end + 1, 0x889F895D.toInt())
    }

    private fun frame(g: GuiGraphics) {
        panelBackground(g)
        // The crest's diagonal stonework extends beyond the shield itself.
        // Keep source columns 56..119 together; stretch only the plain header rails.
        val capWidth = 56
        val crestWidth = 64
        val crestLeft = (PANEL_WIDTH - crestWidth) / 2
        val railWidth = crestLeft - capWidth
        slice(g, 0, 0, capWidth, 50, 0, 0, capWidth, 50)
        slice(g, capWidth, 0, railWidth, 29, 48, 0, 1, 29)
        slice(g, crestLeft, 0, crestWidth, 50, capWidth, 0, crestWidth, 50)
        slice(g, crestLeft + crestWidth, 0, railWidth, 29, 128, 0, 1, 29)
        slice(g, PANEL_WIDTH - capWidth, 0, capWidth, 50, 120, 0, capWidth, 50)
        // Keep the badge, tapered bezel and level button attached to the original frame.
        val bottom = panelHeight - 40
        slice(g, 0, 50, 6, bottom - 50, 0, 100, 6, 1)
        slice(g, PANEL_WIDTH - 6, 50, 6, bottom - 50, 170, 100, 6, 1)
        slice(g, 0, bottom, 110, 40, 0, 164, 110, 40)
        slice(g, 110, bottom, PANEL_WIDTH - 176, 40, 110, 164, 1, 40)
        slice(g, PANEL_WIDTH - 66, bottom, 66, 40, 110, 164, 66, 40)
    }
    private fun allocationRow(g: GuiGraphics, id: ResourceLocation, x: Int, y: Int) {
        val count = ClientPlayerExState.current().allocations[id] ?: 0
        val cap = PlayerEXAttributes.cap(id)
        val label = Component.literal(if (cap == Int.MAX_VALUE) count.toString() else "$count/$cap")
        val tint = when {
            cap == 0 -> MUTED
            count >= cap -> 0xA9DA94
            else -> GOLD
        }
        text(g, fitLabel(AttributePresentation.name(id), REFUND_X - x - 2), x, y, if (cap == 0) MUTED else WHITE)
        val valueWidth = SPEND_X - REFUND_X - ARROW_SIZE
        displayText(g, label, SPEND_X - valueWidth / 2, y, valueWidth, tint)
        if (cap in 1 until Int.MAX_VALUE) {
            val top = y + if (magicPage) 10 else 12
            val width = LEFT_END - x - 3
            val filled = if (count > 0) (width.toLong() * count / cap).coerceIn(1L, width.toLong()).toInt() else 0
            g.fill(x - 1, top - 1, x + width + 1, top + 3, 0xFF151515.toInt())
            g.fill(x, top - 1, x + width, top, 0xFF776F5C.toInt())
            g.fill(x, top, x + width, top + 2, 0xFF393936.toInt())
            if (filled > 0) g.fill(x, top, x + filled, top + 2, opaque(tint))
            // Visual divisions of the cap, independent of spell unlock requirements.
            val divisions = min(cap, 4)
            for (step in 1 until divisions) {
                val offset = width * step / divisions
                val mark = if (offset < filled) 0xFF997335 else 0xFF96886B
                g.fill(x + offset, top - 1, x + offset + 1, top + 2, mark.toInt())
            }
        }
    }

    private fun pointBalance(g: GuiGraphics) {
        val state = ClientPlayerExState.current()
        text(g, tr("skill_points", state.skillPoints), 12, 48, GOLD)
        text(g, tr("refund_points", state.refundablePoints), 12, 60, if (state.refundablePoints > 0) WHITE else MUTED)
    }

    private fun attributes(g: GuiGraphics, mx: Int, my: Int) {
        primary.forEachIndexed { i, id ->
            val y = allocationY(i)
            highlight(g, id, y, mx, my)
            texture(g, icons[i], 12, y - 2, 13, 13, 13, 13)
            allocationRow(g, id, 28, y)
        }
        heading(g, "vitality", "icon_heart", RIGHT_COLUMN, 48)
        stat(g, "playerex:health_regeneration", RIGHT_COLUMN, 69, mx, my)
        stat(g, "playerex:heal_amplification", RIGHT_COLUMN, 86, mx, my)
        stat(g, "minecraft:generic.movement_speed", RIGHT_COLUMN, 103, mx, my)
        heading(g, "resistances", "icon_bandage", RIGHT_COLUMN, 126)
        RESISTANCE_TYPES.forEachIndexed { i, id -> stat(g, "playerex:${id}_resistance", RIGHT_COLUMN, 147 + i * 15, mx, my) }
        minecraft?.player?.let { player ->
            centered(g, tr("health", AttributePresentation.shortNumber(player.health.toDouble()), AttributePresentation.shortNumber(player.maxHealth.toDouble())), 12 + COLUMN_WIDTH / 2, panelHeight - 68, WHITE)
            bar(g, 20, panelHeight - 57, COLUMN_WIDTH - 16, "progress_bar_red", player.health / player.maxHealth.toDouble())
            centered(g, tr("oxygen", player.airSupply.coerceAtLeast(0), player.maxAirSupply), RIGHT_COLUMN + COLUMN_WIDTH / 2, panelHeight - 68, WHITE)
            bar(g, RIGHT_COLUMN + 8, panelHeight - 57, COLUMN_WIDTH - 16, "progress_bar_blue", player.airSupply / player.maxAirSupply.toDouble())
        }
    }
    private fun combat(g: GuiGraphics, mx: Int, my: Int) {
        heading(g, "melee", "icon_swords", 12, 48)
        MELEE_STATS
            .forEachIndexed { i, id -> stat(g, id, 12, 69 + i * 16, mx, my) }
        heading(g, "defense", "icon_shield", 12, 145)
        DEFENSE_STATS
            .forEachIndexed { i, id -> stat(g, id, 12, 166 + i * 15, mx, my) }
        heading(g, "ranged", "icon_bow", RIGHT_COLUMN, 48)
        RANGED_STATS
            .forEachIndexed { i, id -> stat(g, id, RIGHT_COLUMN, 69 + i * 16, mx, my) }
        heading(g, "miscellaneous", "icon_running", RIGHT_COLUMN, 145)
        MISCELLANEOUS_STATS
            .forEachIndexed { i, id -> stat(g, id, RIGHT_COLUMN, 166 + i * 15, mx, my) }
    }
    private fun spells(g: GuiGraphics, mx: Int, my: Int) {
        heading(g, "spell_power", "icon_helix", RIGHT_COLUMN, 48)
        allocationTargets.forEachIndexed { i, allocation ->
            val y = allocationY(i)
            highlight(g, allocation, y, mx, my)
            SpellSchoolSymbols.icon(allocation)?.let { text(g, it, 12, y, WHITE) }
            allocationRow(g, allocation, 28, y)
            val power = PlayerEXAttributes.SPELL_SCHOOL_IDS.getValue(allocation)
            stat(g, power.toString(), RIGHT_COLUMN, y, mx, my, school = allocation)
        }
        if (allocationTargets.isEmpty()) {
            text(g, tr("spells_unavailable"), 12, 80, MUTED)
            font.split(tr("spells_optional"), COLUMN_WIDTH).forEachIndexed { i, line -> text(g, line, 12, 94 + i * 10, MUTED) }
        }
        val iron = page == Page.IRON
        val summary = tr(if (iron) "iron_magic_stats" else "spell_criticals")
        val half = font.width(summary) / 2
        val rail = (PANEL_WIDTH / 2 - half - 22).coerceAtLeast(8)
        divider(g, 12, summaryY + 1, rail)
        divider(g, PANEL_WIDTH - 12 - rail, summaryY + 1, rail)
        centered(g, summary, PANEL_WIDTH / 2, summaryY, GOLD)
        if (iron) {
            IRON_MAGIC_STATS.forEachIndexed { i, raw ->
                stat(g, raw, if (i < 3) 12 else RIGHT_COLUMN, summaryY + 18 + (i % 3) * 15, mx, my)
            }
        } else {
            SPELL_CRITICAL_STATS.forEachIndexed { i, raw ->
                stat(g, raw, PANEL_WIDTH / 2 + (i - 1) * 120, summaryY + 17, mx, my, stacked = true)
            }
        }
        mana?.takeIf { page == Page.SPELLS }?.let { value ->
            centered(g, tr("mana", String.format(Locale.ROOT, "%.1f", value.current), String.format(Locale.ROOT, "%.1f", value.maximum)), PANEL_WIDTH / 2, panelHeight - 67, WHITE)
            bar(g, 36, panelHeight - 55, PANEL_WIDTH - 72, "progress_bar_blue", if (value.maximum > 0) (value.current / value.maximum).toDouble() else 0.0)
        }
    }
    private fun heading(g: GuiGraphics, key: String, icon: String, x: Int, y: Int) {
        texture(g, icon, x, y - 3, 13, 13, 13, 13)
        text(g, fitLabel(tr(key), COLUMN_WIDTH - 17), x + 17, y, GOLD)
        divider(g, x, y + 12, COLUMN_WIDTH)
    }
    private fun divider(g: GuiGraphics, x: Int, y: Int, w: Int) {
        g.fill(x + 3, y + 2, x + w - 3, y + 3, 0x807E775D.toInt())
        assetSlice(g, "small_divider", x, y, 3, 5, 0, 0, 3, 5, 79, 6)
        assetSlice(g, "small_divider", x + w - 3, y, 3, 5, 76, 0, 3, 5, 79, 6)
    }
    private fun stat(
        g: GuiGraphics, raw: String, x: Int, y: Int, mx: Int, my: Int,
        stacked: Boolean = false, school: ResourceLocation? = null
    ) {
        val id = id(raw); val player = minecraft?.player ?: return
        val shown = shownValues.getOrPut(id) {
            val current = AttributePresentation.value(player, id)
            val name = if (school != null) tr("school_power", AttributePresentation.name(school)) else when (raw) {
                "minecraft:generic.knockback_resistance" -> tr("knockback_short")
                "spell_power:critical_damage" -> tr("optional_critical_damage")
                "spell_power:critical_chance" -> tr("optional_critical_chance")
                else -> if (BuiltInRegistries.ATTRIBUTE.containsKey(id)) AttributePresentation.displayName(id)
                    else tr("optional_${id.path.substringAfterLast('.')}")
            }
            val value = Component.literal(AttributePresentation.compactValue(player, id, current))
            val width = textWidth(value)
            val icon = SpellSchoolSymbols.icon(id)
            val inset = if (icon == null) 0 else 14
            val labelWidth = if (stacked) 100 else (COLUMN_WIDTH - 5 - inset - width).coerceAtLeast(0)
            StatText(fitLabel(name, labelWidth), value, width, current != null, icon)
        }
        if (stacked) {
            if (shown.available && inside(mx, my, x - 51, y - 2, 102, 24)) {
                hoveredAttribute = id
                rowHighlight(g, x - 51, y - 2, x + 51, y + 22)
            }
            centered(g, shown.name, x, y, if (shown.available) WHITE else MUTED)
            centered(g, shown.value, x, y + 12, if (shown.available) GOLD else MUTED)
            return
        }
        if (shown.available && inside(mx, my, x - 2, y - 2, COLUMN_WIDTH + 4, 12)) {
            hoveredAttribute = id
            rowHighlight(g, x - 2, y - 2, x + COLUMN_WIDTH + 2, y + 10)
        }
        val inset = if (shown.icon == null) 0 else 14
        shown.icon?.let { text(g, it, x, y, WHITE) }
        text(g, shown.name, x + inset, y, if (shown.available) WHITE else MUTED)
        text(g, shown.value, x + COLUMN_WIDTH - shown.width, y, if (shown.available) GOLD else MUTED)
    }
    private fun footer(g: GuiGraphics) {
        val state = ClientPlayerExState.current(); val xp = minecraft?.player?.experienceLevel ?: 0; val needed = displayedCost
        val cap = currentLevelCap()
        // Follow the inside of the stone arch, preserving the original rim and grain.
        val bottom = panelHeight
        g.fill(19, bottom - 32, 31, bottom - 30, 0xBD25160B.toInt())
        g.fillGradient(15, bottom - 30, 35, bottom - 26, 0xBD25160B.toInt(), 0xAB4D2E15.toInt())
        g.fillGradient(13, bottom - 26, 37, bottom - 21, 0xAB4D2E15.toInt(), 0xAB603E20.toInt())
        g.fillGradient(11, bottom - 21, 39, bottom - 6, 0xAB603E20.toInt(), 0xBB321C0D.toInt())
        displayText(g, Component.literal(state.level.toString()), 25, bottom - 20, 28, 0xFFC068, shadow = true)
        val trackLeft = 46
        val trackWidth = PANEL_WIDTH - trackLeft - 38
        val fraction = if (state.level >= cap || needed <= 0) 1.0 else (xp.toDouble() / needed).coerceIn(0.0, 1.0)
        val fill = (trackWidth * fraction).toInt()
        if (fill > 0) {
            g.enableScissor(originX + (trackLeft * scale).toInt(), originY + ((panelHeight - 15) * scale).toInt(),
                originX + ((trackLeft + fill) * scale).toInt(), originY + ((panelHeight - 12) * scale).toInt())
            texture(g, "progress_bar_bottom", trackLeft, panelHeight - 15, trackWidth, 3, 92, 3)
            g.disableScissor()
        }
        val status = when {
            state.level >= cap -> tr("dimension_cap", cap)
            levelAmount > cap - state.level -> tr("levels_remaining", cap - state.level)
            else -> tr("xp", xp, needed)
        }
        // Center over the XP track unless a long translation needs the space by the multiplier.
        val statusCenter = maxOf(trackLeft + trackWidth / 2, 104 + min(textWidth(status), 164) / 2)
        displayText(g, status, statusCenter, panelHeight - 33, 164, WHITE)
    }
    private fun bar(g: GuiGraphics, x: Int, y: Int, w: Int, name: String, fraction: Double) {
        texture(g, "progress_bar_empty", x, y, w, 8, 122, 8)
        val end = (w * fraction.coerceIn(0.0, 1.0)).toInt()
        if (end > 0) {
            g.enableScissor(originX + (x * scale).toInt(), originY + (y * scale).toInt(), originX + ((x + end) * scale).toInt(), originY + ((y + 8) * scale).toInt())
            texture(g, name, x, y, w, 8, 122, 8); g.disableScissor()
        }
    }
    private fun inside(mx: Int, my: Int, x: Int, y: Int, w: Int, h: Int): Boolean {
        val lx = (mx - originX) / scale
        val ly = (my - originY) / scale
        return lx >= x && lx < x + w && ly >= y && ly < y + h
    }

    private fun rowHighlight(g: GuiGraphics, left: Int, top: Int, right: Int, bottom: Int) {
        g.fillGradient(left, top, right, bottom, 0x24F2CE83, 0x10F2CE83)
        g.fill(left, top + 1, left + 1, bottom - 1, 0xA4D4AC62.toInt())
    }

    private fun highlight(g: GuiGraphics, id: ResourceLocation, y: Int, mx: Int, my: Int) {
        val height = if (magicPage) 16 else 21
        val top = y - 3
        val remaining = flashEnd - ticks
        if (id == flashedAllocation && remaining > 0) {
            val alpha = 70 * remaining / FLASH_TICKS
            g.fill(10, top, LEFT_END + 2, top + height, (alpha shl 24) or 0xFFC256)
        }
        if (!inside(mx, my, 10, top, LEFT_END - 8, height)) return
        rowHighlight(g, 10, top, LEFT_END + 2, top + height)
        if (!inside(mx, my, REFUND_X, y - 3, ARROW_SIZE, ARROW_SIZE) &&
            !inside(mx, my, SPEND_X, y - 3, ARROW_SIZE, ARROW_SIZE)) hoveredAttribute = id
    }

    private fun fitLabel(label: Component, width: Int): Component {
        if (font.width(label) <= width) return label
        val short = font.plainSubstrByWidth(label.string, (width - font.width("…")).coerceAtLeast(0))
        return Component.literal(short.trimEnd() + "…")
    }

    private fun opaque(color: Int): Int = color or 0xFF000000.toInt()
    private fun displayText(
        g: GuiGraphics, c: Component, centerX: Int, y: Int, availableWidth: Int,
        color: Int, shadow: Boolean = false
    ) {
        val textWidth = font.width(c).coerceAtLeast(1)
        val size = min(1f, availableWidth.toFloat() / textWidth)
        val left = centerX - ((textWidth - 1) * size).toInt() / 2
        val top = y - ((size - 1) * 4).toInt()
        g.pose().pushPose()
        g.pose().translate(left.toFloat(), top.toFloat(), 0f)
        g.pose().scale(size, size, 1f)
        g.drawString(font, c, 0, 0, color, shadow)
        g.pose().popPose()
    }

    private fun textWidth(c: Component): Int = font.width(c)
    private fun text(g: GuiGraphics, c: Component, x: Int, y: Int, color: Int) {
        text(g, c.visualOrderText, x, y, color)
    }
    private fun text(g: GuiGraphics, c: FormattedCharSequence, x: Int, y: Int, color: Int) {
        g.drawString(font, c, x, y, color, false)
    }
    private fun centered(g: GuiGraphics, c: Component, x: Int, y: Int, color: Int) { text(g, c, x - textWidth(c) / 2, y, color) }
    private fun texture(g: GuiGraphics, name: String, x: Int, y: Int, w: Int, h: Int, tw: Int, th: Int) {
        g.blit(id("playerex:textures/gui/poke/$name.png"), x, y, w, h, 0f, 0f, tw, th, tw, th)
    }
    private fun slice(g: GuiGraphics, x: Int, y: Int, w: Int, h: Int, u: Int, v: Int, sw: Int, sh: Int) {
        assetSlice(g, "base", x, y, w, h, u, v, sw, sh, 176, 204)
    }
    private fun assetSlice(g: GuiGraphics, name: String, x: Int, y: Int, w: Int, h: Int, u: Int, v: Int, sw: Int, sh: Int, tw: Int, th: Int) {
        g.blit(id("playerex:textures/gui/poke/$name.png"), x, y, w, h, u.toFloat(), v.toFloat(), sw, sh, tw, th)
    }
    private fun id(raw: String): ResourceLocation = ids.getOrPut(raw) { ResourceLocation.parse(raw) }
    override fun isPauseScreen() = false
    companion object {
        private val STONE = ResourceLocation.withDefaultNamespace("textures/gui/advancements/backgrounds/stone.png")
        private const val PANEL_WIDTH = 376
        private const val LEFT_END = PANEL_WIDTH / 2 - 10
        private const val COLUMN_WIDTH = LEFT_END - 12
        private const val RIGHT_COLUMN = PANEL_WIDTH / 2 + 10
        private const val ARROW_SIZE = 13
        private const val SPEND_X = LEFT_END - ARROW_SIZE
        private const val REFUND_X = SPEND_X - 42 - ARROW_SIZE
        private const val TAB_HEIGHT = 24
        private const val FLASH_TICKS = 9
        private const val GOLD = 0xF3D18A
        private const val IVORY = 0xFFF6DA
        private const val WHITE = 0xF6EAD2
        private const val MUTED = 0xADA99E
        private val RESISTANCE_TYPES = listOf("fire", "freeze", "lightning", "poison", "wither")
        private val MELEE_STATS = listOf("minecraft:generic.attack_damage", "minecraft:generic.attack_speed", "playerex:melee_crit_damage", "playerex:melee_crit_chance")
        private val DEFENSE_STATS = listOf("minecraft:generic.armor", "minecraft:generic.armor_toughness", "minecraft:generic.knockback_resistance", "playerex:evasion", "spell_power:resistance.generic")
        private val RANGED_STATS = listOf("ranged_weapon:damage", "ranged_weapon:haste", "playerex:ranged_crit_damage", "playerex:ranged_crit_chance")
        private val MISCELLANEOUS_STATS = listOf("minecraft:player.entity_interaction_range", "minecraft:player.block_interaction_range", "playerex:breaking_speed", "playerex:lifesteal", "playerex:dropped_experience_multiplier")
        private val IRON_MAGIC_STATS = listOf("irons_spellbooks:max_mana", "irons_spellbooks:mana_regen",
            "irons_spellbooks:spell_power", "irons_spellbooks:cooldown_reduction", "irons_spellbooks:cast_time_reduction", "irons_spellbooks:summon_damage")
        private val SPELL_CRITICAL_STATS = listOf("spell_power:critical_chance", "spell_power:critical_damage", "spell_power:haste")
        private val AMOUNTS = listOf(1, 5, 10, 25)
        private fun tr(key: String, vararg args: Any): Component = Component.translatable("playerex.screen.$key", *args)
        fun open() { val c = Minecraft.getInstance(); if (c.player != null && !PlayerExConfigState.current().disableUI) c.setScreen(PlayerExScreen()) }
    }
}
