package dev.realisticmuzzle.client;

import dev.realisticmuzzle.RealisticMuzzle;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = RealisticMuzzle.MOD_ID, value = Dist.CLIENT)
public final class ClientPlatform {
    private static @Nullable Matrix4f viewRotation;
    private static float frameTime;

    private ClientPlatform() {}

    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            viewRotation = null;
            ClientMuzzle.beginFrame();
        } else {
            ClientMuzzle.finishFrame();
        }
    }

    @SubscribeEvent
    public static void captureWorldView(RenderLevelStageEvent event) {
        // In Forge 1.20.1 AFTER_LEVEL carries the projection stack. AFTER_SKY
        // supplies the view rotation before the player's model is drawn.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            viewRotation = new Matrix4f(event.getPoseStack().last().pose());
            frameTime = event.getPartialTick();
            ClientMuzzle.captureWorldView(event.getCamera(), event.getProjectionMatrix(), viewRotation);
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            ClientMuzzle.afterLevel(event.getCamera());
        }
    }

    static @Nullable Matrix4f thirdPersonPose(Matrix4f muzzle) {
        // The 1.20.1 renderer includes camera rotation in the entity's pose.
        return viewRotation == null ? null : new Matrix4f(viewRotation).invert().mul(muzzle);
    }

    static float partialTick(Camera camera) {
        return frameTime;
    }

    static boolean supportsMuzzle(ClientPacketListener connection) {
        return RealisticMuzzle.serverSupportsMuzzle(connection.getConnection());
    }
}
