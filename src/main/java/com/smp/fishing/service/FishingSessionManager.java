package com.smp.fishing.service;

import com.smp.fishing.config.FishingConfig;
import com.smp.fishing.item.ModItems;
import com.smp.fishing.mixin.FishingBobberAccessor;
import com.smp.fishing.model.BossMechanic;
import com.smp.fishing.model.FishBehavior;
import com.smp.fishing.model.FishQuality;
import com.smp.fishing.model.FishSpecies;
import com.smp.fishing.model.FishingResult;
import com.smp.fishing.model.FishingSessionStart;
import com.smp.fishing.network.FishingPackets;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class FishingSessionManager {
    private static final SecureRandom RNG = new SecureRandom();
    private static final Map<UUID, PendingSession> ACTIVE = new ConcurrentHashMap<>();

    private static final class PendingSession {
        final UUID sessionId;
        final UUID playerUuid;
        final FishSpecies species;
        final Hand hand;
        final long startMs;
        final int luckLevel;
        final FishingSessionStart payload;
        final boolean adminTest;

        PendingSession(UUID sessionId, UUID playerUuid, FishSpecies species, Hand hand,
                       long startMs, int luckLevel, FishingSessionStart payload, boolean adminTest) {
            this.sessionId = sessionId;
            this.playerUuid = playerUuid;
            this.species = species;
            this.hand = hand;
            this.startMs = startMs;
            this.luckLevel = luckLevel;
            this.payload = payload;
            this.adminTest = adminTest;
        }
    }

    public static final class TierRates {
        public final double[] pct = new double[6]; // index 1..5
    }

    public enum StartOutcome {
        NOT_READY,
        STARTED,
        BLOCKED_NOT_FISHER
    }

    public static boolean isFisher(ServerPlayerEntity player) {
        FishingConfig cfg = FishingConfig.get();
        if (!cfg.requireFisherTag) {
            return true;
        }
        return player.getCommandTags().contains(cfg.fisherTag);
    }

    private static void sendNotFisherFeedback(ServerPlayerEntity player) {
        player.sendMessage(Text.literal("§cChỉ Ngư dân mới có thể tham gia minigame câu cá!"), true);
        player.getWorld().playSound(
            null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.PLAYERS, 0.6f, 1.0f
        );
    }

    private FishingSessionManager() {}

    public static boolean hasActiveSession(UUID playerUuid) {
        return ACTIVE.containsKey(playerUuid);
    }

    public static void clearPlayer(UUID playerUuid) {
        ACTIVE.remove(playerUuid);
    }

    public static FishBehavior pickBehavior(FishSpecies species) {
        if (species == null) {
            return FishBehavior.MIXED;
        }
        return switch (species) {
            // T1
            case RIVER_CARP -> FishBehavior.MIXED;
            case CLIMBING_PERCH -> FishBehavior.FLOATER;
            case SILVER_HERRING -> FishBehavior.DART;
            case FLAGTAIL_FISH -> FishBehavior.FLOATER;
            // T2
            case EBONY_SNAKEHEAD -> FishBehavior.SINKER;
            case ELECTRIC_EEL -> FishBehavior.DART;
            case MUD_LANTERNFISH -> FishBehavior.SINKER;
            case SPOTTED_GROUPER -> FishBehavior.SINKER;
            case BLUEWING_FLYING_FISH -> FishBehavior.FLOATER;
            // T3
            case BLUEFIN_TUNA -> FishBehavior.BURST;
            case VENOM_STINGRAY -> FishBehavior.SINKER;
            case SILVER_SWORDFISH -> FishBehavior.DART;
            case GLOW_CAVEFISH -> FishBehavior.MIXED;
            case FROST_COD -> FishBehavior.SINKER;
            // T4
            case GOLDEN_AROWANA -> FishBehavior.FLOATER;
            case SAWSHARK -> FishBehavior.BURST;
            case OBSIDIAN_EEL -> FishBehavior.DART;
            case STORM_BEHEMOTH -> FishBehavior.CHAOS;
            // T5 Bosses
            case CRIMSON_DRAGONFISH -> FishBehavior.BURST;
            case GLACIAL_NARWHAL -> FishBehavior.SINKER;
            case THUNDERBOLT_LEVIATHAN -> FishBehavior.CHAOS;
            case GOLDEN_CORAL_KING -> FishBehavior.FLOATER;
            case ABYSSAL_ANCIENT_FISH -> FishBehavior.CHAOS;
        };
    }

    public static TierRates computeEffectiveRates(int luckLevel) {
        FishingConfig cfg = FishingConfig.get();
        double w1 = cfg.weightT1;
        double w2 = cfg.weightT2;
        double w3 = cfg.weightT3;
        double w4 = cfg.weightT4;
        double w5 = cfg.weightT5;

        double total = w1 + w2 + w3 + w4 + w5;
        if (total <= 0.0) {
            w1 = 55.0; w2 = 32.0; w3 = 12.9; w4 = 0.08; w5 = 0.02;
            total = 100.0;
        }

        double p1 = w1 / total * 100.0;
        double p2 = w2 / total * 100.0;
        double p3 = w3 / total * 100.0;
        double p4 = w4 / total * 100.0;
        double p5 = w5 / total * 100.0;

        double luckBonus = Math.max(0, Math.min(10, luckLevel));
        if (cfg.luckAffectsHighTierCap && luckBonus > 0) {
            p4 *= (1.0 + luckBonus * 0.08);
            p5 *= (1.0 + luckBonus * 0.08);
        }

        // Enforce strict combined T4+T5 cap (default <= 0.10%)
        double highSum = p4 + p5;
        double cap = cfg.combinedHighTierCapPercent;
        if (highSum > cap) {
            double scale = highSum > 0 ? cap / highSum : 0.0;
            p4 *= scale;
            p5 *= scale;
            highSum = p4 + p5;
        }

        double lowSum = p1 + p2 + p3;
        double remaining = Math.max(0.0, 100.0 - highSum);
        if (lowSum <= 0.0) {
            p1 = remaining;
            p2 = 0.0;
            p3 = 0.0;
        } else {
            double scale = remaining / lowSum;
            p1 *= scale;
            p2 *= scale;
            p3 *= scale;
        }

        // Luck subtly upgrades T1 -> T2/T3 without touching T4+T5 cap
        if (luckBonus > 0) {
            double shift = Math.min(p1 * 0.40, luckBonus * 2.5);
            p1 -= shift;
            p2 += shift * 0.65;
            p3 += shift * 0.35;
        }

        TierRates r = new TierRates();
        r.pct[1] = p1;
        r.pct[2] = p2;
        r.pct[3] = p3;
        r.pct[4] = p4;
        r.pct[5] = p5;
        return r;
    }

    public static List<FishSpecies> getEligibleSpecies(ServerPlayerEntity player, BlockPos pos, int tier, boolean openWater) {
        World world = player.getWorld();
        String biomeId = world.getBiome(pos).getKey()
            .map(key -> key.getValue().toString())
            .orElse("minecraft:plains");
        boolean raining = world.isRaining();
        boolean thundering = world.isThundering();
        long timeOfDay = world.getTimeOfDay();
        boolean requireOpenWater = FishingConfig.get().requireOpenWaterForBoss;

        List<FishSpecies> list = new ArrayList<>();
        for (FishSpecies sp : FishSpecies.values()) {
            if (sp.tier == tier && sp.isEligible(biomeId, pos.getY(), raining, thundering, timeOfDay, openWater, requireOpenWater)) {
                list.add(sp);
            }
        }
        return list;
    }

    public static boolean isOpenWaterArea(World world, BlockPos center) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 0; dy++) {
                    if (!world.getFluidState(center.add(dx, dy, dz)).isIn(FluidTags.WATER)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static int computeLuckLevel(ServerPlayerEntity player, ItemStack rod) {
        int luck = 0;
        if (rod != null && !rod.isEmpty()) {
            luck += EnchantmentHelper.getLuckOfTheSea(rod);
        }
        StatusEffectInstance eff = player.getStatusEffect(StatusEffects.LUCK);
        if (eff != null) {
            luck += eff.getAmplifier() + 1;
        }
        return Math.max(0, Math.min(10, luck));
    }

    public static StartOutcome tryStartFromBobber(ServerPlayerEntity player, Hand hand, ItemStack rod) {
        FishingBobberEntity bobber = player.fishHook;
        if (bobber == null || player.isSpectator()) {
            return StartOutcome.NOT_READY;
        }
        int countdown = ((FishingBobberAccessor) bobber).smpFishing$getHookCountdown();
        if (countdown <= 0) {
            return StartOutcome.NOT_READY;
        }
        if (!isFisher(player)) {
            discardBobber(player);
            sendNotFisherFeedback(player);
            return StartOutcome.BLOCKED_NOT_FISHER;
        }
        int luck = computeLuckLevel(player, rod);
        BlockPos pos = bobber.getBlockPos();
        boolean openWater = isOpenWaterArea(player.getWorld(), pos);
        FishSpecies rolled = rollSpecies(player, pos, luck, openWater);
        startSession(player, rolled, hand, luck, false, null);
        return StartOutcome.STARTED;
    }

    public static void startAdminTestSession(ServerPlayerEntity player, int tier) {
        startAdminTestSession(player, tier, null);
    }

    public static void startAdminTestSession(ServerPlayerEntity player, int tier, FishBehavior behaviorOverride) {
        int clampedTier = Math.max(1, Math.min(5, tier));
        List<FishSpecies> eligible = getEligibleSpecies(player, player.getBlockPos(), clampedTier, true);
        if (eligible.isEmpty()) {
            for (FishSpecies sp : FishSpecies.values()) {
                if (sp.tier == clampedTier) {
                    eligible.add(sp);
                }
            }
        }
        FishSpecies pick = eligible.isEmpty()
            ? FishSpecies.RIVER_CARP
            : eligible.get(RNG.nextInt(eligible.size()));
        startSession(player, pick, Hand.MAIN_HAND, computeLuckLevel(player, player.getMainHandStack()), true, behaviorOverride);
    }

    public static void startAdminTestBoss(ServerPlayerEntity player, FishSpecies boss, FishBehavior behaviorOverride) {
        startSession(player, boss, Hand.MAIN_HAND, computeLuckLevel(player, player.getMainHandStack()), true, behaviorOverride);
    }

    private static FishSpecies rollSpecies(ServerPlayerEntity player, BlockPos pos, int luckLevel, boolean openWater) {
        TierRates rates = computeEffectiveRates(luckLevel);
        double roll = RNG.nextDouble() * 100.0;
        double acc = 0.0;
        int rolledTier = 1;
        for (int t = 1; t <= 5; t++) {
            acc += rates.pct[t];
            if (roll < acc) {
                rolledTier = t;
                break;
            }
        }

        for (int t = rolledTier; t >= 1; t--) {
            List<FishSpecies> eligible = getEligibleSpecies(player, pos, t, openWater);
            if (!eligible.isEmpty()) {
                int weightSum = 0;
                for (FishSpecies sp : eligible) {
                    weightSum += Math.max(1, sp.baseWeightInTier);
                }
                int pick = RNG.nextInt(weightSum);
                int cursor = 0;
                for (FishSpecies sp : eligible) {
                    cursor += Math.max(1, sp.baseWeightInTier);
                    if (pick < cursor) {
                        return sp;
                    }
                }
                return eligible.get(0);
            }
        }
        return FishSpecies.RIVER_CARP;
    }

    private static void startSession(ServerPlayerEntity player, FishSpecies species, Hand hand, int luckLevel,
                                     boolean adminTest, FishBehavior behaviorOverride) {
        FishingConfig cfg = FishingConfig.get();
        UUID sessionId = UUID.randomUUID();
        FishingSessionStart start = new FishingSessionStart();
        start.sessionId = sessionId;
        start.seed = RNG.nextLong();
        start.tier = species.tier;
        start.passScore = cfg.getPassScore(species.tier);
        start.minStageScore = cfg.getMinStageScore(species.tier);
        start.landRounds = cfg.getLandRounds(species.tier);
        start.hasLandStep = start.landRounds > 0;
        start.barHeight = cfg.getBarHeight(species.tier);
        start.slackCharges = cfg.getSlackCharges(species.tier);
        start.brakeCharges = cfg.getBrakeCharges(species.tier);
        start.bossMechanic = species.bossMechanic == null ? BossMechanic.NONE : species.bossMechanic;
        start.behavior = behaviorOverride != null ? behaviorOverride : pickBehavior(species);
        start.maxTimeSec = cfg.getMaxTimeSec(species.tier);
        start.htCapPct = (float) cfg.legendaryQualityMaxPercent;
        start.luckLevel = luckLevel;
        start.fakeBitesEnabled = cfg.fakeBitesEnabled;
        start.loseFishOnStage1MissHighTier = cfg.loseFishOnStage1MissHighTier;
        start.shadowTitle = switch (species.tier) {
            case 1 -> "Bóng Cá Nhỏ";
            case 2 -> "Bóng Cá Lanh Lợi";
            case 3 -> "Bóng Cá Lớn";
            case 4 -> "Bóng Cá Cổ Đại (!)";
            case 5 -> "★ BÓNG THỦY QUÁI BOSS ★";
            default -> "Bóng Cá";
        };

        PendingSession pending = new PendingSession(
            sessionId, player.getUuid(), species, hand,
            System.currentTimeMillis(), luckLevel, start, adminTest
        );
        ACTIVE.put(player.getUuid(), pending);
        FishingPackets.sendStartSession(player, start);
    }

    public static void handleSubmit(ServerPlayerEntity player, UUID sessionId, double hookScore, double reelScore,
                                    double landScore, boolean snapped, String reason) {
        PendingSession session = ACTIVE.get(player.getUuid());
        if (session == null || !session.sessionId.equals(sessionId)) {
            return;
        }
        ACTIVE.remove(player.getUuid());
        if (!session.adminTest && !isFisher(player)) {
            discardBobber(player);
            sendNotFisherFeedback(player);
            FishingResult blocked = new FishingResult();
            blocked.sessionId = sessionId;
            blocked.aborted = true;
            blocked.passed = false;
            blocked.speciesId = "tangled_line";
            blocked.displayName = "Cước Rối";
            blocked.quality = FishQuality.DEFECT;
            blocked.statusNote = "Chỉ Ngư dân mới có thể tham gia minigame câu cá!";
            FishingPackets.sendShowResult(player, blocked);
            return;
        }
        discardBobber(player);
        damageRodIfUsed(player, session);

        FishingConfig cfg = FishingConfig.get();
        long elapsedMs = System.currentTimeMillis() - session.startMs;
        int minMs = cfg.getMinSessionMs(session.species.tier);

        FishingResult res = new FishingResult();
        res.sessionId = sessionId;
        res.passScore = session.payload.passScore;
        res.minStageScore = session.payload.minStageScore;
        res.hasLandStep = session.payload.hasLandStep;
        res.hookScore = clampScore(hookScore);
        res.reelScore = clampScore(reelScore);
        res.landScore = res.hasLandStep ? clampScore(landScore) : 0.0;
        res.totalScore = res.hasLandStep
            ? (res.hookScore * 0.25 + res.reelScore * 0.50 + res.landScore * 0.25)
            : (res.hookScore * 0.30 + res.reelScore * 0.70);

        if (!snapped && elapsedMs < minMs) {
            res.snapped = true;
            res.passed = false;
            res.statusNote = "Phiên câu bất thường (quá nhanh) — bị hủy chống gian lận!";
            finishFail(player, session, res);
            return;
        }

        if (snapped) {
            res.snapped = true;
            res.passed = false;
            res.statusNote = (reason != null && !reason.isEmpty()) ? reason : "Dây cước đã đứt!";
            finishFail(player, session, res);
            return;
        }

        boolean stagePass = res.hookScore >= res.minStageScore
            && res.reelScore >= res.minStageScore
            && (!res.hasLandStep || res.landScore >= res.minStageScore);

        if (!stagePass || res.totalScore < res.passScore) {
            res.passed = false;
            res.snapped = false;
            res.statusNote = "Chưa đủ điểm đạt (cần tổng ≥ " + res.passScore + ", mỗi vòng ≥ " + res.minStageScore + ").";
            finishFail(player, session, res);
            return;
        }

        // Compute dynamic quality odds from score performance margin
        double margin = Math.max(0.0, Math.min(1.0, (res.totalScore - res.passScore) / Math.max(1.0, 100.0 - res.passScore)));
        double luckFactor = Math.min(0.35, session.luckLevel * 0.04);
        double htMax = cfg.legendaryQualityMaxPercent;
        double htPct = Math.min(htMax, htMax * (0.15 + 0.85 * Math.pow(margin, 2.0)) * (1.0 + luckFactor));
        double txPct = Math.min(45.0, 6.0 + margin * 32.0 + luckFactor * 18.0);
        double stdPct = Math.max(0.0, 100.0 - htPct - txPct);

        res.htPct = htPct;
        res.txPct = txPct;
        res.stdPct = stdPct;

        double qRoll = RNG.nextDouble() * 100.0;
        FishQuality quality;
        if (qRoll < htPct) {
            quality = FishQuality.LEGENDARY;
        } else if (qRoll < htPct + txPct) {
            quality = FishQuality.FINE;
        } else {
            quality = FishQuality.STANDARD;
        }

        FishSpecies sp = session.species;
        double sizeRoll = Math.pow(RNG.nextDouble(), 1.35);
        double weight = sp.minWeightKg + (sp.maxWeightKg - sp.minWeightKg) * sizeRoll * quality.weightBonusMult;
        weight = Math.min(sp.maxWeightKg * 1.4, Math.round(weight * 100.0) / 100.0);
        int length = (int) Math.round(sp.minLengthCm + (sp.maxLengthCm - sp.minLengthCm) * Math.min(1.0, sizeRoll * (0.85 + 0.15 * quality.weightBonusMult)));

        ItemStack reward = createFishStack(sp, quality, weight, length);
        giveOrDrop(player, reward);

        res.passed = true;
        res.speciesId = sp.id;
        res.displayName = sp.viName;
        res.tier = sp.tier;
        res.isBoss32 = sp.isBoss32;
        res.quality = quality;
        res.weightKg = weight;
        res.lengthCm = length;
        res.statusNote = sp.isBoss32 ? "★ Đã hạ gục Thủy Quái Boss! ★" : "Câu thành công!";

        player.getWorld().playSound(
            null, player.getX(), player.getY(), player.getZ(),
            (sp.isBoss32 || quality == FishQuality.LEGENDARY)
                ? SoundEvents.ENTITY_PLAYER_LEVELUP
                : SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
            SoundCategory.PLAYERS, 0.85f, sp.isBoss32 ? 0.9f : 1.15f
        );

        MinecraftServer server = player.getServer();
        if (server != null && !session.adminTest) {
            if (cfg.broadcastT5Catch && sp.tier == 5) {
                server.getPlayerManager().broadcast(
                    Text.literal(String.format(Locale.ROOT,
                        "§6§l[SMP FISHING] §e%s §fđã câu được Boss §6%s §f(%s§f, §e%.2f kg§f, §b%d cm§f)!",
                        player.getName().getString(), sp.viName, quality.symbol + " " + quality.viLabel, weight, length)),
                    false
                );
            } else if (cfg.broadcastLegendaryQuality && quality == FishQuality.LEGENDARY) {
                server.getPlayerManager().broadcast(
                    Text.literal(String.format(Locale.ROOT,
                        "§6[SMP FISHING] §e%s §fđã câu được §6★ HUYỀN THOẠI ★ §b%s §f(§e%.2f kg§f)!",
                        player.getName().getString(), sp.viName, weight)),
                    false
                );
            }
        }

        FishingPackets.sendShowResult(player, res);
    }

    public static void handleAbort(ServerPlayerEntity player, UUID sessionId) {
        PendingSession session = ACTIVE.get(player.getUuid());
        if (session == null || !session.sessionId.equals(sessionId)) {
            return;
        }
        ACTIVE.remove(player.getUuid());
        discardBobber(player);
        damageRodIfUsed(player, session);

        FishingResult res = new FishingResult();
        res.sessionId = sessionId;
        res.aborted = true;
        res.passed = false;
        res.speciesId = "tangled_line";
        res.displayName = "Cước Rối";
        res.quality = FishQuality.DEFECT;
        res.statusNote = "Bạn đã thu cần giữa chừng.";
        giveOrDrop(player, createTangledLine());

        broadcastSnapIfNeeded(player, session);
    }

    private static void finishFail(ServerPlayerEntity player, PendingSession session, FishingResult res) {
        res.speciesId = "tangled_line";
        res.displayName = "Cước Rối";
        res.tier = session.species.tier;
        res.isBoss32 = false;
        res.quality = FishQuality.DEFECT;
        giveOrDrop(player, createTangledLine());

        player.getWorld().playSound(
            null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 0.8f, 0.85f
        );

        broadcastSnapIfNeeded(player, session);
        FishingPackets.sendShowResult(player, res);
    }

    private static void broadcastSnapIfNeeded(ServerPlayerEntity player, PendingSession session) {
        FishingConfig cfg = FishingConfig.get();
        if (session.adminTest || !cfg.broadcastOnSnapHighTier) {
            return;
        }
        if (session.species.tier >= cfg.broadcastOnSnapMinTier && player.getServer() != null) {
            String tierLabel = session.species.tier == 5 ? "§6Boss Thủy Quái" : "§cCá Cổ Đại";
            player.getServer().getPlayerManager().broadcast(
                Text.literal("§c[SMP FISHING] §7" + player.getName().getString()
                    + " vừa bị một " + tierLabel + " §7giật đứt cước..."),
                false
            );
        }
    }

    public static void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        int maxMs = FishingConfig.get().maxSessionMs;
        Iterator<Map.Entry<UUID, PendingSession>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, PendingSession> entry = it.next();
            PendingSession s = entry.getValue();
            if (now - s.startMs > maxMs) {
                it.remove();
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(s.playerUuid);
                if (player != null) {
                    discardBobber(player);
                    giveOrDrop(player, createTangledLine());
                    player.sendMessage(Text.literal("§c[SMP Fishing] Hết giờ kéo cá — dây cước đã bị rối!"), false);
                }
            }
        }
    }

    public static ItemStack createFishStack(FishSpecies species, FishQuality quality, double weightKg, int lengthCm) {
        ItemStack stack = new ItemStack(ModItems.getFishItem(species));
        NbtCompound nbt = stack.getOrCreateNbt();
        // Standard keys recognized by smp_market's ForgeQualityDetector
        nbt.putString("SmpForgeQuality", quality.nbtToken);
        nbt.putString("quality", quality.lowerId);
        nbt.putString("FishSpecies", species.id);
        nbt.putInt("FishTier", species.tier);
        nbt.putBoolean("BossFish", species.isBoss32);
        nbt.putDouble("WeightKg", Math.round(weightKg * 100.0) / 100.0);
        nbt.putInt("LengthCm", lengthCm);

        NbtCompound display = nbt.getCompound("display");
        NbtList lore = new NbtList();
        lore.add(NbtString.of(Text.Serializer.toJson(Text.literal(quality.loreLine()))));
        display.put("Lore", lore);
        nbt.put("display", display);
        return stack;
    }

    public static ItemStack createTangledLine() {
        ItemStack stack = new ItemStack(ModItems.TANGLED_LINE);
        NbtCompound nbt = stack.getOrCreateNbt();
        nbt.putString("SmpForgeQuality", FishQuality.DEFECT.nbtToken);
        nbt.putString("quality", FishQuality.DEFECT.lowerId);
        NbtCompound display = nbt.getCompound("display");
        NbtList lore = new NbtList();
        lore.add(NbtString.of(Text.Serializer.toJson(Text.literal(FishQuality.DEFECT.loreLine()))));
        display.put("Lore", lore);
        nbt.put("display", display);
        return stack;
    }

    public static void giveOrDrop(ServerPlayerEntity player, ItemStack stack) {
        if (!player.getInventory().insertStack(stack)) {
            player.dropItem(stack, false);
        }
    }

    private static void discardBobber(ServerPlayerEntity player) {
        if (player.fishHook != null) {
            player.fishHook.discard();
        }
    }

    private static void damageRodIfUsed(ServerPlayerEntity player, PendingSession session) {
        if (session.adminTest || player.getAbilities().creativeMode) {
            return;
        }
        ItemStack rod = player.getStackInHand(session.hand);
        if (rod.isOf(Items.FISHING_ROD)) {
            rod.damage(1, player, p -> p.sendToolBreakStatus(session.hand));
        }
    }

    private static double clampScore(double val) {
        if (Double.isNaN(val) || Double.isInfinite(val)) return 0.0;
        return Math.max(0.0, Math.min(100.0, val));
    }

    public static double rollRandomWeight(FishSpecies sp, FishQuality q) {
        double sizeRoll = Math.pow(RNG.nextDouble(), 1.35);
        double w = sp.minWeightKg + (sp.maxWeightKg - sp.minWeightKg) * sizeRoll * q.weightBonusMult;
        return Math.min(sp.maxWeightKg * 1.4, Math.round(w * 100.0) / 100.0);
    }

    public static int rollRandomLength(FishSpecies sp, FishQuality q) {
        double sizeRoll = Math.pow(RNG.nextDouble(), 1.35);
        return (int) Math.round(sp.minLengthCm + (sp.maxLengthCm - sp.minLengthCm) * Math.min(1.0, sizeRoll * (0.85 + 0.15 * q.weightBonusMult)));
    }
}
