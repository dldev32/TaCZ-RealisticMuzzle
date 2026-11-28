package dev.realisticmuzzle;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;

public record ServerShotContext(ServerPlayer player, ItemStack stack, BarrelPose pose) {
    private static final ThreadLocal<ServerShotContext> ACTIVE = new ThreadLocal<>();

    public static @Nullable ServerShotContext forGun(LivingEntity shooter, ItemStack stack) {
        ServerShotContext active = ACTIVE.get();
        return active != null && active.player == shooter && active.stack == stack ? active : null;
    }

    public void run(Runnable shot) {
        runCycle(() -> {
            shot.run();
            return true;
        });
    }

    public boolean runCycle(BooleanSupplier shot) {
        ServerShotContext previous = ACTIVE.get();
        ACTIVE.set(this);
        try {
            return shot.getAsBoolean();
        } finally {
            if (previous == null) {
                ACTIVE.remove();
            } else {
                ACTIVE.set(previous);
            }
        }
    }
}
