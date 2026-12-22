package com.smp.fishing.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.smp.fishing.SmpFishingMod;
import com.smp.fishing.config.FishingConfig;
import com.smp.fishing.model.FishBehavior;
import com.smp.fishing.model.FishQuality;
import com.smp.fishing.model.FishSpecies;
import com.smp.fishing.service.FishingSessionManager;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;

public final class FishingCommands {
    private FishingCommands() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("smpfishing")
            .then(CommandManager.literal("info").executes(ctx -> showInfo(ctx.getSource())))
            .then(CommandManager.literal("rates").executes(ctx -> showRates(ctx.getSource())))
            .then(CommandManager.literal("reload")
                .requires(src -> src.hasPermissionLevel(2))
                .executes(ctx -> {
                    FishingConfig.load();
                    FishingConfig cfg = FishingConfig.get();
                    ctx.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                        "§a[SMP Fishing v%s] Đã tải lại smp_fishing.json (T4=%.3f%%, T5=%.3f%%, cap gộp=%.3f%%, mồi giả=%s, mất GĐ1=%s).",
                        SmpFishingMod.MOD_VERSION, cfg.weightT4, cfg.weightT5, cfg.combinedHighTierCapPercent,
                        cfg.fakeBitesEnabled ? "BẬT" : "TẮT",
                        cfg.loseFishOnStage1MissHighTier ? "BẬT" : "TẮT")), false);
                    return 1;
                }))
            .then(CommandManager.literal("test")
                .requires(src -> src.hasPermissionLevel(2))
                .then(CommandManager.argument("tier", IntegerArgumentType.integer(1, 5))
                    .executes(ctx -> {
                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                        int tier = IntegerArgumentType.getInteger(ctx, "tier");
                        FishingSessionManager.startAdminTestSession(player, tier);
                        ctx.getSource().sendFeedback(() -> Text.literal("§b[SMP Fishing] Bắt đầu test minigame Tier " + tier + "..."), false);
                        return 1;
                    })
                    .then(CommandManager.argument("behavior", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            for (FishBehavior b : FishBehavior.values()) {
                                builder.suggest(b.id);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> {
                            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                            int tier = IntegerArgumentType.getInteger(ctx, "tier");
                            String bRaw = StringArgumentType.getString(ctx, "behavior");
                            FishBehavior behavior = FishBehavior.byId(bRaw);
                            FishingSessionManager.startAdminTestSession(player, tier, behavior);
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                "§b[SMP Fishing] Bắt đầu test Tier " + tier + " với AI §e" + behavior.badge + "§b..."), false);
                            return 1;
                        }))))
            .then(CommandManager.literal("testboss")
                .requires(src -> src.hasPermissionLevel(2))
                .then(CommandManager.argument("species", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (FishSpecies sp : FishSpecies.values()) {
                            if (sp.isBoss32) {
                                builder.suggest(sp.id);
                            }
                        }
                        return builder.buildFuture();
                    })
                    .executes(ctx -> runTestBoss(ctx.getSource(), StringArgumentType.getString(ctx, "species"), null))
                    .then(CommandManager.argument("behavior", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            for (FishBehavior b : FishBehavior.values()) {
                                builder.suggest(b.id);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> runTestBoss(
                            ctx.getSource(),
                            StringArgumentType.getString(ctx, "species"),
                            FishBehavior.byId(StringArgumentType.getString(ctx, "behavior"))
                        )))))
            .then(CommandManager.literal("give")
                .requires(src -> src.hasPermissionLevel(2))
                .then(CommandManager.argument("species", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (FishSpecies sp : FishSpecies.values()) {
                            builder.suggest(sp.id);
                        }
                        builder.suggest("tangled_line");
                        return builder.buildFuture();
                    })
                    .executes(ctx -> giveFish(ctx.getSource(), StringArgumentType.getString(ctx, "species"), "standard"))
                    .then(CommandManager.argument("quality", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest("defect");
                            builder.suggest("standard");
                            builder.suggest("fine");
                            builder.suggest("legendary");
                            return builder.buildFuture();
                        })
                        .executes(ctx -> giveFish(
                            ctx.getSource(),
                            StringArgumentType.getString(ctx, "species"),
                            StringArgumentType.getString(ctx, "quality")
                        )))))
        );
    }

    private static int runTestBoss(ServerCommandSource source, String speciesId, FishBehavior behaviorOverride) {
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            FishSpecies sp = FishSpecies.byId(speciesId);
            if (sp == null || !sp.isBoss32) {
                source.sendError(Text.literal("Không tìm thấy Boss 32×32: " + speciesId));
                return 0;
            }
            FishingSessionManager.startAdminTestBoss(player, sp, behaviorOverride);
            FishBehavior shown = behaviorOverride != null ? behaviorOverride : FishingSessionManager.pickBehavior(sp);
            source.sendFeedback(() -> Text.literal("§6[SMP Fishing] Test Boss §e" + sp.viName
                + " §8(" + sp.bossMechanic.badge + " · AI " + shown.badge + ")..."), false);
            return 1;
        } catch (Exception e) {
            source.sendError(Text.literal("Lỗi khi test Boss: " + e.getMessage()));
            return 0;
        }
    }

    private static int showInfo(ServerCommandSource source) {
        FishingConfig cfg = FishingConfig.get();
        FishingSessionManager.TierRates r = FishingSessionManager.computeEffectiveRates(0);
        source.sendFeedback(() -> Text.literal("§6§l=== SMP Fishing v" + SmpFishingMod.MOD_VERSION + " — Câu Cá Hardcore ==="), false);
        source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
            "§7Tỉ lệ nền: §fT1 %.2f%% §8| §bT2 %.2f%% §8| §dT3 %.2f%% §8| §cT4 %.3f%% §8| §6T5 %.3f%%",
            r.pct[1], r.pct[2], r.pct[3], r.pct[4], r.pct[5])), false);
        source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
            "§7Giới hạn gộp T4+T5: §e≤ %.3f%% §8| §7Luck phá cap: §f%s §8| §7Phẩm chất HT max: §6%.2f%%",
            cfg.combinedHighTierCapPercent, cfg.luckAffectsHighTierCap ? "BẬT" : "TẮT", cfg.legendaryQualityMaxPercent)), false);
        source.sendFeedback(() -> Text.literal("§7Nhấp mồi giả: " + (cfg.fakeBitesEnabled ? "§aBẬT" : "§cTẮT")
            + " §8| §7Mất cá GĐ1 (T4–T5): " + (cfg.loseFishOnStage1MissHighTier ? "§cBẬT" : "§7TẮT")
            + " §8| §7Nghề: " + (cfg.requireFisherTag ? "§a" + cfg.fisherTag : "§cTẮT")), false);
        source.sendFeedback(() -> Text.literal("§7Lệnh: §f/smpfishing rates §8| §7Admin: §f/smpfishing test <1..5> [ai], testboss <id> [ai], give <id> [quality], reload"), false);
        return 1;
    }

    private static int showRates(ServerCommandSource source) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            return showInfo(source);
        }
        int luck = FishingSessionManager.computeLuckLevel(player, player.getMainHandStack());
        boolean openWater = FishingSessionManager.isOpenWaterArea(player.getWorld(), player.getBlockPos());
        String biomeId = player.getWorld().getBiome(player.getBlockPos()).getKey()
            .map(k -> k.getValue().toString()).orElse("unknown");
        FishingSessionManager.TierRates r = FishingSessionManager.computeEffectiveRates(luck);

        source.sendFeedback(() -> Text.literal("§b[SMP Fishing] Biome: §f" + biomeId
            + " §8| §bLuck: §f" + luck + " §8| §bNước mở: §f" + (openWater ? "Có" : "Không")
            + " §8| §bNgư dân: " + (FishingSessionManager.isFisher(player) ? "§aCó" : "§cKhông")), false);
        for (int t = 1; t <= 5; t++) {
            final int tier = t;
            List<FishSpecies> eligible = FishingSessionManager.getEligibleSpecies(player, player.getBlockPos(), tier, openWater);
            StringBuilder names = new StringBuilder();
            for (int i = 0; i < eligible.size(); i++) {
                if (i > 0) names.append(", ");
                names.append(eligible.get(i).viName);
            }
            String listStr = names.length() == 0 ? "§8(không có loài đủ điều kiện)" : "§f" + names;
            source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "§eT%d (%.3f%%): %s", tier, r.pct[tier], listStr)), false);
        }
        return 1;
    }

    private static int giveFish(ServerCommandSource source, String speciesId, String qualityToken) {
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            if (speciesId.equalsIgnoreCase("tangled_line")) {
                FishingSessionManager.giveOrDrop(player, FishingSessionManager.createTangledLine());
                source.sendFeedback(() -> Text.literal("§aĐã trao Cước Rối."), false);
                return 1;
            }
            FishSpecies sp = FishSpecies.byId(speciesId);
            if (sp == null) {
                source.sendError(Text.literal("Không tìm thấy loài cá: " + speciesId));
                return 0;
            }
            FishQuality q = FishQuality.byToken(qualityToken);
            double w = FishingSessionManager.rollRandomWeight(sp, q);
            int len = FishingSessionManager.rollRandomLength(sp, q);
            ItemStack stack = FishingSessionManager.createFishStack(sp, q, w, len);
            FishingSessionManager.giveOrDrop(player, stack);
            source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "§aĐã trao §f%s §8[%s§8] §e%.2f kg §8| §b%d cm", sp.viName, q.viLabel, w, len)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(Text.literal("Lỗi khi trao cá: " + e.getMessage()));
            return 0;
        }
    }
}
