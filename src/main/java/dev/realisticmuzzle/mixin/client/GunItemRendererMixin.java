package dev.realisticmuzzle.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.renderer.item.GunItemRendererWrapper;
import dev.realisticmuzzle.client.ClientMuzzle;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GunItemRendererWrapper.class, remap = false)
abstract class GunItemRendererMixin {
    @Inject(method = "cacheMuzzlePosition", at = @At("HEAD"))
    private static void realisticMuzzle$captureHandMuzzle(PoseStack stack, BedrockGunModel model, CallbackInfo ci) {
        ClientMuzzle.captureFirstPerson(stack, model);
    }

    @Inject(method = "captureThirdPersonMuzzle(Lorg/joml/Matrix4f;)V", at = @At("HEAD"))
    private static void realisticMuzzle$capturePlayerMuzzle(Matrix4f muzzle, CallbackInfo ci) {
        ClientMuzzle.captureThirdPerson(muzzle);
    }
}
