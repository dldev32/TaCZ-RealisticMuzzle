package dev.realisticmuzzle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.client.animation.third.PlayerModelRenderState;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.renderer.item.GunItemTransforms;
import com.tacz.guns.util.RenderDistance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

record OffscreenPlayerPose(PoseStack pose, BedrockGunModel gunModel) {
    // Reproduce the third-person hand transform relative to the player without drawing another entity.
    static @Nullable OffscreenPlayerPose compute(LocalPlayer player, ItemStack stack, float partialTick, Vec3 cameraOffset) {
        Minecraft client = Minecraft.getInstance();
        var display = TimelessAPI.getGunDisplay(stack).orElse(null);
        if (display == null || !(client.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
            return null;
        }
        PoseStack pose = hand(player, renderer, partialTick);
        ItemDisplayContext context = ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        client.getItemRenderer().getModel(stack, player.level(), player, player.getId())
                .applyTransform(context, pose, false);
        pose.translate(-0.5f, -0.5f, -0.5f);

        // TaCZ selects the model by camera distance. Only this test needs camera-relative coordinates.
        var lod = display.getLodModel();
        pose.pushPose();
        pose.last().pose().translateLocal((float) cameraOffset.x, (float) cameraOffset.y, (float) cameraOffset.z);
        boolean useLod = lod != null && !RenderDistance.inRenderHighPolyModelDistance(pose);
        pose.popPose();
        BedrockGunModel gunModel = useLod ? lod.getLeft() : display.getGunModel();
        if (gunModel == null) {
            return null;
        }
        GunItemTransforms.apply(context, display.getTransform().getScale(), gunModel, pose);
        return new OffscreenPlayerPose(pose, gunModel);
    }

    private static PoseStack hand(LocalPlayer player, PlayerRenderer renderer, float partialTick) {
        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot);
        float phase = player.walkAnimation.position(partialTick);
        float speed = player.walkAnimation.speed(partialTick);
        Vec3 offset = renderer.getRenderOffset(player, partialTick);
        PoseStack pose = new PoseStack();
        pose.translate(offset.x, offset.y, offset.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        float scale = player.getScale() * 0.9375f;
        pose.scale(-scale, -scale, scale);
        pose.translate(0, -1.501f, 0);

        // setupAnim runs TaCZ's own gun animation. Restore the shared player model afterwards.
        var model = renderer.getModel();
        try (var ignored = new PlayerModelRenderState(model)) {
            model.young = false;
            model.crouching = player.isCrouching();
            model.riding = player.isPassenger();
            model.attackTime = player.getAttackAnim(partialTick);
            model.rightArmPose = HumanoidModel.ArmPose.ITEM;
            model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
            model.prepareMobModel(player, phase, speed, partialTick);
            model.setupAnim(player, phase, speed, player.tickCount + partialTick,
                    Mth.wrapDegrees(headYaw - bodyYaw), player.getViewXRot(partialTick));
            model.translateToHand(HumanoidArm.RIGHT, pose);
        }

        // ItemInHandLayer and ItemRenderer place TaCZ guns in the right hand.
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(1f / 16, 0.125f, -0.625f);
        return pose;
    }
}
