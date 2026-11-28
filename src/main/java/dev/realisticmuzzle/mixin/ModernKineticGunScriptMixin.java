package dev.realisticmuzzle.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import dev.realisticmuzzle.BarrelPose;
import dev.realisticmuzzle.ServerShotContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BooleanSupplier;

@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
abstract class ModernKineticGunScriptMixin {
    @Shadow @Final private LivingEntity shooter;
    @Shadow @Final private ItemStack itemStack;

    @WrapOperation(method = "shootOnce", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/util/CycleTaskHelper;addCycleTask(Ljava/util/function/BooleanSupplier;JI)V"))
    private void realisticMuzzle$keepPoseForBurst(BooleanSupplier task, long period, int cycles,
                                                   Operation<Void> original) {
        ServerShotContext shot = ServerShotContext.forGun(shooter, itemStack);
        BooleanSupplier firingCycle = shot == null ? task : () -> shot.runCycle(task);
        original.call(firingCycle, period, cycles);
    }

    @WrapOperation(method = "lambda$shootOnce$2", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/item/gun/AbstractGunItem;doBulletSpread("
                    + "Lcom/tacz/guns/entity/shooter/ShooterDataHolder;Lnet/minecraft/world/item/ItemStack;"
                    + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/projectile/Projectile;IFFFF)V"))
    private void realisticMuzzle$startAtBarrel(AbstractGunItem gun, ShooterDataHolder data, ItemStack stack,
                                               LivingEntity shooter, Projectile projectile, int index, float speed,
                                               float inaccuracy, float pitch, float yaw, Operation<Void> original) {
        ServerShotContext shot = ServerShotContext.forGun(shooter, stack);
        if (shot == null) {
            original.call(gun, data, stack, shooter, projectile, index, speed, inaccuracy, pitch, yaw);
            return;
        }

        BarrelPose.Ray ray = shot.pose().resolve(shooter, shooter.getEyePosition(), pitch, yaw);
        projectile.setPos(ray.origin());
        ((KineticBulletAccessor) projectile).realisticMuzzle$setStartPos(ray.origin());
        original.call(gun, data, stack, shooter, projectile, index, speed, inaccuracy, ray.pitch(), ray.yaw());
        projectile.setOldPosAndRot();
    }
}
