package com.smp.fishing.model;

public enum FishQuality {
    DEFECT("DEFECT", "defect", "Phế phẩm", "§c✖", 0xFFFF395A, 0.50),
    STANDARD("STANDARD", "standard", "Chuẩn", "§7•", 0xFF2EE67E, 1.00),
    FINE("FINE", "fine", "Tinh xảo", "§b✦", 0xFF36BAF2, 1.50),
    LEGENDARY("LEGENDARY", "legendary", "Huyền thoại", "§6★", 0xFFFED602, 5.00);

    public final String nbtToken;
    public final String lowerId;
    public final String viLabel;
    public final String symbol;
    public final int argbColor;
    public final double weightBonusMult;

    FishQuality(String nbtToken, String lowerId, String viLabel, String symbol, int argbColor, double weightBonusMult) {
        this.nbtToken = nbtToken;
        this.lowerId = lowerId;
        this.viLabel = viLabel;
        this.symbol = symbol;
        this.argbColor = argbColor;
        this.weightBonusMult = weightBonusMult;
    }

    public String loreLine() {
        return symbol + " Phẩm chất: " + viLabel;
    }

    public String headline() {
        return switch (this) {
            case LEGENDARY -> "★ HUYỀN THOẠI ★";
            case FINE -> "✦ TINH XẢO ✦";
            case STANDARD -> "• CHUẨN •";
            case DEFECT -> "✖ PHẾ PHẨM ✖";
        };
    }

    public static FishQuality byToken(String token) {
        if (token == null) return STANDARD;
        String t = token.trim().toUpperCase();
        for (FishQuality q : values()) {
            if (q.nbtToken.equals(t)) return q;
        }
        return switch (t) {
            case "PHE_PHAM", "LOI", "FLAWED" -> DEFECT;
            case "TINH_XAO", "MASTERWORK" -> FINE;
            case "HUYEN_THOAI", "MYTHIC" -> LEGENDARY;
            default -> STANDARD;
        };
    }
}
