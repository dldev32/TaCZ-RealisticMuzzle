package dev.realisticmuzzle;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(RealisticMuzzle.MOD_ID)
public final class RealisticMuzzle {
    public static final String MOD_ID = "tacz_realistic_muzzle";

    public RealisticMuzzle(IEventBus modBus) {
        modBus.addListener(this::registerPayloads);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(
                MuzzleShotPayload.TYPE, MuzzleShotPayload.STREAM_CODEC, MuzzleShotPayload::handle);
    }
}
