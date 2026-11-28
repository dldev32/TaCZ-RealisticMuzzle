package dev.realisticmuzzle.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = EntityKineticBullet.class, remap = false)
public interface KineticBulletAccessor {
    @Accessor("startPos")
    Vec3 realisticMuzzle$getStartPos();

    @Accessor("startPos")
    void realisticMuzzle$setStartPos(Vec3 position);
}
