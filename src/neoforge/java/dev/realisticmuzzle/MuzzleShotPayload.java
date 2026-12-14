package dev.realisticmuzzle;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.network.message.ClientMessagePlayerShoot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record MuzzleShotPayload(ClientMessagePlayerShoot shot, ResourceLocation gunId, BarrelPose pose)
        implements CustomPacketPayload {
    public static final Type<MuzzleShotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealisticMuzzle.MOD_ID, "shoot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MuzzleShotPayload> STREAM_CODEC =
            StreamCodec.of(MuzzleShotPayload::encode, MuzzleShotPayload::decode);

    @Override
    public Type<MuzzleShotPayload> type() {
        return TYPE;
    }

    public static void handle(MuzzleShotPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            ItemStack stack = player.getMainHandItem();
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun != null && payload.gunId.equals(gun.getGunId(stack)) && payload.pose.isValid()) {
                // The original handler runs its queued work immediately on the game thread.
                new ServerShotContext(player, stack, payload.pose).run(
                        () -> ClientMessagePlayerShoot.handle(payload.shot, context));
            } else {
                ClientMessagePlayerShoot.handle(payload.shot, context);
            }
        });
    }

    private static void encode(RegistryFriendlyByteBuf buffer, MuzzleShotPayload payload) {
        ClientMessagePlayerShoot.STREAM_CODEC.encode(buffer, payload.shot);
        buffer.writeResourceLocation(payload.gunId);
        buffer.writeVec3(payload.pose.offset());
        buffer.writeVec3(payload.pose.direction());
    }

    private static MuzzleShotPayload decode(RegistryFriendlyByteBuf buffer) {
        ClientMessagePlayerShoot shot = ClientMessagePlayerShoot.STREAM_CODEC.decode(buffer);
        ResourceLocation gunId = buffer.readResourceLocation();
        Vec3 offset = buffer.readVec3();
        Vec3 direction = buffer.readVec3();
        return new MuzzleShotPayload(shot, gunId, new BarrelPose(offset, direction));
    }
}
