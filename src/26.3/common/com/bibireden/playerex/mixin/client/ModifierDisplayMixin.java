package com.bibireden.playerex.mixin.client;

import com.bibireden.playerex.client.EquipmentTooltipPresentation;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ItemAttributeModifiers.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Display.Default.class)
abstract class ModifierDisplayMixin {
    @Inject(method = "apply", at = @At("HEAD"), cancellable = true)
    private void playerex$equipmentTooltip(Consumer<Component> consumer, Player player,
            Holder<Attribute> attribute, AttributeModifier modifier, CallbackInfo ci) {
        if (EquipmentTooltipPresentation.append(consumer, player, attribute, modifier)) ci.cancel();
    }
}
