package com.smp.fishing.model;

import java.util.UUID;

public class FishingSessionStart {
    public UUID sessionId;
    public long seed;
    public int tier;
    public int passScore;
    public int minStageScore;
    public boolean hasLandStep;
    public int landRounds;
    public float barHeight;
    public int slackCharges;
    public int brakeCharges;
    public BossMechanic bossMechanic = BossMechanic.NONE;
    public FishBehavior behavior = FishBehavior.MIXED;
    public float maxTimeSec;
    public float htCapPct;
    public String shadowTitle;
    public int luckLevel;
    public boolean fakeBitesEnabled = true;
    public boolean loseFishOnStage1MissHighTier = true;
}
