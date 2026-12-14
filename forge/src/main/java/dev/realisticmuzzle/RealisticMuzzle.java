package dev.realisticmuzzle;

import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod(RealisticMuzzle.MOD_ID)
public final class RealisticMuzzle {
    public static final String MOD_ID = "tacz_realistic_muzzle";
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryBuild(MOD_ID, "shoot"), () -> PROTOCOL,
            NetworkRegistry.acceptMissingOr(PROTOCOL), NetworkRegistry.acceptMissingOr(PROTOCOL));

    public RealisticMuzzle() {
        CHANNEL.messageBuilder(MuzzleShotPayload.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MuzzleShotPayload::encode)
                .decoder(MuzzleShotPayload::decode)
                .consumerMainThread(MuzzleShotPayload::handle)
                .add();
    }

    public static boolean serverSupportsMuzzle(Connection connection) {
        return connection.isMemoryConnection() || CHANNEL.isRemotePresent(connection);
    }
}
