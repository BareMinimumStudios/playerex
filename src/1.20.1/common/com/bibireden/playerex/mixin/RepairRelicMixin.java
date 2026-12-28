package com.bibireden.playerex.mixin;

import com.bibireden.playerex.item.PlayerExItemComponents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RepairItemRecipe.class)
abstract class RepairRelicMixin {
    // Crafting repair constructs a new stack and would discard rolled attributes.
    @Inject(method = "matches(Lnet/minecraft/world/inventory/CraftingContainer;Lnet/minecraft/world/level/Level;)Z", at = @At("HEAD"), cancellable = true)
    private void playerex$preserve(CraftingContainer input, Level level, CallbackInfoReturnable<Boolean> cir) {
        for (int i = 0; i < input.getContainerSize(); i++) {
            if (PlayerExItemComponents.RELIC.get(input.getItem(i)) != null) { cir.setReturnValue(false); return; }
        }
    }
}
