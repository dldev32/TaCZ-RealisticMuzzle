package dev.realisticmuzzle.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import com.tacz.guns.client.event.RenderCrosshairEvent;
import dev.realisticmuzzle.client.ClientMuzzle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RenderCrosshairEvent.class, remap = false)
abstract class CrosshairMixin {
    @ModifyExpressionValue(method = {"lambda$onRenderCrosshair$0", "lambda$onRenderOverlay$0"}, at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/client/resource/GunDisplayInstance;isShowCrosshair()Z"))
    private static boolean realisticMuzzle$showDuringAds(boolean showCrosshair) {
        return showCrosshair || ClientMuzzle.hasCrosshairPose();
    }

    @ModifyExpressionValue(method = "renderCrosshair", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z", remap = true))
    private static boolean realisticMuzzle$showFromBehind(boolean firstPerson) {
        return firstPerson || ClientMuzzle.hasCrosshairPose();
    }

    @WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V", remap = true))
    private static void realisticMuzzle$moveCrosshair(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                                                       float u, float v, int width, int height, int textureWidth,
                                                       int textureHeight, Operation<Void> original,
                                                       GuiGraphics methodGraphics, Window window) {
        if (!ClientMuzzle.hasCrosshairPose()) {
            original.call(graphics, texture, x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }
        ClientMuzzle.CrosshairPoint point = ClientMuzzle.crosshair(window);
        if (point != null) {
            int markerX = Math.round(point.x() - width * 0.5f);
            int markerY = Math.round(point.y() - height * 0.5f);
            original.call(graphics, texture, markerX, markerY, u, v, width, height, textureWidth, textureHeight);
        }
    }
}
