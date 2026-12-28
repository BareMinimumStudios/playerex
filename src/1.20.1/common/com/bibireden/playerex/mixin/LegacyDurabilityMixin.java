package com.bibireden.playerex.mixin;

import com.bibireden.playerex.item.ItemProgression;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.function.Consumer;

@Mixin(ItemStack.class)
public abstract class LegacyDurabilityMixin {
    @Inject(method = "hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V", at = @At("HEAD"), cancellable = true)
    private void playerex$alreadyBroken(int amount, LivingEntity player, Consumer<LivingEntity> onBreak, CallbackInfo ci) {
        if (ItemProgression.isBroken((ItemStack) (Object) this)) ci.cancel();
    }

    @Inject(method = "hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"), cancellable = true)
    private void playerex$preserveBroken(int amount, LivingEntity player, Consumer<LivingEntity> onBreak, CallbackInfo ci) {
        ItemStack stack = (ItemStack) (Object) this;
        if (ItemProgression.preserveBroken(stack)) {
            ItemProgression.notifyBroken(stack, player);
            onBreak.accept(player);
            ci.cancel();
        }
    }

}
