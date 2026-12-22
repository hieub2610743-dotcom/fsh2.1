package com.smp.fishing;

import com.smp.fishing.command.FishingCommands;
import com.smp.fishing.config.FishingConfig;
import com.smp.fishing.item.ModItems;
import com.smp.fishing.network.FishingPackets;
import com.smp.fishing.service.FishingSessionManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.TypedActionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SmpFishingMod implements ModInitializer {
    public static final String MOD_ID = "smp_fishing";
    public static final String MOD_VERSION = "1.1.0";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        FishingConfig.load();
        ModItems.register();
        FishingPackets.registerServerReceivers();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            FishingCommands.register(dispatcher)
        );

        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!stack.isOf(Items.FISHING_ROD)) {
                return TypedActionResult.pass(stack);
            }
            if (world.isClient) {
                return TypedActionResult.pass(stack);
            }
            if (player instanceof ServerPlayerEntity serverPlayer) {
                if (FishingSessionManager.hasActiveSession(serverPlayer.getUuid())) {
                    return TypedActionResult.fail(stack);
                }
                FishingSessionManager.StartOutcome outcome = FishingSessionManager.tryStartFromBobber(serverPlayer, hand, stack);
                if (outcome == FishingSessionManager.StartOutcome.STARTED) {
                    return TypedActionResult.success(stack, false);
                }
                if (outcome == FishingSessionManager.StartOutcome.BLOCKED_NOT_FISHER) {
                    return TypedActionResult.fail(stack);
                }
            }
            return TypedActionResult.pass(stack);
        });

        ServerTickEvents.END_SERVER_TICK.register(FishingSessionManager::tick);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            FishingSessionManager.clearPlayer(handler.getPlayer().getUuid())
        );

        FishingConfig cfg = FishingConfig.get();
        LOGGER.info(
            "SMP Fishing v{} đã sẵn sàng — {} loài cá + cước rối | T4={}% T5={}% (cap gộp={}%) | Mồi giả: {} | Mất cá GĐ1 T4–T5: {} | Ngư dân: {} ({}).",
            MOD_VERSION, ModItems.fishCount(), cfg.weightT4, cfg.weightT5, cfg.combinedHighTierCapPercent,
            cfg.fakeBitesEnabled, cfg.loseFishOnStage1MissHighTier, cfg.requireFisherTag, cfg.fisherTag
        );
    }
}
