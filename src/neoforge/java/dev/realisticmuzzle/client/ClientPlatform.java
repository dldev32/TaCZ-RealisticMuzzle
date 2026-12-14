package dev.realisticmuzzle.client;

import dev.realisticmuzzle.MuzzleShotPayload;
import dev.realisticmuzzle.RealisticMuzzle;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = RealisticMuzzle.MOD_ID, value = Dist.CLIENT)
public final class ClientPlatform {
    private ClientPlatform() {}

    @SubscribeEvent
    public static void beginFrame(RenderFrameEvent.Pre event) {
        ClientMuzzle.beginFrame();
    }

    @SubscribeEvent
    public static void captureWorldView(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            ClientMuzzle.captureWorldView(event.getCamera(), event.getProjectionMatrix(), event.getModelViewMatrix());
            ClientMuzzle.afterLevel(event.getCamera());
        }
    }

    @SubscribeEvent
    public static void finishFrame(RenderFrameEvent.Post event) {
        ClientMuzzle.finishFrame();
    }

    static Matrix4f thirdPersonPose(Matrix4f muzzle) {
        return new Matrix4f(muzzle);
    }

    static float partialTick(Camera camera) {
        return camera.getPartialTickTime();
    }

    static boolean supportsMuzzle(ClientPacketListener connection) {
        return NetworkRegistry.hasChannel(connection, MuzzleShotPayload.TYPE.id());
    }
}
