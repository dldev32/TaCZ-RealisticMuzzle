package dev.realisticmuzzle.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.renderer.entity.EntityBulletRenderer;
import com.tacz.guns.entity.EntityKineticBullet;
import dev.realisticmuzzle.client.ClientMuzzle;
import dev.realisticmuzzle.mixin.KineticBulletAccessor;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityBulletRenderer.class, remap = false)
abstract class TracerRendererMixin {
    @ModifyExpressionValue(method = "lambda$renderTracerAmmo$1", at = @At(value = "INVOKE",
            target = "Ljava/lang/Math;min(DD)D"))
    private double realisticMuzzle$limitTracerToFlight(double length,
                                                        @Local(argsOnly = true) EntityKineticBullet bullet,
                                                        @Local(argsOnly = true, ordinal = 0) float partialTick,
                                                        @Share("direction") LocalRef<Vec3> direction) {
        if (!(bullet.getOwner() instanceof Player) || !ClientMuzzle.serverSupportsMuzzle()) {
            return length;
        }
        Vec3 spawn = ((KineticBulletAccessor) bullet).realisticMuzzle$getStartPos();
        if (spawn == null) {
            return length;
        }

        // Match the positions the level renderer interpolates for the projectile.
        Vec3 previous = new Vec3(bullet.xOld, bullet.yOld, bullet.zOld);
        Vec3 step = bullet.position().subtract(previous);
        double distance = step.length();
        if (!(distance > 0 && Double.isFinite(distance))) {
            return 0;
        }
        Vec3 forward = step.scale(1 / distance);
        direction.set(forward);
        Vec3 head = previous.add(step.scale(partialTick));
        double traveled = head.subtract(spawn).dot(forward);
        return Math.min(length, Math.max(0, traveled));
    }

    @ModifyExpressionValue(method = "lambda$renderTracerAmmo$1", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/Mth;lerp(FFF)F", remap = true, ordinal = 0))
    private float realisticMuzzle$followFlightYaw(float yaw, @Share("direction") LocalRef<Vec3> direction) {
        Vec3 forward = direction.get();
        return forward == null ? yaw : (float) Math.toDegrees(Math.atan2(forward.x, forward.z));
    }

    @ModifyExpressionValue(method = "lambda$renderTracerAmmo$1", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/Mth;lerp(FFF)F", remap = true, ordinal = 1))
    private float realisticMuzzle$followFlightPitch(float pitch, @Share("direction") LocalRef<Vec3> direction) {
        Vec3 forward = direction.get();
        return forward == null ? pitch : (float) Math.toDegrees(Math.atan2(forward.y, forward.horizontalDistance()));
    }

    @WrapOperation(method = "lambda$renderTracerAmmo$1", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V", remap = true, ordinal = 0))
    private void realisticMuzzle$skipVisualMuzzleOffset(PoseStack stack, double x, double y, double z,
                                                        Operation<Void> original) {
        if (!ClientMuzzle.serverSupportsMuzzle()) {
            original.call(stack, x, y, z);
        }
    }

    @WrapOperation(method = "lambda$renderTracerAmmo$1", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V", remap = true, ordinal = 1))
    private void realisticMuzzle$centerTracerOnPlayerShot(PoseStack stack, double x, double y, double z,
                                                           Operation<Void> original,
                                                           @Local(argsOnly = true) EntityKineticBullet bullet) {
        boolean playerShot = bullet.getOwner() instanceof Player && ClientMuzzle.serverSupportsMuzzle();
        original.call(stack, x, playerShot ? 0.0 : y, z);
    }

    @WrapWithCondition(method = "lambda$renderTracerAmmo$1", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/client/model/bedrock/BedrockModel;render("
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;"
                    + "Lnet/minecraft/client/renderer/RenderType;IIFFFF)V"))
    private boolean realisticMuzzle$drawVisibleTracer(BedrockModel model, PoseStack stack, ItemDisplayContext context,
                                                       RenderType type, int light, int overlay, float red, float green,
                                                       float blue, float alpha, @Local(name = "trailLength") double length) {
        return length > 0;
    }
}
