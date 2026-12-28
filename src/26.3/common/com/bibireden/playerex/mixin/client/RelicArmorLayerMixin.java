package com.bibireden.playerex.mixin.client;

import com.bibireden.playerex.PlayerEX;
import com.bibireden.playerex.client.RelicArmorModels;
import com.bibireden.playerex.item.PlayerExItemComponents;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
abstract class RelicArmorLayerMixin {
    @Unique private static final Identifier PLAYEREX_HEAD = PlayerEX.id("head_relic");
    @Unique private static final Identifier PLAYEREX_CHEST = PlayerEX.id("chest_relic");

    @Inject(method = "renderArmorPiece", at = @At("HEAD"), cancellable = true)
    private void playerex$relicArmor(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, EquipmentSlot slot,
                                     int light, HumanoidRenderState state, CallbackInfo ci) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        boolean helmet = slot == EquipmentSlot.HEAD && PLAYEREX_HEAD.equals(id);
        if (!helmet && !(slot == EquipmentSlot.CHEST && PLAYEREX_CHEST.equals(id))) return;

        var relic = stack.get(PlayerExItemComponents.RELIC);
        var models = RelicArmorModels.get(relic == null ? 0 : relic.getRarity(), helmet);
        var model = models.getArmor();
        playerex$visibility(model, helmet);
        var trim = stack.get(DataComponents.TRIM);
        var type = stack.hasFoil() && trim == null ? RenderTypes.armorCutoutNoCullGlint(models.getTexture())
                : RenderTypes.armorCutoutNoCull(models.getTexture());
        collector.order(0).submitModel(model, state, pose, type, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        if (trim != null) {
            var pattern = trim.pattern().value();
            var texture = pattern.assetId().withPath(path -> EquipmentClientInfo.LayerType.HUMANOID.trimAssetPrefix() + "/" + path);
            var palette = Minecraft.getInstance().getPalettedTextureManager()
                    .getOrPrepare(texture, trim.material().value().paletteId());
            var trimModel = models.getTrim();
            playerex$visibility(trimModel, helmet);
            collector.order(1).submitModel(trimModel, state, pose, RenderTypes.armorTrim(palette.textureLocation(), pattern.decal()),
                    light, OverlayTexture.NO_OVERLAY, -1, palette, state.outlineColor);
            if (stack.hasFoil()) {
                collector.order(2).submitModel(model, state, pose, RenderTypes.trimmedArmorGlint(),
                        light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
        }
        ci.cancel();
    }

    @Unique
    private static void playerex$visibility(HumanoidModel<?> model, boolean helmet) {
        model.head.visible = helmet;
        model.body.visible = model.rightArm.visible = model.leftArm.visible = !helmet;
        model.rightLeg.visible = model.leftLeg.visible = false;
    }
}
