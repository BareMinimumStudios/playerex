package com.bibireden.playerex.item

import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import java.util.UUID

fun ResourceLocation.modifierUuid(): UUID = UUID.nameUUIDFromBytes(toString().toByteArray(Charsets.UTF_8))
fun modifier(id: ResourceLocation, amount: Double, operation: AttributeModifier.Operation) =
    AttributeModifier(id.modifierUuid(), id.toString(), amount, operation)
