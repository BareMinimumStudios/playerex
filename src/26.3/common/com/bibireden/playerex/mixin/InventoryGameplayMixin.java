package com.bibireden.playerex.mixin;

import com.bibireden.playerex.progression.PlayerGameplay;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class InventoryGameplayMixin {

    @ModifyReturnValue(method = "getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F", at = @At("RETURN"))
    private float playerex$breakingSpeed(float original) { return PlayerGameplay.breakingSpeed((Player)(Object)this, original); }
}
