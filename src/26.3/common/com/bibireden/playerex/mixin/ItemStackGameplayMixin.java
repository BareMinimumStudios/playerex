package com.bibireden.playerex.mixin;

import com.bibireden.playerex.item.ItemProgression;
import com.bibireden.playerex.item.PlayerExItemComponents;
import com.bibireden.playerex.item.RelicEquipment;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import kotlin.Pair;
import net.minecraft.core.Holder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.component.DataComponents;
import org.apache.commons.lang3.function.TriConsumer;
import net.minecraft.world.item.component.ItemAttributeModifiers.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackGameplayMixin {
    @Unique private static final EquipmentSlot[] PLAYEREX_EQUIPMENT_SLOTS = EquipmentSlot.values();

    @Inject(method = "setDamageValue(I)V", at = @At("HEAD"))
    private void playerex$repair(int damage, CallbackInfo ci) { ItemProgression.repair((ItemStack) (Object) this, damage); }

    @Inject(method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;", at = @At("HEAD"), cancellable = true)
    private void playerex$use(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack stack = (ItemStack) (Object) this;
        if (ItemProgression.isBroken(stack)) cir.setReturnValue(InteractionResult.FAIL);
    }

    @Inject(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;", at = @At("HEAD"), cancellable = true)
    private void playerex$useOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (ItemProgression.isBroken((ItemStack) (Object) this)) cir.setReturnValue(InteractionResult.FAIL);
    }

    @WrapMethod(method = "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V")
    private void playerex$modifiers(EquipmentSlot slot, BiConsumer<Holder<Attribute>, AttributeModifier> consumer, Operation<Void> original) {
        ItemStack stack = (ItemStack) (Object) this;
        BiConsumer<Holder<Attribute>, AttributeModifier> filtered = (a, m) -> ItemProgression.filterModifier(stack, a, m, consumer);
        if (stack.has(PlayerExItemComponents.RELIC) && stack.has(DataComponents.EQUIPPABLE)) {
            List<Pair<Holder<Attribute>, AttributeModifier>> base = new ArrayList<>();
            original.call(slot, (BiConsumer<Holder<Attribute>, AttributeModifier>) (a, m) -> base.add(new Pair<>(a, m)));
            RelicEquipment.mergeArmor(stack, slot, base, filtered);
        } else original.call(slot, filtered);
        ItemProgression.addModifiers(stack, slot, consumer);
    }

    @WrapMethod(method = "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Lorg/apache/commons/lang3/function/TriConsumer;)V")
    private void playerex$groupModifiers(EquipmentSlotGroup group, TriConsumer<Holder<Attribute>, AttributeModifier, Display> consumer, Operation<Void> original) {
        ItemStack stack = (ItemStack)(Object)this;
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        List<Pair<Holder<Attribute>, AttributeModifier>> rows = new ArrayList<>();
        original.call(group, (TriConsumer<Holder<Attribute>, AttributeModifier, Display>)(attribute, modifier, display) -> {
            if (display == Display.attributeModifiers()) rows.add(new Pair<>(attribute,modifier));
            else consumer.accept(attribute,modifier,display);
        });
        BiConsumer<Holder<Attribute>, AttributeModifier> emit = (a,m) -> consumer.accept(a,m,Display.attributeModifiers());
        BiConsumer<Holder<Attribute>, AttributeModifier> filtered = (a,m) -> ItemProgression.filterModifier(stack,a,m,emit);
        if (stack.has(PlayerExItemComponents.RELIC) && equippable != null && group == EquipmentSlotGroup.bySlot(equippable.slot())) {
            RelicEquipment.mergeArmor(stack, equippable.slot(), rows, filtered);
        } else rows.forEach(row -> filtered.accept(row.getFirst(),row.getSecond()));
        for (EquipmentSlot slot : PLAYEREX_EQUIPMENT_SLOTS)
            if (group == EquipmentSlotGroup.bySlot(slot)) ItemProgression.addModifiers(stack,slot,emit);
    }
}
