package com.smp.fishing.model;

public enum FishBehavior {
    MIXED("mixed", "HỖN HỢP", "Đổi nhịp ngẫu nhiên"),
    DART("dart", "PHÓNG TIA", "Chựng yên rồi lao cực nhanh"),
    SINKER("sinker", "CHÌM SÂU", "Ghì đáy rồi vọt ngược"),
    FLOATER("floater", "NỔI MẶT", "Lượn cao rồi bổ nhào"),
    BURST("burst", "BÙNG NỔ", "Nhử chậm rồi phóng liên tiếp"),
    CHAOS("chaos", "CUỒNG LOẠN", "Giả hướng + lao liên hoàn");

    public final String id;
    public final String badge;
    public final String hint;

    FishBehavior(String id, String badge, String hint) {
        this.id = id;
        this.badge = badge;
        this.hint = hint;
    }

    public static FishBehavior byId(String id) {
        if (id == null) return MIXED;
        for (FishBehavior b : values()) {
            if (b.id.equalsIgnoreCase(id)) return b;
        }
        return MIXED;
    }
}
