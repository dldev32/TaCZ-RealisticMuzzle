package dev.realisticmuzzle;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.network.message.ClientMessagePlayerShoot;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record MuzzleShotPayload(ClientMessagePlayerShoot shot, ResourceLocation gunId, BarrelPose pose) {
    void encode(FriendlyByteBuf buffer) {
        ClientMessagePlayerShoot.encode(shot, buffer);
        buffer.writeResourceLocation(gunId);
        writeVec3(buffer, pose.offset());
        writeVec3(buffer, pose.direction());
    }

    static MuzzleShotPayload decode(FriendlyByteBuf buffer) {
        ClientMessagePlayerShoot shot = ClientMessagePlayerShoot.decode(buffer);
        ResourceLocation gunId = buffer.readResourceLocation();
        return new MuzzleShotPayload(shot, gunId, new BarrelPose(readVec3(buffer), readVec3(buffer)));
    }

    private static void writeVec3(FriendlyByteBuf buffer, Vec3 vector) {
        buffer.writeDouble(vector.x);
        buffer.writeDouble(vector.y);
        buffer.writeDouble(vector.z);
    }

    private static Vec3 readVec3(FriendlyByteBuf buffer) {
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    void handle(Supplier<NetworkEvent.Context> context) {
        ServerPlayer player = context.get().getSender();
        if (player == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun != null && gunId.equals(gun.getGunId(stack)) && pose.isValid()) {
            // Forge runs TaCZ's nested enqueueWork immediately on the server thread.
            new ServerShotContext(player, stack, pose).run(() -> ClientMessagePlayerShoot.handle(shot, context));
        } else {
            ClientMessagePlayerShoot.handle(shot, context);
        }
    }
}
