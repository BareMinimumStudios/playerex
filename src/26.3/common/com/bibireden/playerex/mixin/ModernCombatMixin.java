package com.bibireden.playerex.mixin;

import com.bibireden.playerex.progression.PlayerGameplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.injection.Constant;

@Mixin(Player.class)
public abstract class ModernCombatMixin {
    @ModifyReturnValue(method = "canCriticalAttack", at = @At("RETURN"))
    private boolean playerex$critical(boolean original, Entity target) {
        Player player = (Player)(Object)this;
        return PlayerGameplay.meleeCritical(player, target, original, true);
    }

    @ModifyConstant(method = "attack(Lnet/minecraft/world/entity/Entity;)V", constant = @Constant(floatValue = 1.5f))
    private float playerex$criticalMultiplier(float original) {
        return PlayerGameplay.meleeMultiplier((Player) (Object) this, original);
    }
}
