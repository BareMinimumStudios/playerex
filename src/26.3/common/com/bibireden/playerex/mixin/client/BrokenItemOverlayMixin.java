package com.bibireden.playerex.mixin.client;

import com.bibireden.playerex.PlayerEX;
import com.bibireden.playerex.item.ItemProgression;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
abstract class BrokenItemOverlayMixin {
    @Unique private static final Identifier PLAYEREX_BROKEN = PlayerEX.id("textures/gui/broken.png");
    @Inject(method = "item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V", at = @At("TAIL"))
    private void playerex$brokenOverlay(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, CallbackInfo ci) {
        if (!ItemProgression.isBroken(stack)) return;
        GuiGraphicsExtractor graphics = (GuiGraphicsExtractor) (Object) this;
        graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, PLAYEREX_BROKEN, x + 7, y + 1, 0f, 0f, 8, 8, 8, 8);
    }
}
