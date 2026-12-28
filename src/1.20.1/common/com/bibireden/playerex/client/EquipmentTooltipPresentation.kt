package com.bibireden.playerex.client

import com.bibireden.playerex.PlayerEX
import java.util.function.BiConsumer
import net.minecraft.world.entity.ai.attributes.Attribute
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.player.Player
import java.util.UUID
import com.bibireden.playerex.item.modifierUuid

/** Client presentation only; never modifies item or player attributes. */
object EquipmentTooltipPresentation {
    enum class Mode { Default, Vanilla, PlayerEX }
    @JvmStatic var holdShift = false
    private val weaponLevel = PlayerEX.id("item/weapon_level").modifierUuid()
    private val damageId = UUID.fromString("cb3f55d3-645c-4f38-a497-9c13a33db5cf")
    private val speedId = UUID.fromString("fa233e1c-4180-4865-b01b-bcce9785aca3")
    private val displayId = PlayerEX.id("tooltip/base").modifierUuid()
    private var mode = Mode.Vanilla
    fun configure(candidate: Mode) { mode = candidate }
    @JvmStatic fun modifiers(source: List<Pair<Attribute, AttributeModifier>>,
        consumer: BiConsumer<Attribute, AttributeModifier>) {
        val rows = source.toMutableList()
        var i = 0
        while (i < rows.size) {
            val (attribute, bonus) = rows[i]
            val progression = bonus.name == "playerex:item/weapon_level" || bonus.name.startsWith("playerex:item/armor_level/")
            if (progression && bonus.operation == AttributeModifier.Operation.ADDITION) {
                val target = rows.indexOfFirst { (a, m) -> a == attribute && m.id != bonus.id && m.operation == AttributeModifier.Operation.ADDITION }
                if (target >= 0) {
                    val base = rows[target].second
                    rows[target] = attribute to AttributeModifier(base.id,base.name, base.amount + bonus.amount, base.operation)
                    rows.removeAt(i)
                    continue
                }
            }
            i++
        }
        rows.forEach { (attribute, modifier) -> consumer.accept(attribute, modifier) }
    }

    // 1.20.1 formats base attack modifiers inline. Only change the tooltip's copy.
    @JvmStatic
    fun display(player: Player?, attribute: Attribute, modifier: AttributeModifier): AttributeModifier {
        if (mode == Mode.Default || player == null || modifier.operation != AttributeModifier.Operation.ADDITION ||
            (modifier.id != damageId && modifier.id != speedId)) return modifier
        if (mode == Mode.Vanilla) {
            // A distinct ID displays just the weapon's own bonus.
            return AttributeModifier(displayId, modifier.name, modifier.amount, modifier.operation)
        }
        val instance = player.getAttribute(attribute) ?: return modifier
        val equipped = instance.getModifier(modifier.id)?.amount ?: 0.0
        val progression = if (modifier.id == damageId) instance.getModifier(weaponLevel)?.amount ?: 0.0 else 0.0
        // The vanilla tooltip adds the player's base value after this call.
        val bonus = modifier.amount + instance.value - instance.baseValue - equipped - progression
        if (!bonus.isFinite()) return modifier
        return AttributeModifier(modifier.id, modifier.name, bonus, modifier.operation)
    }
}
