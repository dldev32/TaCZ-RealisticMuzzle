package dev.realisticmuzzle;

import com.tacz.guns.util.block.BlockRayTrace;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Muzzle offset from the shooter's eyes and unit barrel direction in player view space.
 * Negative Z points forward, with X to the right and Y up.
 */
public record BarrelPose(Vec3 offset, Vec3 direction) {
    // The longest stock first-person models place the muzzle almost four blocks from the eye.
    private static final double MAX_DISTANCE = 4.5;
    private static final double MIN_FORWARD = Math.cos(Math.toRadians(55));
    private static final double WALL_CLEARANCE = 0.01;

    public static BarrelPose fromWorld(Vec3 offset, Vec3 direction, float pitch, float yaw) {
        Quaterniond inverseView = viewRotation(pitch, yaw).conjugate();
        return new BarrelPose(rotate(offset, inverseView), rotate(direction, inverseView).normalize());
    }

    public boolean isValid() {
        double directionLength = direction.lengthSqr();
        return offset.lengthSqr() <= MAX_DISTANCE * MAX_DISTANCE
                && Math.abs(offset.x) <= 0.85
                && Math.abs(offset.y) <= 1.35
                && offset.z <= 0.25
                && directionLength >= 0.99
                && directionLength <= 1.01
                && -direction.z >= MIN_FORWARD;
    }

    public Ray resolve(LivingEntity shooter, Vec3 eye, float pitch, float yaw) {
        Quaterniond view = viewRotation(pitch, yaw);
        Vec3 muzzle = eye.add(rotate(offset, view));
        return new Ray(clearOrigin(shooter, eye, muzzle), rotate(direction, view).normalize());
    }

    public static Vec3 clearOrigin(LivingEntity shooter, Vec3 eye, Vec3 muzzle) {
        Level level = shooter.level();
        ChunkPos chunk = new ChunkPos(BlockPos.containing(muzzle));
        if (!level.getChunkSource().hasChunk(chunk.x, chunk.z)) {
            return eye;
        }
        BlockHitResult hit = BlockRayTrace.rayTraceBlocks(level,
                new ClipContext(eye, muzzle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        if (hit.getType() == HitResult.Type.MISS) {
            return muzzle;
        }
        Vec3 offset = muzzle.subtract(eye);
        double distance = Math.min(offset.length(), hit.getLocation().distanceTo(eye));
        return eye.add(offset.normalize().scale(Math.max(0, distance - WALL_CLEARANCE)));
    }

    private static Quaterniond viewRotation(float pitch, float yaw) {
        return new Quaterniond().rotationYXZ(Math.toRadians(180 - yaw), Math.toRadians(-pitch), 0);
    }

    private static Vec3 rotate(Vec3 vector, Quaterniond rotation) {
        Vector3d transformed = new Vector3d(vector.x, vector.y, vector.z).rotate(rotation);
        return new Vec3(transformed.x, transformed.y, transformed.z);
    }

    public record Ray(Vec3 origin, Vec3 direction) {
        public float pitch() {
            return (float) Math.toDegrees(Math.atan2(-direction.y, direction.horizontalDistance()));
        }

        public float yaw() {
            return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        }
    }
}
