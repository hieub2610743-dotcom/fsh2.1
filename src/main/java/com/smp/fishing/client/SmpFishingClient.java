package com.smp.fishing.client;

import com.smp.fishing.model.FishingResult;
import com.smp.fishing.model.FishingSessionStart;
import com.smp.fishing.network.FishingPackets;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

@Environment(EnvType.CLIENT)
public class SmpFishingClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(FishingPackets.START_SESSION, (client, handler, buf, responseSender) -> {
            FishingSessionStart start = FishingPackets.readStartSession(buf);
            client.execute(() -> client.setScreen(new FishingMinigameScreen(start)));
        });

        ClientPlayNetworking.registerGlobalReceiver(FishingPackets.SHOW_RESULT, (client, handler, buf, responseSender) -> {
            FishingResult res = FishingPackets.readShowResult(buf);
            client.execute(() -> {
                if (client.currentScreen instanceof FishingMinigameScreen screen) {
                    screen.showServerResult(res);
                }
            });
        });
    }
}
