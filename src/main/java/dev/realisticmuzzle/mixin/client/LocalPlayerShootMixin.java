package dev.realisticmuzzle.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.tacz.guns.client.gameplay.LocalPlayerShoot;
import com.tacz.guns.network.message.ClientMessagePlayerShoot;
import dev.realisticmuzzle.MuzzleShotPayload;
import dev.realisticmuzzle.client.ClientMuzzle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LocalPlayerShoot.class, remap = false)
abstract class LocalPlayerShootMixin {
    @Shadow @Final private LocalPlayer player;

    @WrapOperation(method = "lambda$doShoot$3", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/network/PacketDistributor;sendToServer("
                    + "Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;"
                    + "[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"))
    private void realisticMuzzle$sendBarrelPose(CustomPacketPayload payload, CustomPacketPayload[] extra,
                                                Operation<Void> original, @Local(argsOnly = true) ItemStack stack) {
        MuzzleShotPayload shot = payload instanceof ClientMessagePlayerShoot request
                ? ClientMuzzle.shotPayload(player, stack, request) : null;
        original.call(shot != null ? shot : payload, extra);
    }
}
