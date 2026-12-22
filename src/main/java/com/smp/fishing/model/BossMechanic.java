package com.smp.fishing.model;

public enum BossMechanic {
    NONE("none", "", ""),
    SHRINK_BAR("shrink_bar", "XÍCH HUYẾT", "Co 55% thanh + đẩy dòng khi giật đỏ!"),
    FREEZE_BAR("freeze_bar", "BĂNG GIÁ", "Nhấp [SPACE] ×4–5 rã băng nhanh!"),
    REVERSE_CONTROLS("reverse_controls", "BÃO SÉT", "Đảo chiều & lật lại giữa Surge!"),
    DECOY_CLONES("decoy_clones", "BÓNG GIẢ", "Canh tia lóe vàng theo nhịp!"),
    ABYSSAL_DARKNESS("abyssal_darkness", "VỰC TỐI", "Theo nhịp quét sonar trong bóng tối!");

    public final String id;
    public final String badge;
    public final String hint;

    BossMechanic(String id, String badge, String hint) {
        this.id = id;
        this.badge = badge;
        this.hint = hint;
    }

    public static BossMechanic byId(String id) {
        if (id == null) return NONE;
        for (BossMechanic m : values()) {
            if (m.id.equalsIgnoreCase(id)) return m;
        }
        return NONE;
    }
}
