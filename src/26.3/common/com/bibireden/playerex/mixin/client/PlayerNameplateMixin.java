package com.bibireden.playerex.mixin.client;
import com.bibireden.playerex.client.PlayerExNameplates;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(EntityRenderer.class)
abstract class PlayerNameplateMixin {
    @ModifyReturnValue(method = "getNameTag", at = @At("RETURN"))
    private Component playerex$nameplate(Component text, Entity entity) {
        return text == null ? null : PlayerExNameplates.decorate(text, entity);
    }
}
