package dev.realisticmuzzle.mixin.client;

import com.tacz.guns.entity.EntityKineticBullet;
import dev.realisticmuzzle.mixin.KineticBulletAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityKineticBullet.class, remap = false)
abstract class KineticBulletSpawnMixin {
    @Inject(method = "readSpawnData", at = @At("TAIL"))
    private void realisticMuzzle$recordClientSpawn(CallbackInfo ci) {
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        ((KineticBulletAccessor) bullet).realisticMuzzle$setStartPos(bullet.position());
    }
}
