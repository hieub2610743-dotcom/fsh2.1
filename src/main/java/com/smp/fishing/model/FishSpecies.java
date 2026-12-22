package com.smp.fishing.model;

import java.util.Locale;

public enum FishSpecies {
    // T1 · Thường (16x16)
    RIVER_CARP("river_carp", "Cá Chép Sông", 1, false, "Sông, hồ · Cả ngày", 0.8, 3.8, 22, 58, 12, BossMechanic.NONE, 20L),
    CLIMBING_PERCH("climbing_perch", "Cá Rô Đồng", 1, false, "Sông, ao đồng · Cả ngày", 0.2, 0.9, 14, 28, 12, BossMechanic.NONE, 18L),
    SILVER_HERRING("silver_herring", "Cá Trích Bạc", 1, false, "Biển nông, bờ sông · Cả ngày", 0.3, 1.4, 18, 38, 10, BossMechanic.NONE, 22L),
    FLAGTAIL_FISH("flagtail_fish", "Cá Cờ Đuôi Én", 1, false, "Suối, hồ nước ngọt · Cả ngày", 0.4, 1.8, 20, 42, 10, BossMechanic.NONE, 24L),

    // T2 · Hiếm (16x16)
    EBONY_SNAKEHEAD("ebony_snakehead", "Cá Lóc Mun", 2, false, "Đầm lầy, rừng ngập mặn · Trời mưa", 1.5, 6.2, 38, 86, 10, BossMechanic.NONE, 55L),
    ELECTRIC_EEL("electric_eel", "Lươn Điện", 2, false, "Đầm lầy · Trời mưa", 2.0, 9.5, 65, 140, 8, BossMechanic.NONE, 70L),
    MUD_LANTERNFISH("mud_lanternfish", "Cá Đèn Lồng Bùn", 2, false, "Đầm lầy hoặc hang thấp (Y<40) · Đêm", 0.6, 2.8, 24, 52, 8, BossMechanic.NONE, 65L),
    SPOTTED_GROUPER("spotted_grouper", "Cá Mú Đốm", 2, false, "Đại dương nông, rạn đá · Cả ngày", 2.5, 12.0, 42, 95, 10, BossMechanic.NONE, 60L),
    BLUEWING_FLYING_FISH("bluewing_flying_fish", "Cá Chuồn Xanh", 2, false, "Đại dương nông · Ngày nắng", 0.5, 2.1, 26, 48, 9, BossMechanic.NONE, 58L),

    // T3 · Sử thi (16x16)
    BLUEFIN_TUNA("bluefin_tuna", "Cá Ngừ Vây Xanh", 3, false, "Đại dương sâu · Cả ngày", 18.0, 85.0, 110, 210, 10, BossMechanic.NONE, 140L),
    VENOM_STINGRAY("venom_stingray", "Cá Đuối Độc", 3, false, "Rạn san hô / biển ấm · Đêm", 8.0, 36.0, 75, 165, 8, BossMechanic.NONE, 155L),
    SILVER_SWORDFISH("silver_swordfish", "Cá Kiếm Bạc", 3, false, "Đại dương sâu · Cả ngày", 22.0, 110.0, 130, 260, 8, BossMechanic.NONE, 175L),
    GLOW_CAVEFISH("glow_cavefish", "Cá Hang Phát Quang", 3, false, "Hang Lush Caves hoặc Y<0", 1.2, 6.4, 32, 74, 9, BossMechanic.NONE, 150L),
    FROST_COD("frost_cod", "Cá Tuyết Băng", 3, false, "Biển băng / tuyết lạnh · Đêm", 4.5, 19.0, 58, 120, 9, BossMechanic.NONE, 160L),

    // T4 · Cổ đại (16x16)
    GOLDEN_AROWANA("golden_arowana", "Cá Rồng Vàng", 4, false, "Rừng nhiệt đới · Bình minh / Mưa", 6.0, 24.0, 72, 135, 10, BossMechanic.NONE, 850L),
    SAWSHARK("sawshark", "Cá Mập Cưa", 4, false, "Đại dương sâu · Ban đêm", 35.0, 145.0, 160, 320, 10, BossMechanic.NONE, 920L),
    OBSIDIAN_EEL("obsidian_eel", "Chình Hắc Diện", 4, false, "Khe nứt sâu (Y<16) / Biển sâu · Đêm", 14.0, 58.0, 140, 290, 9, BossMechanic.NONE, 980L),
    STORM_BEHEMOTH("storm_behemoth", "Quái Ngư Bão Tố", 4, false, "Đại dương sâu · Giông bão sét", 60.0, 240.0, 190, 380, 9, BossMechanic.NONE, 1150L),

    // T5 · Boss Huyền thoại (32x32)
    CRIMSON_DRAGONFISH("crimson_dragonfish", "Long Ngư Xích Huyết", 5, true, "Rừng ngập mặn / Đầm lầy · Đêm + Mưa", 120.0, 390.0, 260, 480, 10, BossMechanic.SHRINK_BAR, 4500L),
    GLACIAL_NARWHAL("glacial_narwhal", "Kỳ Lân Băng Giá", 5, true, "Biển băng · Ban đêm", 240.0, 720.0, 340, 560, 10, BossMechanic.FREEZE_BAR, 4800L),
    THUNDERBOLT_LEVIATHAN("thunderbolt_leviathan", "Thủy Quái Lôi Điện", 5, true, "Đại dương sâu · Giông bão sét", 380.0, 1150.0, 420, 680, 10, BossMechanic.REVERSE_CONTROLS, 5500L),
    GOLDEN_CORAL_KING("golden_coral_king", "Vua San Hô Vàng", 5, true, "Biển ấm / San hô · Bình minh / Hoàng hôn", 95.0, 280.0, 220, 410, 10, BossMechanic.DECOY_CLONES, 4600L),
    ABYSSAL_ANCIENT_FISH("abyssal_ancient_fish", "Cổ Ngư Vực Thẳm", 5, true, "Deep Dark / Y<-32", 420.0, 1300.0, 450, 740, 10, BossMechanic.ABYSSAL_DARKNESS, 6000L);

    public final String id;
    public final String viName;
    public final int tier;
    public final boolean isBoss32;
    public final String habitatDesc;
    public final double minWeightKg;
    public final double maxWeightKg;
    public final int minLengthCm;
    public final int maxLengthCm;
    public final int baseWeightInTier;
    public final BossMechanic bossMechanic;
    public final long referenceCopperValue;

    FishSpecies(String id, String viName, int tier, boolean isBoss32, String habitatDesc,
                double minWeightKg, double maxWeightKg, int minLengthCm, int maxLengthCm,
                int baseWeightInTier, BossMechanic bossMechanic, long referenceCopperValue) {
        this.id = id;
        this.viName = viName;
        this.tier = tier;
        this.isBoss32 = isBoss32;
        this.habitatDesc = habitatDesc;
        this.minWeightKg = minWeightKg;
        this.maxWeightKg = maxWeightKg;
        this.minLengthCm = minLengthCm;
        this.maxLengthCm = maxLengthCm;
        this.baseWeightInTier = baseWeightInTier;
        this.bossMechanic = bossMechanic;
        this.referenceCopperValue = referenceCopperValue;
    }

    public static FishSpecies byId(String id) {
        if (id == null) return null;
        String norm = id.trim().toLowerCase(Locale.ROOT);
        if (norm.startsWith("smp_fishing:")) {
            norm = norm.substring("smp_fishing:".length());
        }
        for (FishSpecies sp : values()) {
            if (sp.id.equals(norm)) return sp;
        }
        return null;
    }

    public boolean isEligible(String biomeId, int y, boolean raining, boolean thundering, long timeOfDay, boolean openWater, boolean requireOpenWaterForBoss) {
        String b = biomeId == null ? "" : biomeId.toLowerCase(Locale.ROOT);
        long t = ((timeOfDay % 24000L) + 24000L) % 24000L;
        boolean isDay = t < 12000L;
        boolean isNight = t >= 13000L && t < 23000L;
        boolean isDawn = t >= 22500L || t < 2000L;
        boolean isDusk = t >= 11500L && t < 14000L;
        boolean isDawnOrDusk = isDawn || isDusk;

        boolean isRiver = b.contains("river");
        boolean isSwamp = b.contains("swamp");
        boolean isMangrove = b.contains("mangrove");
        boolean isWarmOcean = b.contains("warm_ocean");
        boolean isDeepOcean = b.contains("deep_") && b.contains("ocean");
        boolean isAnyOcean = b.contains("ocean") || b.contains("beach") || b.contains("shore");
        boolean isShallowOcean = isAnyOcean && !isDeepOcean;
        boolean isFrozen = b.contains("frozen") || b.contains("ice") || b.contains("snowy");
        boolean isFrozenOcean = isAnyOcean && isFrozen;
        boolean isJungle = b.contains("jungle");
        boolean isLushCave = b.contains("lush_caves");
        boolean isDeepDark = b.contains("deep_dark");

        if (isBoss32 && requireOpenWaterForBoss && !openWater) {
            return false;
        }

        return switch (this) {
            // T1
            case RIVER_CARP, CLIMBING_PERCH -> true; // universal fallback
            case SILVER_HERRING -> isShallowOcean || isRiver || isAnyOcean;
            case FLAGTAIL_FISH -> !isAnyOcean && !isDeepDark;

            // T2
            case EBONY_SNAKEHEAD -> (isSwamp || isMangrove) && (raining || isNight);
            case ELECTRIC_EEL -> (isSwamp || isMangrove) && raining;
            case MUD_LANTERNFISH -> (isSwamp || isMangrove || y < 40) && isNight;
            case SPOTTED_GROUPER -> isShallowOcean || isWarmOcean;
            case BLUEWING_FLYING_FISH -> isShallowOcean && isDay && !raining;

            // T3
            case BLUEFIN_TUNA -> isDeepOcean;
            case VENOM_STINGRAY -> (isWarmOcean || isDeepOcean) && isNight;
            case SILVER_SWORDFISH -> isDeepOcean;
            case GLOW_CAVEFISH -> isLushCave || y < 0;
            case FROST_COD -> isFrozenOcean || (isFrozen && isNight);

            // T4
            case GOLDEN_AROWANA -> isJungle && (isDawn || raining);
            case SAWSHARK -> isDeepOcean && isNight;
            case OBSIDIAN_EEL -> (y < 16 || isDeepOcean) && isNight;
            case STORM_BEHEMOTH -> isDeepOcean && thundering;

            // T5 Bosses
            case CRIMSON_DRAGONFISH -> (isSwamp || isMangrove) && isNight && raining;
            case GLACIAL_NARWHAL -> isFrozenOcean && isNight;
            case THUNDERBOLT_LEVIATHAN -> isDeepOcean && thundering;
            case GOLDEN_CORAL_KING -> isWarmOcean && isDawnOrDusk;
            case ABYSSAL_ANCIENT_FISH -> isDeepDark || y < -32;
        };
    }

    public static String tierName(int tier) {
        return switch (tier) {
            case 1 -> "Thường";
            case 2 -> "Hiếm";
            case 3 -> "Sử thi";
            case 4 -> "Cổ đại";
            case 5 -> "Boss Huyền thoại";
            default -> "Thường";
        };
    }

    public static int tierBorderColor(int tier) {
        return switch (tier) {
            case 1 -> 0xFF2E3A56;
            case 2 -> 0xFF36BAF2;
            case 3 -> 0xFFC083FC;
            case 4 -> 0xFFFF395A;
            case 5 -> 0xFFFED602;
            default -> 0xFF2E3A56;
        };
    }
}
