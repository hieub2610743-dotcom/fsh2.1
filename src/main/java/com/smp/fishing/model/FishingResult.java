package com.smp.fishing.model;

import java.util.UUID;

public class FishingResult {
    public UUID sessionId;
    public String speciesId = "tangled_line";
    public String displayName = "Cước Rối";
    public int tier = 1;
    public boolean isBoss32 = false;
    public FishQuality quality = FishQuality.DEFECT;
    public double weightKg = 0.0;
    public int lengthCm = 0;
    public double hookScore = 0.0;
    public double reelScore = 0.0;
    public double landScore = 0.0;
    public double totalScore = 0.0;
    public int passScore = 65;
    public int minStageScore = 50;
    public boolean hasLandStep = false;
    public double htPct = 0.0;
    public double txPct = 0.0;
    public double stdPct = 0.0;
    public boolean passed = false;
    public boolean snapped = false;
    public boolean aborted = false;
    public String statusNote = "";
}
