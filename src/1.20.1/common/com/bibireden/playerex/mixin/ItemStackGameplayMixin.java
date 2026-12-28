package com.bibireden.playerex.mixin;

import com.bibireden.playerex.item.ItemProgression;
import com.bibireden.playerex.item.PlayerExItemComponents;
import com.bibireden.playerex.item.RelicEquipment;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import kotlin.Pair;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import com.google.common.collect.Multimap;
import com.google.common.collect.LinkedHashMultimap;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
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

    @Inject(method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResultHolder;", at = @At("HEAD"), cancellable = true)
    private void playerex$use(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack stack = (ItemStack) (Object) this;
        if (ItemProgression.isBroken(stack)) cir.setReturnValue(InteractionResultHolder.fail(stack));
    }

    @Inject(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;", at = @At("HEAD"), cancellable = true)
    private void playerex$useOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (ItemProgression.isBroken((ItemStack) (Object) this)) cir.setReturnValue(InteractionResult.FAIL);
    }

    @Inject(method = "getAttributeModifiers", at = @At("RETURN"), cancellable = true)
    private void playerex$modifiers(EquipmentSlot slot, CallbackInfoReturnable<Multimap<Attribute, AttributeModifier>> cir) {
        ItemStack stack = (ItemStack) (Object) this;
        Multimap<Attribute, AttributeModifier> result = LinkedHashMultimap.create();
        BiConsumer<Attribute, AttributeModifier> filtered = (a,m) -> ItemProgression.filterModifier(stack,a,m,result::put);
        if (PlayerExItemComponents.RELIC.get(stack) != null && stack.getItem() instanceof ArmorItem) {
            List<Pair<Attribute, AttributeModifier>> base = new ArrayList<>();
            cir.getReturnValue().forEach((a,m) -> base.add(new Pair<>(a,m)));
            RelicEquipment.mergeArmor(stack, slot, base, filtered);
        } else cir.getReturnValue().forEach(filtered);
        ItemProgression.addModifiers(stack, slot, result::put);
        cir.setReturnValue(result);
    }
}
