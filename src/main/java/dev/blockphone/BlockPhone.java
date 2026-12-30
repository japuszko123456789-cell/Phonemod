package dev.blockphone;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public class BlockPhone implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(Phone::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Phone::reset));
    }
}
