package dev.realisticmuzzle.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.particle.ThirdPersonMuzzleParticleManager;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import com.tacz.guns.network.message.ClientMessagePlayerShoot;
import com.tacz.guns.util.block.BlockRayTrace;
import dev.realisticmuzzle.BarrelPose;
import dev.realisticmuzzle.MuzzleShotPayload;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.List;
import java.util.concurrent.TimeUnit;

public final class ClientMuzzle {
    private static final long MAX_SAMPLE_AGE = TimeUnit.MILLISECONDS.toNanos(500);
    private static final double AIM_RANGE = 128;
    private static final double ENTITY_AIM_RANGE = 24;

    private static @Nullable View view;
    private static @Nullable RenderedMuzzle renderedMuzzle;
    // TaCZ sends the shoot request from its scheduled executor.
    private static volatile @Nullable ShotSample latestSample;

    private ClientMuzzle() {}

    static void beginFrame() {
        view = null;
        renderedMuzzle = null;
    }

    static void captureWorldView(Camera camera, Matrix4f projection, Matrix4f modelView) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && (camera.getEntity() == client.player || isFreeCamera(camera, client.player))
                && IGun.mainHandHoldGun(client.player) && serverSupportsMuzzle()) {
            view = new View(camera.getPosition(), new Matrix4f(projection).mul(modelView));
        }
    }

    // Freecam keeps FIRST_PERSON but moves the camera to a second LocalPlayer.
    private static boolean isFreeCamera(Camera camera, LocalPlayer player) {
        return camera.getEntity() instanceof LocalPlayer && camera.getEntity() != player && !player.isSpectator();
    }

    static void afterLevel(Camera camera) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (view == null || renderedMuzzle != null || player == null || !isFreeCamera(camera, player)) {
            return;
        }

        // The player can be hidden or outside the camera frustum. No item was rendered in that case.
        ItemStack stack = player.getMainHandItem();
        float partialTick = ClientPlatform.partialTick(camera);
        Vec3 position = player.getPosition(partialTick);
        var hand = OffscreenPlayerPose.compute(player, stack, partialTick, position.subtract(camera.getPosition()));
        if (hand == null) {
            return;
        }
        Matrix4f muzzle = muzzleTransform(hand.pose(), hand.gunModel(), stack);
        if (muzzle != null) {
            capture(player, stack, position, partialTick, muzzle);
        }
    }

    static void finishFrame() {
        if (renderedMuzzle == null) {
            latestSample = null;
        }
    }

    public static void captureFirstPerson(PoseStack stack, BedrockGunModel model) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        Camera camera = client.gameRenderer.getMainCamera();
        ItemStack gunStack = model.getCurrentGunItem();
        if (view == null || player == null || camera.getEntity() != player
                || !client.options.getCameraType().isFirstPerson() || gunStack != player.getMainHandItem()) {
            return;
        }
        Matrix4f muzzle = muzzleTransform(stack, model, gunStack);
        if (muzzle == null) {
            return;
        }

        // Hands have their own projection. Convert into the world camera's coordinate system
        // so the muzzle and the barrel ray still line up when ADS changes either FOV.
        Matrix4f muzzleToWorld = new Matrix4f(view.worldToClip).invert()
                .mul(RenderSystem.getProjectionMatrix())
                .mul(RenderSystem.getModelViewMatrix())
                .mul(muzzle);
        capture(player, gunStack, camera.getPosition(), ClientPlatform.partialTick(camera), muzzleToWorld);
    }

    public static void captureThirdPerson(Matrix4f muzzle) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        Camera camera = client.gameRenderer.getMainCamera();
        if (player == null || ThirdPersonMuzzleParticleManager.currentEntity != player || !serverSupportsMuzzle()) {
            return;
        }
        boolean thirdPerson = camera.getEntity() == player && !client.options.getCameraType().isFirstPerson();
        if (!thirdPerson && !isFreeCamera(camera, player)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun != null) {
            Matrix4f pose = ClientPlatform.thirdPersonPose(muzzle);
            if (pose != null) {
                capture(player, stack, camera.getPosition(), ClientPlatform.partialTick(camera),
                        pose.translate(0, 0, -muzzleExtension(gun, stack)));
            }
        }
    }

    private static @Nullable Matrix4f muzzleTransform(PoseStack stack, BedrockGunModel model, ItemStack gunStack) {
        List<BedrockPart> muzzlePath = model.getMuzzleFlashPosPath();
        if (muzzlePath == null || muzzlePath.isEmpty()) {
            return null;
        }
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) {
            return null;
        }

        stack.pushPose();
        try {
            for (BedrockPart part : muzzlePath) {
                part.translateAndRotateAndScale(stack);
            }
            return new Matrix4f(stack.last().pose()).translate(0, 0, -muzzleExtension(gun, gunStack));
        } finally {
            stack.popPose();
        }
    }

    private static float muzzleExtension(IGun gun, ItemStack stack) {
        ResourceLocation muzzleId = gun.getAttachmentId(stack, AttachmentType.MUZZLE);
        if (DefaultAssets.isEmptyAttachmentId(muzzleId)) {
            muzzleId = gun.getBuiltInAttachmentId(stack, AttachmentType.MUZZLE);
        }
        return TimelessAPI.getClientAttachmentIndex(muzzleId)
                .map(ClientAttachmentIndex::getMuzzleFlashOffset).orElse(0f) / 16f;
    }

    private static void capture(LocalPlayer player, ItemStack stack, Vec3 origin, float partialTick, Matrix4f muzzleToWorld) {
        Vector3f position = muzzleToWorld.transformProject(0, 0, 0, new Vector3f());
        Vector3f ahead = muzzleToWorld.transformProject(0, 0, -1, new Vector3f());
        Vec3 direction = new Vec3(ahead.sub(position)).normalize();
        Vec3 muzzle = origin.add(new Vec3(position));
        Vec3 eye = player.getEyePosition(partialTick);
        BarrelPose pose = BarrelPose.fromWorld(muzzle.subtract(eye), direction,
                player.getViewXRot(partialTick), player.getViewYRot(partialTick));
        if (!pose.isValid()) {
            return;
        }

        IGun gun = (IGun) stack.getItem();
        renderedMuzzle = new RenderedMuzzle(player, eye, new BarrelPose.Ray(muzzle, direction));
        latestSample = new ShotSample(player, stack, gun.getGunId(stack), pose, System.nanoTime());
    }

    public static @Nullable MuzzleShotPayload shotPayload(LocalPlayer player, ItemStack stack,
                                                           ClientMessagePlayerShoot shot) {
        ShotSample sample = latestSample;
        if (sample == null || sample.player != player || sample.stack != stack
                || System.nanoTime() - sample.timestamp > MAX_SAMPLE_AGE || !serverSupportsMuzzle()) {
            return null;
        }
        return new MuzzleShotPayload(shot, sample.gunId, sample.pose);
    }

    public static boolean serverSupportsMuzzle() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection != null && ClientPlatform.supportsMuzzle(connection);
    }

    public static boolean hasCrosshairPose() {
        return view != null && renderedMuzzle != null && !Minecraft.getInstance().options.getCameraType().isMirrored();
    }

    public static @Nullable CrosshairPoint crosshair(Window window) {
        RenderedMuzzle muzzle = renderedMuzzle;
        Vec3 origin = BarrelPose.clearOrigin(muzzle.player, muzzle.eye, muzzle.ray.origin());
        Vec3 end = origin.add(muzzle.ray.direction().scale(AIM_RANGE));
        Vec3 target = BlockRayTrace.rayTraceBlocks(muzzle.player.level(), new ClipContext(origin, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, muzzle.player)).getLocation();

        double entityRange = Math.min(ENTITY_AIM_RANGE, origin.distanceTo(target));
        Vec3 nearEnd = origin.add(muzzle.ray.direction().scale(entityRange));
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(muzzle.player.level(), muzzle.player,
                origin, nearEnd, new AABB(origin, nearEnd).inflate(1), entity -> entity.isPickable() && !entity.isSpectator(), 0);
        if (entityHit != null) {
            target = entityHit.getLocation();
        }
        return view.project(target, window);
    }

    public record CrosshairPoint(float x, float y) {}

    private record View(Vec3 position, Matrix4f worldToClip) {
        private @Nullable CrosshairPoint project(Vec3 worldPoint, Window window) {
            Vec3 offset = worldPoint.subtract(position);
            Vector4f clip = new Vector4f((float) offset.x, (float) offset.y, (float) offset.z, 1).mul(worldToClip);
            if (!(clip.w > 0)) {
                return null;
            }
            float x = clip.x / clip.w;
            float y = clip.y / clip.w;
            if (!(Math.abs(x) <= 1 && Math.abs(y) <= 1)) {
                return null;
            }
            return new CrosshairPoint((1 + x) * window.getGuiScaledWidth() * 0.5f,
                    (1 - y) * window.getGuiScaledHeight() * 0.5f);
        }
    }

    private record RenderedMuzzle(LocalPlayer player, Vec3 eye, BarrelPose.Ray ray) {}

    private record ShotSample(LocalPlayer player, ItemStack stack, ResourceLocation gunId, BarrelPose pose,
                              long timestamp) {}
}
