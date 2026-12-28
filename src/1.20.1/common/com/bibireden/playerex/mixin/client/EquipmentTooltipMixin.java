package com.bibireden.playerex.mixin.client;

import com.bibireden.playerex.client.EquipmentTooltipPresentation;
import com.bibireden.playerex.item.ItemProgression;
import com.bibireden.playerex.item.RelicEquipment;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.List;
import kotlin.Pair;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import com.google.common.collect.Multimap;
import com.google.common.collect.LinkedHashMultimap;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class EquipmentTooltipMixin {
    @Inject(method = "getTooltipLines(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/TooltipFlag;)Ljava/util/List;", at = @At("RETURN"))
    private void playerex$itemProgression(Player player,
            TooltipFlag flag, CallbackInfoReturnable<List<Component>> cir) {
        var rarityColor = RelicEquipment.rarityColor((ItemStack) (Object) this);
        if (rarityColor != null && !cir.getReturnValue().isEmpty()) {
            cir.getReturnValue().set(0, cir.getReturnValue().get(0).copy().withStyle(rarityColor));
        }
        ItemProgression.tooltip((ItemStack) (Object) this, cir.getReturnValue(), flag.isAdvanced(),
            !EquipmentTooltipPresentation.getHoldShift() || Screen.hasShiftDown());
    }
    @WrapOperation(method = "getTooltipLines", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getAttributeModifiers(Lnet/minecraft/world/entity/EquipmentSlot;)Lcom/google/common/collect/Multimap;"))
    private Multimap<Attribute, AttributeModifier> playerex$merge(ItemStack stack, EquipmentSlot slot,
            Operation<Multimap<Attribute, AttributeModifier>> original, @Local(argsOnly = true) Player player) {
        List<Pair<Attribute, AttributeModifier>> rows = new ArrayList<>();
        original.call(stack, slot).forEach((a,m) -> rows.add(new Pair<>(a,m)));
        Multimap<Attribute, AttributeModifier> result = LinkedHashMultimap.create();
        EquipmentTooltipPresentation.modifiers(rows, (attribute, modifier) ->
            result.put(attribute, EquipmentTooltipPresentation.display(player, attribute, modifier)));
        return result;
    }
}
