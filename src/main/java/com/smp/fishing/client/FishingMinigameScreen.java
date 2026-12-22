package com.smp.fishing.client;

import com.smp.fishing.model.BossMechanic;
import com.smp.fishing.model.FishBehavior;
import com.smp.fishing.model.FishSpecies;
import com.smp.fishing.model.FishingResult;
import com.smp.fishing.model.FishingSessionStart;
import com.smp.fishing.network.FishingPackets;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.Random;

@Environment(EnvType.CLIENT)
public class FishingMinigameScreen extends Screen {
    private enum Phase { BITE_WAIT, HOOK, HOOK_FLASH, REEL, LAND, WAITING, RESULT }

    // SMP color palette (preserved from v1.0.1)
    private static final int COL_BG = 0xFF080D15;
    private static final int COL_PANEL = 0xFF121925;
    private static final int COL_PANEL_ALT = 0xFF0D1420;
    private static final int COL_BORDER = 0xFF2E3A56;
    private static final int COL_CYAN = 0xFF36BAF2;
    private static final int COL_BRIGHT = 0xFF38F2FF;
    private static final int COL_GOLD = 0xFFFED602;
    private static final int COL_AMBER = 0xFFFFA524;
    private static final int COL_GREEN = 0xFF2EE67E;
    private static final int COL_RED = 0xFFFF395A;
    private static final int COL_ICE = 0xFF8EE5FF;
    private static final int COL_VIOLET = 0xFFA855F7;
    private static final int COL_MUTED = 0xFF8C9BB8;
    private static final int COL_TEXT = 0xFFC5D2E8;

    private static final int MAX_COMBO = 10;
    private static final int MAX_PARTICLES = 40;

    private final FishingSessionStart start;
    private final FishBehavior behavior;
    private final Random rng;
    private final int tierBorder;

    private Phase phase;
    private boolean submitted = false;
    private boolean closingAfterResult = false;
    private long lastTickNanos;
    private float animTime = 0.0f;

    // Input edge/repeat guards
    private boolean spaceHeld = false;
    private boolean mouseHeld = false;
    private boolean holdActive = false;
    private boolean qHeld = false;
    private boolean eHeld = false;

    // Screen feel: shake, flash, floating popup, particles
    private float shakeTimer = 0.0f;
    private float shakeMag = 0.0f;
    private float flashTimer = 0.0f;
    private float flashDuration = 0.25f;
    private int flashColor = COL_GOLD;
    private String floatText = "";
    private int floatColor = COL_GOLD;
    private float floatTimer = 0.0f;
    private float floatY = 0.0f;

    private final float[] pX = new float[MAX_PARTICLES];
    private final float[] pY = new float[MAX_PARTICLES];
    private final float[] pVx = new float[MAX_PARTICLES];
    private final float[] pVy = new float[MAX_PARTICLES];
    private final float[] pLife = new float[MAX_PARTICLES];
    private final float[] pMaxLife = new float[MAX_PARTICLES];
    private final int[] pCol = new int[MAX_PARTICLES];
    private int pCursor = 0;

    // Stage 1a: Fake bites / real bite wait
    private int fakeBitesRemaining = 0;
    private int biteState = 0; // 0 = calm, 1 = fake bite active, 2 = real bite active
    private float biteTimer = 0.9f;
    private float biteBannerTimer = 0.0f;
    private String biteBanner = "";
    private int biteBannerColor = COL_CYAN;
    private float bobberDip = 0.0f;
    private float rippleProgress = 0.0f;
    private int earlyWaitMistakes = 0;
    private int realBiteMisses = 0;
    private double hookPenalty = 0.0;

    // Stage 1b: Hook timing
    private float hookPos = 0.0f;
    private float hookDir = 1.0f;
    private final float hookSpeed;
    private final float sweetCenter;
    private final float sweetHalfWidth;
    private double hookScore = 0.0;
    private float hookFlashTimer = 0.0f;
    private boolean failAfterFlash = false;
    private String failReasonAfterFlash = "";
    private String hookBanner = "";
    private int hookBannerColor = COL_CYAN;

    // Stage 2: Reel (6 AI + Golden Core + Combo + Parry [E] + 5 Upgraded Bosses)
    private float barY = 0.35f; // 0 = bottom, 1 = top
    private float barVel = 0.0f;
    private float currentBarH;
    private float fishY = 0.55f;
    private float fishTargetY = 0.55f;
    private float fishVel = 0.0f;
    private float fishRetargetTimer = 0.65f;
    private final float[] trailY = {0.55f, 0.55f, 0.55f, 0.55f};
    private float trailTimer = 0.0f;

    // Behavior AI state
    private float aiPauseTimer = 0.0f;
    private int aiBurstLeft = 0;
    private boolean aiFakeFlipDone = false;
    private float aiCycleTimer = 0.0f;
    private boolean aiTelegraph = false;

    private float reelProgress = 24.0f;
    private float tension = 12.0f;
    private float insideTime = 0.0f;
    private float totalReelTime = 0.0f;
    private float timeLeft;

    // Golden Core + Combo
    private float coreHoldTime = 0.0f;
    private float coreAccum = 0.0f;
    private int combo = 0;
    private int comboPeak = 0;
    private float comboGrace = 0.0f;
    private boolean fishInBar = false;
    private boolean fishInCore = false;

    // Charges, Surge Telegraph & Parry [E]
    private int slackLeft;
    private int brakeLeft;
    private float brakeTimer = 0.0f;

    private boolean surgeTelegraph = false;
    private float surgeTelegraphTimer = 0.0f;
    private boolean surgeTelegraphWarned = false;
    private boolean surgeActive = false;
    private float surgeTimer = 0.0f;
    private float surgeDuration = 2.4f;
    private float surgeElapsed = 0.0f;
    private float calmTimer = 3.0f;
    private float parryWindowTimer = 0.0f;
    private float parryCooldown = 0.0f;
    private boolean parryLockedThisWave = false;
    private int parrySuccessCount = 0;

    // Upgraded Boss mechanics
    private float currentDir = 1.0f;          // SHRINK_BAR water current push
    private float currentFlipTimer = 1.25f;
    private boolean frozen = false;           // FREEZE_BAR
    private int freezeTapsLeft = 0;
    private int freezeTapsMax = 4;
    private float freezeCooldown = 5.0f;
    private boolean controlsReversed = false; // REVERSE_CONTROLS
    private boolean midSurgeFlipped = false;
    private float decoy1Y = 0.25f;            // DECOY_CLONES
    private float decoy2Y = 0.78f;
    private float decoy3Y = 0.48f;
    private float glintCooldown = 1.6f;
    private float glintPeriod = 1.65f;
    private float glintActiveTimer = 0.0f;
    private float darknessAlpha = 0.0f;       // ABYSSAL_DARKNESS
    private float sonarPos = 0.0f;
    private float sonarPingAlpha = 0.0f;

    private double reelScore = 0.0;

    // Stage 3: Land — Vòng Khóa Co Tâm (Shrinking Lock Ring)
    private int landRoundsDone = 0;
    private final int[] landRoundMarks = new int[6]; // 0=pending,1=miss,2=good,3=perfect
    private float lockRadius = 48.0f;
    private float targetRadius = 24.0f;
    private float zoneHalfPx = 7.5f;
    private float coreHalfPx = 3.3f;
    private float landDelayTimer = 0.0f;
    private float landShockRadius = 0.0f;
    private float landShockAlpha = 0.0f;
    private int landShockColor = COL_GOLD;
    private double landScoreSum = 0.0;
    private double landScore = 0.0;
    private String landFeedback = "";
    private int landFeedbackColor = COL_GOLD;
    private float landFeedbackTimer = 0.0f;

    private FishingResult serverResult;
    private ItemStack resultStack = ItemStack.EMPTY;

    public FishingMinigameScreen(FishingSessionStart start) {
        super(Text.literal("SMP Fishing — Câu Cá Hardcore v1.1.0"));
        this.start = start;
        this.behavior = start.behavior == null ? FishBehavior.MIXED : start.behavior;
        this.rng = new Random(start.seed);
        this.tierBorder = FishSpecies.tierBorderColor(start.tier);

        this.hookSpeed = 1.02f + start.tier * 0.25f;
        this.sweetHalfWidth = Math.max(0.065f, 0.165f - start.tier * 0.017f);
        this.sweetCenter = 0.30f + rng.nextFloat() * 0.40f;

        this.currentBarH = start.barHeight;
        this.timeLeft = start.maxTimeSec;
        this.slackLeft = start.slackCharges;
        this.brakeLeft = start.brakeCharges;
        this.calmTimer = Math.max(2.3f, 3.6f - start.tier * 0.22f) + rng.nextFloat() * 0.9f;
        this.freezeCooldown = 4.8f + rng.nextFloat() * 1.8f;

        if (start.fakeBitesEnabled) {
            this.phase = Phase.BITE_WAIT;
            this.fakeBitesRemaining = switch (start.tier) {
                case 1 -> rng.nextInt(2);       // 0–1
                case 2, 3 -> 1 + rng.nextInt(2); // 1–2
                default -> 2 + rng.nextInt(2);   // 2–3
            };
            this.biteState = 0;
            this.biteTimer = 0.70f + rng.nextFloat() * 0.65f;
        } else {
            this.phase = Phase.HOOK;
        }

        this.lastTickNanos = System.nanoTime();
    }

    public void showServerResult(FishingResult res) {
        this.serverResult = res;
        this.phase = Phase.RESULT;
        this.submitted = true;
        this.holdActive = false;
        Item item = Registries.ITEM.get(new Identifier("smp_fishing", res.speciesId == null ? "tangled_line" : res.speciesId));
        this.resultStack = new ItemStack(item);
        if (res.passed) {
            playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, res.isBoss32 ? 0.9f : 1.15f, 0.7f);
            triggerFlash(res.isBoss32 ? COL_GOLD : COL_GREEN, 0.40f);
        } else {
            playSound(SoundEvents.ENTITY_ITEM_BREAK, 0.85f, 0.7f);
            triggerFlash(COL_RED, 0.35f);
            triggerShake(0.28f, 4.0f);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        holdActive = false;
        spaceHeld = false;
        mouseHeld = false;
        qHeld = false;
        eHeld = false;
        super.removed();
    }

    @Override
    public void close() {
        holdActive = false;
        spaceHeld = false;
        mouseHeld = false;
        if (!submitted && phase != Phase.RESULT && phase != Phase.WAITING) {
            ClientPlayNetworking.send(FishingPackets.ABORT_SESSION, FishingPackets.buildAbort(start.sessionId));
            submitted = true;
        }
        closingAfterResult = true;
        super.close();
    }

    private void playSound(SoundEvent evt, float pitch, float vol) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(evt, pitch, vol));
        }
    }

    private void triggerShake(float duration, float magnitude) {
        shakeTimer = Math.max(shakeTimer, duration);
        shakeMag = Math.max(shakeMag, magnitude);
    }

    private void triggerFlash(int color, float duration) {
        flashColor = color;
        flashDuration = Math.max(0.05f, duration);
        flashTimer = flashDuration;
    }

    private void showFloatPopup(String text, int color, float startOffsetY) {
        floatText = text;
        floatColor = color;
        floatTimer = 1.05f;
        floatY = startOffsetY;
    }

    private void spawnBurst(float relX, float relY, int count, int color, float speed) {
        for (int i = 0; i < count; i++) {
            int idx = pCursor;
            pCursor = (pCursor + 1) % MAX_PARTICLES;
            float angle = rng.nextFloat() * (float) (Math.PI * 2.0);
            float mag = speed * (0.35f + rng.nextFloat() * 0.75f);
            pX[idx] = relX;
            pY[idx] = relY;
            pVx[idx] = (float) Math.cos(angle) * mag;
            pVy[idx] = (float) Math.sin(angle) * mag;
            pMaxLife[idx] = 0.35f + rng.nextFloat() * 0.35f;
            pLife[idx] = pMaxLife[idx];
            pCol[idx] = color;
        }
    }

    private void updateParticlesAndFx(float dt) {
        animTime += dt;
        if (shakeTimer > 0.0f) {
            shakeTimer = Math.max(0.0f, shakeTimer - dt);
            if (shakeTimer == 0.0f) shakeMag = 0.0f;
        }
        if (flashTimer > 0.0f) {
            flashTimer = Math.max(0.0f, flashTimer - dt);
        }
        if (floatTimer > 0.0f) {
            floatTimer = Math.max(0.0f, floatTimer - dt);
            floatY -= 16.0f * dt;
        }
        for (int i = 0; i < MAX_PARTICLES; i++) {
            if (pLife[i] > 0.0f) {
                pLife[i] -= dt;
                pX[i] += pVx[i] * dt;
                pY[i] += pVy[i] * dt;
                pVx[i] *= Math.max(0.0f, 1.0f - dt * 2.8f);
                pVy[i] *= Math.max(0.0f, 1.0f - dt * 2.8f);
            }
        }
    }

    private void updateSim(float dt) {
        dt = Math.min(0.05f, Math.max(0.0f, dt));
        updateParticlesAndFx(dt);

        switch (phase) {
            case BITE_WAIT -> updateBiteWait(dt);
            case HOOK -> {
                hookPos += hookDir * hookSpeed * dt;
                if (hookPos >= 1.0f) {
                    hookPos = 1.0f;
                    hookDir = -1.0f;
                } else if (hookPos <= 0.0f) {
                    hookPos = 0.0f;
                    hookDir = 1.0f;
                }
            }
            case HOOK_FLASH -> {
                hookFlashTimer -= dt;
                if (hookFlashTimer <= 0.0f) {
                    if (failAfterFlash) {
                        submitToServer(true, failReasonAfterFlash);
                    } else {
                        phase = Phase.REEL;
                        playSound(SoundEvents.ENTITY_FISHING_BOBBER_SPLASH, 1.0f, 0.6f);
                        showFloatPopup("AI: " + behavior.badge, COL_CYAN, 0.0f);
                    }
                }
            }
            case REEL -> updateReel(dt);
            case LAND -> updateLand(dt);
            default -> {}
        }
    }

    private void updateBiteWait(float dt) {
        if (biteBannerTimer > 0.0f) {
            biteBannerTimer = Math.max(0.0f, biteBannerTimer - dt);
        }
        bobberDip *= Math.max(0.0f, 1.0f - dt * 7.5f);
        rippleProgress += dt * (biteState == 2 ? 2.4f : (biteState == 1 ? 1.4f : 0.7f));
        if (rippleProgress > 1.0f) {
            rippleProgress -= 1.0f;
        }

        biteTimer -= dt;
        if (biteTimer <= 0.0f) {
            if (biteState == 0) {
                if (fakeBitesRemaining > 0) {
                    biteState = 1;
                    biteTimer = 0.52f + rng.nextFloat() * 0.16f;
                    bobberDip = 4.5f;
                    rippleProgress = 0.0f;
                    playSound(SoundEvents.ENTITY_FISHING_BOBBER_SPLASH, 0.72f, 0.30f);
                } else {
                    biteState = 2;
                    biteTimer = Math.max(0.90f, 1.50f - start.tier * 0.10f);
                    bobberDip = 10.0f;
                    rippleProgress = 0.0f;
                    triggerFlash(COL_GOLD, 0.22f);
                    triggerShake(0.14f, 2.2f);
                    spawnBurst(156, 114, 10, COL_GOLD, 48.0f);
                    playSound(SoundEvents.ENTITY_FISHING_BOBBER_SPLASH, 1.15f, 0.65f);
                    playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.42f, 0.65f);
                }
            } else if (biteState == 1) {
                fakeBitesRemaining--;
                biteState = 0;
                biteTimer = 0.68f + rng.nextFloat() * 0.75f;
                rippleProgress = 0.0f;
            } else if (biteState == 2) {
                // Missed real bite window!
                if (start.loseFishOnStage1MissHighTier && start.tier >= 4) {
                    triggerStage1Fail("HỤT CẮN CÂU! Cá T" + start.tier + " đã lặn mất!",
                        "Chậm nhịp cắn câu — cá đã thoát!");
                } else {
                    realBiteMisses++;
                    if (realBiteMisses >= 3) {
                        triggerStage1Fail("CÁ ĐÃ THOÁT! Chậm nhịp quá nhiều.",
                            "Chậm nhịp cắn câu — cá đã thoát!");
                    } else {
                        hookPenalty = Math.min(30.0, hookPenalty + 8.0);
                        biteState = 0;
                        biteTimer = 0.80f + rng.nextFloat() * 0.55f;
                        biteBanner = "CHẬM NHỊP! (-8đ) · Chờ cú cắn mới...";
                        biteBannerColor = COL_RED;
                        biteBannerTimer = 1.15f;
                        triggerShake(0.18f, 3.0f);
                        playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.75f, 0.55f);
                    }
                }
            }
        }
    }

    private void handleBiteWaitStrike() {
        if (biteState == 2) {
            // Perfect reaction to real bite -> advance to HOOK bar!
            phase = Phase.HOOK;
            hookPos = 0.05f + rng.nextFloat() * 0.15f;
            hookDir = 1.0f;
            triggerFlash(COL_GREEN, 0.16f);
            spawnBurst(156, 114, 12, COL_BRIGHT, 52.0f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.40f, 0.7f);
        } else if (biteState == 1) {
            // Fell for fake bite!
            if (start.loseFishOnStage1MissHighTier && start.tier >= 4) {
                triggerStage1Fail("BẪY MỒI GIẢ! Cá T" + start.tier + " đã thoát!",
                    "Giật nhầm mồi giả — cá đã thoát!");
            } else {
                fakeBitesRemaining = Math.max(0, fakeBitesRemaining - 1);
                hookPenalty = Math.min(30.0, hookPenalty + 10.0);
                biteState = 0;
                biteTimer = 0.80f + rng.nextFloat() * 0.65f;
                biteBanner = "✖ BẪY MỒI GIẢ! (-10đ) · Đợi dấu [!] vàng!";
                biteBannerColor = COL_RED;
                biteBannerTimer = 1.25f;
                triggerFlash(COL_RED, 0.20f);
                triggerShake(0.22f, 3.8f);
                playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.72f, 0.65f);
            }
        } else {
            // Struck too early during calm wait
            earlyWaitMistakes++;
            if (start.loseFishOnStage1MissHighTier && start.tier >= 4 && earlyWaitMistakes >= 2) {
                triggerStage1Fail("GIẬT QUÁ VỘI! Cá T" + start.tier + " hoảng sợ bỏ chạy!",
                    "Giật quá vội khi chưa cắn câu — cá đã thoát!");
            } else {
                hookPenalty = Math.min(30.0, hookPenalty + 8.0);
                biteTimer = Math.max(0.60f, biteTimer + 0.45f);
                biteBanner = "VỘI QUÁ! (-8đ) · Đợi [!] vàng mới giật!";
                biteBannerColor = COL_AMBER;
                biteBannerTimer = 1.1f;
                triggerShake(0.14f, 2.5f);
                playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.88f, 0.45f);
            }
        }
    }

    private void triggerStage1Fail(String banner, String serverReason) {
        hookBanner = banner;
        hookBannerColor = COL_RED;
        failAfterFlash = true;
        failReasonAfterFlash = serverReason;
        hookFlashTimer = 0.80f;
        phase = Phase.HOOK_FLASH;
        triggerFlash(COL_RED, 0.35f);
        triggerShake(0.30f, 4.5f);
        playSound(SoundEvents.ENTITY_ITEM_BREAK, 0.85f, 0.75f);
    }

    private void updateReel(float dt) {
        totalReelTime += dt;
        timeLeft -= dt;
        if (timeLeft <= 0.0f) {
            timeLeft = 0.0f;
            submitToServer(true, "Hết thời gian kéo cá — dây cước đã đứt!");
            return;
        }

        if (brakeTimer > 0.0f) brakeTimer = Math.max(0.0f, brakeTimer - dt);
        if (parryCooldown > 0.0f) parryCooldown = Math.max(0.0f, parryCooldown - dt);

        // Surge Telegraph -> Active Surge -> Calm cycle
        if (!surgeTelegraph && !surgeActive) {
            calmTimer -= dt;
            if (calmTimer <= 0.0f) {
                surgeTelegraph = true;
                surgeTelegraphTimer = 0.78f;
                surgeTelegraphWarned = false;
                parryLockedThisWave = false;
                playSound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 1.25f, 0.55f);
            }
        } else if (surgeTelegraph) {
            surgeTelegraphTimer -= dt;
            if (!surgeTelegraphWarned && surgeTelegraphTimer <= 0.45f) {
                surgeTelegraphWarned = true;
                playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.95f, 0.55f);
            }
            if (surgeTelegraphTimer <= 0.0f) {
                surgeTelegraph = false;
                surgeActive = true;
                surgeDuration = 2.0f + rng.nextFloat() * 1.25f + start.tier * 0.18f;
                surgeTimer = surgeDuration;
                surgeElapsed = 0.0f;
                parryWindowTimer = Math.max(0.46f, 0.68f - start.tier * 0.04f);
                midSurgeFlipped = false;
                currentDir = rng.nextBoolean() ? 1.0f : -1.0f;
                currentFlipTimer = 1.20f;
                controlsReversed = (start.bossMechanic == BossMechanic.REVERSE_CONTROLS);

                triggerShake(0.20f, 3.2f);
                triggerFlash(controlsReversed ? COL_VIOLET : COL_RED, 0.20f);
                if (controlsReversed) {
                    showFloatPopup("⚡ BÃO SÉT! ĐẢO CHIỀU!", COL_VIOLET, 0.0f);
                    playSound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.35f, 0.35f);
                } else {
                    playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.68f, 0.65f);
                }
            }
        } else {
            // surgeActive
            surgeTimer -= dt;
            surgeElapsed += dt;
            if (parryWindowTimer > 0.0f) {
                parryWindowTimer = Math.max(0.0f, parryWindowTimer - dt);
            }

            // Boss: SHRINK_BAR water current alternating push
            if (start.bossMechanic == BossMechanic.SHRINK_BAR) {
                currentFlipTimer -= dt;
                if (currentFlipTimer <= 0.0f) {
                    currentDir = -currentDir;
                    currentFlipTimer = 1.15f + rng.nextFloat() * 0.35f;
                    playSound(SoundEvents.ENTITY_FISHING_BOBBER_SPLASH, 0.90f, 0.35f);
                }
            }

            // Boss: REVERSE_CONTROLS mid-surge re-flip!
            if (start.bossMechanic == BossMechanic.REVERSE_CONTROLS && !midSurgeFlipped && surgeElapsed >= surgeDuration * 0.52f) {
                midSurgeFlipped = true;
                controlsReversed = !controlsReversed;
                triggerFlash(controlsReversed ? COL_VIOLET : COL_CYAN, 0.26f);
                triggerShake(0.22f, 3.6f);
                showFloatPopup(controlsReversed ? "⚡ LẬT LẠI: ĐẢO CHIỀU!" : "⚡ LẬT LẠI: BÌNH THƯỜNG!",
                    controlsReversed ? COL_VIOLET : COL_BRIGHT, 0.0f);
                playSound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.65f, 0.38f);
            }

            if (surgeTimer <= 0.0f) {
                surgeActive = false;
                controlsReversed = false;
                parryWindowTimer = 0.0f;
                calmTimer = Math.max(2.1f, 4.6f - start.tier * 0.42f) + rng.nextFloat() * 1.1f;
            }
        }

        // Boss: FREEZE_BAR (4 taps normal, 5 taps during Surge)
        if (start.bossMechanic == BossMechanic.FREEZE_BAR && !frozen) {
            freezeCooldown -= dt;
            if (freezeCooldown <= 0.0f) {
                frozen = true;
                freezeTapsMax = surgeActive ? 5 : 4;
                freezeTapsLeft = freezeTapsMax;
                freezeCooldown = 5.2f + rng.nextFloat() * 2.2f;
                triggerFlash(COL_ICE, 0.22f);
                triggerShake(0.18f, 3.0f);
                showFloatPopup("❄ ĐÓNG BĂNG ×" + freezeTapsLeft + "!", COL_ICE, 0.0f);
                playSound(SoundEvents.BLOCK_GLASS_BREAK, 1.15f, 0.48f);
            }
        }

        // Boss: SHRINK_BAR (shrink to 55% height during Surge)
        float targetH = start.barHeight;
        if (start.bossMechanic == BossMechanic.SHRINK_BAR && surgeActive) {
            targetH = Math.max(0.08f, start.barHeight * 0.55f);
        } else if (brakeTimer > 0.0f) {
            targetH = Math.min(0.42f, start.barHeight * 1.26f);
        }
        currentBarH += (targetH - currentBarH) * Math.min(1.0f, dt * 8.5f);

        // Boss: ABYSSAL_DARKNESS + Sonar sweep
        if (start.bossMechanic == BossMechanic.ABYSSAL_DARKNESS) {
            float targetDark = surgeActive ? 0.93f : 0.62f;
            darknessAlpha += (targetDark - darknessAlpha) * Math.min(1.0f, dt * 3.8f);
            sonarPos += dt / 2.15f;
            if (sonarPos >= 1.0f) {
                sonarPos -= 1.0f;
            }
            if (Math.abs(sonarPos - fishY) < 0.07f && sonarPingAlpha < 0.45f) {
                sonarPingAlpha = 1.0f;
                playSound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.50f, 0.24f);
            }
            if (sonarPingAlpha > 0.0f) {
                sonarPingAlpha = Math.max(0.0f, sonarPingAlpha - dt * 1.05f);
            }
        }

        // Boss: DECOY_CLONES rhythmic glint
        if (start.bossMechanic == BossMechanic.DECOY_CLONES) {
            glintPeriod = surgeActive ? 1.35f : 1.75f;
            glintCooldown -= dt;
            if (glintCooldown <= 0.0f) {
                glintCooldown = glintPeriod;
                glintActiveTimer = 0.42f;
                playSound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.70f, 0.22f);
            }
            if (glintActiveTimer > 0.0f) {
                glintActiveTimer = Math.max(0.0f, glintActiveTimer - dt);
            }
            decoy1Y = 0.50f + 0.39f * (float) Math.sin(totalReelTime * 2.05f + 1.1f);
            decoy2Y = 0.50f + 0.41f * (float) Math.cos(totalReelTime * 1.65f + 2.4f);
            decoy3Y = 0.50f + 0.36f * (float) Math.sin(totalReelTime * 1.42f + 4.1f);
        }

        // Update 6 Fish Movement AIs
        updateFishAI(dt);

        // Update trailing ghost points
        trailTimer -= dt;
        if (trailTimer <= 0.0f) {
            trailTimer = 0.045f;
            trailY[3] = trailY[2];
            trailY[2] = trailY[1];
            trailY[1] = trailY[0];
            trailY[0] = fishY;
        }

        // Catch bar physics
        if (!frozen) {
            boolean pushUp = controlsReversed ? !holdActive : holdActive;
            float accel = pushUp ? 2.50f : -2.18f;
            barVel += accel * dt;

            // SHRINK_BAR water current push force during Surge
            if (start.bossMechanic == BossMechanic.SHRINK_BAR && surgeActive) {
                barVel += currentDir * 1.22f * dt;
            }

            barVel = Math.max(-1.42f, Math.min(1.42f, barVel));
            barY += barVel * dt;
            if (barY < 0.0f) {
                barY = 0.0f;
                barVel = Math.max(0.0f, -barVel * 0.24f);
            }
            if (barY + currentBarH > 1.0f) {
                barY = 1.0f - currentBarH;
                barVel = Math.min(0.0f, -barVel * 0.24f);
            }
        } else {
            barVel = 0.0f;
        }

        // Golden Core + Combo evaluation
        float coreHalf = Math.max(0.024f, currentBarH * 0.19f);
        float barCenter = barY + currentBarH * 0.5f;
        fishInBar = fishY >= barY - 0.022f && fishY <= barY + currentBarH + 0.022f;
        fishInCore = fishInBar && Math.abs(fishY - barCenter) <= coreHalf;

        if (fishInBar) {
            insideTime += dt;
            float baseGain = (16.2f - start.tier * 1.25f) * (brakeTimer > 0.0f ? 1.22f : 1.0f);
            float gainMult = 1.0f;
            float coolMult = 1.0f;

            if (fishInCore) {
                coreHoldTime += dt;
                coreAccum += dt;
                comboGrace = 0.70f;
                if (coreAccum >= 0.65f) {
                    coreAccum = 0.0f;
                    if (combo < MAX_COMBO) {
                        combo++;
                        comboPeak = Math.max(comboPeak, combo);
                        playSound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.10f + combo * 0.07f, 0.30f);
                        int pyCol = 194 - Math.round(fishY * 156.0f);
                        spawnBurst(54, pyCol, 5, COL_GOLD, 34.0f);
                    }
                }
                gainMult = 1.24f + Math.min(6, combo) * 0.06f;
                coolMult = 1.42f;
            } else {
                coreAccum = Math.max(0.0f, coreAccum - dt * 0.45f);
                if (combo > 0) {
                    comboGrace -= dt * 0.75f;
                    if (comboGrace <= 0.0f) {
                        combo = Math.max(0, combo - 1);
                        comboGrace = combo > 0 ? 0.50f : 0.0f;
                    }
                }
            }

            reelProgress = Math.min(100.0f, reelProgress + baseGain * gainMult * dt);
            tension = Math.max(0.0f, tension - (surgeActive ? 3.6f : 9.2f) * coolMult * dt);
        } else {
            coreAccum = 0.0f;
            if (combo > 0) {
                comboGrace -= dt * 2.1f;
                if (comboGrace <= 0.0f) {
                    combo = 0;
                    comboGrace = 0.0f;
                }
            }
            float loss = (8.8f + start.tier * 1.55f) * (surgeActive ? 1.32f : 1.0f);
            reelProgress = Math.max(0.0f, reelProgress - loss * dt);
            tension = Math.min(100.0f, tension + (10.2f + start.tier * 2.15f) * (surgeActive ? 1.42f : 1.0f) * dt);
        }

        if (tension >= 100.0f) {
            reelScore = Math.min(100.0, (insideTime / Math.max(0.5, totalReelTime)) * 100.0);
            submitToServer(true, "Căng dây vượt ngưỡng 100% — cước bị đứt!");
            return;
        }

        if (reelProgress >= 100.0f) {
            double ratio = insideTime / Math.max(0.5, totalReelTime);
            double timeBonus = Math.max(0.0, (timeLeft / Math.max(1.0, start.maxTimeSec)) * 10.0);
            double coreBonus = Math.min(8.0, (coreHoldTime / Math.max(0.5, insideTime)) * 8.0);
            double parryBonus = Math.min(8.0, parrySuccessCount * 4.0);
            reelScore = Math.max(0.0, Math.min(100.0, ratio * 92.0 + timeBonus + coreBonus + parryBonus));

            if (start.hasLandStep) {
                enterLandStage();
            } else {
                submitToServer(false, "");
            }
        }
    }

    private void updateFishAI(float dt) {
        float speedScale = (0.30f + start.tier * 0.13f)
            * (surgeActive ? 1.48f : 1.0f)
            * (brakeTimer > 0.0f ? 0.44f : 1.0f);

        float pullFactor = 6.5f;
        float damping = 4.2f;
        float gravityBias = 0.0f;

        aiCycleTimer += dt;
        fishRetargetTimer -= dt;

        switch (behavior) {
            case MIXED -> {
                if (fishRetargetTimer <= 0.0f) {
                    float range = surgeActive ? 0.88f : 0.72f;
                    fishTargetY = clamp(0.5f + (rng.nextFloat() - 0.5f) * range, 0.05f, 0.95f);
                    fishRetargetTimer = (surgeActive ? 0.36f : 0.85f) + rng.nextFloat() * Math.max(0.35f, 1.15f - start.tier * 0.11f);
                }
            }
            case DART -> {
                if (aiPauseTimer > 0.0f) {
                    aiPauseTimer -= dt;
                    fishVel *= Math.max(0.0f, 1.0f - dt * 9.0f);
                    aiTelegraph = aiPauseTimer < 0.22f;
                    if (aiPauseTimer <= 0.0f) {
                        aiTelegraph = false;
                        float side = fishY > 0.5f ? -1.0f : 1.0f;
                        if (rng.nextFloat() < 0.30f) side = -side;
                        fishTargetY = clamp(fishY + side * (0.34f + rng.nextFloat() * 0.36f), 0.06f, 0.94f);
                        fishRetargetTimer = 0.52f + rng.nextFloat() * 0.30f;
                    }
                } else {
                    pullFactor = 11.2f;
                    damping = 3.2f;
                    if (fishRetargetTimer <= 0.0f || Math.abs(fishTargetY - fishY) < 0.05f) {
                        aiPauseTimer = (surgeActive ? 0.32f : 0.65f) + rng.nextFloat() * 0.40f;
                    }
                }
            }
            case SINKER -> {
                gravityBias = -0.35f * speedScale;
                if (fishRetargetTimer <= 0.0f) {
                    boolean breach = rng.nextFloat() < (surgeActive ? 0.42f : 0.26f);
                    fishTargetY = breach
                        ? (0.64f + rng.nextFloat() * 0.28f)
                        : (0.06f + rng.nextFloat() * 0.34f);
                    fishRetargetTimer = breach
                        ? (0.45f + rng.nextFloat() * 0.30f)
                        : (0.85f + rng.nextFloat() * 0.70f);
                }
                pullFactor = 7.4f;
            }
            case FLOATER -> {
                gravityBias = 0.35f * speedScale;
                if (fishRetargetTimer <= 0.0f) {
                    boolean dive = rng.nextFloat() < (surgeActive ? 0.42f : 0.26f);
                    fishTargetY = dive
                        ? (0.08f + rng.nextFloat() * 0.28f)
                        : (0.62f + rng.nextFloat() * 0.32f);
                    fishRetargetTimer = dive
                        ? (0.45f + rng.nextFloat() * 0.30f)
                        : (0.85f + rng.nextFloat() * 0.70f);
                }
                pullFactor = 7.4f;
            }
            case BURST -> {
                if (aiBurstLeft > 0) {
                    pullFactor = 10.5f;
                    damping = 3.4f;
                    if (fishRetargetTimer <= 0.0f) {
                        aiBurstLeft--;
                        fishTargetY = clamp(0.10f + rng.nextFloat() * 0.80f, 0.06f, 0.94f);
                        fishRetargetTimer = 0.24f + rng.nextFloat() * 0.14f;
                    }
                } else {
                    speedScale *= 0.62f;
                    if (fishRetargetTimer <= 0.0f) {
                        if (aiCycleTimer > (surgeActive ? 1.1f : 1.75f)) {
                            aiCycleTimer = 0.0f;
                            aiBurstLeft = surgeActive ? 3 : 2;
                            fishTargetY = clamp(0.08f + rng.nextFloat() * 0.84f, 0.06f, 0.94f);
                            fishRetargetTimer = 0.26f;
                        } else {
                            fishTargetY = clamp(fishY + (rng.nextFloat() - 0.5f) * 0.30f, 0.10f, 0.90f);
                            fishRetargetTimer = 0.55f + rng.nextFloat() * 0.40f;
                        }
                    }
                }
            }
            case CHAOS -> {
                pullFactor = surgeActive ? 11.4f : 8.6f;
                damping = 3.5f;
                if (fishRetargetTimer <= 0.0f) {
                    fishTargetY = clamp(0.06f + rng.nextFloat() * 0.88f, 0.05f, 0.95f);
                    fishRetargetTimer = (surgeActive ? 0.36f : 0.62f) + rng.nextFloat() * 0.45f;
                    aiFakeFlipDone = false;
                } else if (!aiFakeFlipDone && fishRetargetTimer < 0.25f && rng.nextFloat() < 0.55f) {
                    // Sudden feint reversal!
                    aiFakeFlipDone = true;
                    float opp = fishTargetY > fishY ? -1.0f : 1.0f;
                    fishTargetY = clamp(fishY + opp * (0.28f + rng.nextFloat() * 0.32f), 0.05f, 0.95f);
                }
            }
        }

        if (aiPauseTimer <= 0.0f || behavior != FishBehavior.DART) {
            float diff = fishTargetY - fishY;
            fishVel += (Math.signum(diff) * Math.min(Math.abs(diff) * pullFactor, 2.8f) * speedScale * 3.8f + gravityBias) * dt;
            fishVel *= Math.max(0.0f, 1.0f - dt * damping);
            fishY += fishVel * dt;
        } else {
            // Subtle vibration telegraph during DART pause
            if (aiTelegraph) {
                fishY = clamp(fishY + (rng.nextFloat() - 0.5f) * 0.008f, 0.04f, 0.96f);
            }
        }

        if (fishY < 0.04f) { fishY = 0.04f; fishVel = Math.abs(fishVel) * 0.45f; }
        if (fishY > 0.96f) { fishY = 0.96f; fishVel = -Math.abs(fishVel) * 0.45f; }
    }

    private void enterLandStage() {
        phase = Phase.LAND;
        landRoundsDone = 0;
        landScoreSum = 0.0;
        for (int i = 0; i < landRoundMarks.length; i++) landRoundMarks[i] = 0;
        setupNextLandRing();
        triggerFlash(COL_GOLD, 0.25f);
        playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.35f, 0.72f);
    }

    private void setupNextLandRing() {
        lockRadius = 48.0f;
        targetRadius = 19.0f + rng.nextFloat() * 10.0f;
        zoneHalfPx = Math.max(4.5f, 8.8f - start.tier * 0.65f - landRoundsDone * 0.35f);
        coreHalfPx = Math.max(2.0f, zoneHalfPx * 0.44f);
    }

    private void updateLand(float dt) {
        if (landFeedbackTimer > 0.0f) {
            landFeedbackTimer = Math.max(0.0f, landFeedbackTimer - dt);
        }
        if (landShockAlpha > 0.0f) {
            landShockRadius += 58.0f * dt;
            landShockAlpha = Math.max(0.0f, landShockAlpha - dt * 2.5f);
        }
        if (landDelayTimer > 0.0f) {
            landDelayTimer -= dt;
            if (landDelayTimer <= 0.0f) {
                if (landRoundsDone >= start.landRounds) {
                    landScore = landScoreSum / start.landRounds;
                    submitToServer(false, "");
                } else {
                    setupNextLandRing();
                }
            }
            return;
        }

        float shrinkSpeed = 24.0f + start.tier * 4.8f + landRoundsDone * 3.8f;
        lockRadius -= shrinkSpeed * dt;
        if (lockRadius <= 4.0f) {
            // Auto-miss on timeout
            recordLandScore(15.0, 1, "✖ QUÁ CHẬM! (15)", COL_RED);
        }
    }

    private void triggerHookStrike() {
        float dist = Math.abs(hookPos - sweetCenter);
        double raw;
        if (dist <= sweetHalfWidth * 0.50f) {
            raw = 100.0;
            hookBanner = "★ GIẬT HOÀN HẢO!";
            hookBannerColor = COL_GOLD;
            triggerFlash(COL_GOLD, 0.22f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.55f, 0.8f);
        } else if (dist <= sweetHalfWidth * 1.15f) {
            raw = 82.0 + (1.0 - dist / (sweetHalfWidth * 1.15f)) * 16.0;
            hookBanner = "✦ GIẬT CHUẨN!";
            hookBannerColor = COL_GREEN;
            triggerFlash(COL_GREEN, 0.16f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.25f, 0.7f);
        } else {
            raw = Math.max(20.0, 68.0 - dist * 88.0);
            hookBanner = "HƠI LỆCH";
            hookBannerColor = COL_RED;
            triggerShake(0.18f, 3.0f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.85f, 0.65f);
        }

        hookScore = Math.max(10.0, raw - hookPenalty);
        hookBanner += " (" + (int) hookScore + (hookPenalty > 0 ? ", phạt -" + (int) hookPenalty : "") + ")";

        if (start.loseFishOnStage1MissHighTier && start.tier >= 4 && hookScore < start.minStageScore) {
            triggerStage1Fail("HỤT NHỊP GĐ1 (" + (int) hookScore + "/" + start.minStageScore + ")! Cá đã thoát!",
                "Hụt nhịp giật cần GĐ1 — cá đã thoát!");
            return;
        }

        failAfterFlash = false;
        hookFlashTimer = 0.56f;
        phase = Phase.HOOK_FLASH;
    }

    private void triggerLandStrike() {
        if (landDelayTimer > 0.0f) return;
        float dist = Math.abs(lockRadius - targetRadius);
        if (dist <= coreHalfPx + 1.0f) {
            recordLandScore(100.0, 3, "★ KHÓA TÂM HOÀN HẢO! (100)", COL_GOLD);
        } else if (dist <= zoneHalfPx + 1.5f) {
            double pts = 78.0 + (1.0 - dist / (zoneHalfPx + 1.5f)) * 18.0;
            recordLandScore(pts, 2, "✦ KHÓA CHUẨN! (" + (int) pts + ")", COL_GREEN);
        } else {
            double pts = Math.max(15.0, 62.0 - dist * 2.1);
            recordLandScore(pts, 1, "✖ LỆCH TÂM (" + (int) pts + ")", COL_RED);
        }
    }

    private void recordLandScore(double pts, int mark, String msg, int color) {
        landScoreSum += pts;
        if (landRoundsDone < landRoundMarks.length) {
            landRoundMarks[landRoundsDone] = mark;
        }
        landRoundsDone++;
        landFeedback = msg;
        landFeedbackColor = color;
        landFeedbackTimer = 0.55f;
        landDelayTimer = 0.34f;
        landShockRadius = Math.max(8.0f, lockRadius);
        landShockAlpha = 0.95f;
        landShockColor = color;

        if (mark == 3) {
            triggerFlash(COL_GOLD, 0.22f);
            spawnBurst(156, 114, 14, COL_GOLD, 56.0f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.62f, 0.78f);
        } else if (mark == 2) {
            triggerFlash(COL_GREEN, 0.14f);
            spawnBurst(156, 114, 8, COL_GREEN, 40.0f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.28f, 0.65f);
        } else {
            triggerShake(0.20f, 3.4f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.78f, 0.65f);
        }
    }

    private void useSlack() {
        if (phase != Phase.REEL || slackLeft <= 0) return;
        slackLeft--;
        tension = Math.max(0.0f, tension - 36.0f);
        showFloatPopup("↷ XẢ CƯỚC (-36 CĂNG)", COL_CYAN, 0.0f);
        spawnBurst(54, 194 - Math.round(barY * 156.0f), 8, COL_CYAN, 36.0f);
        playSound(SoundEvents.ENTITY_FISHING_BOBBER_RETRIEVE, 1.3f, 0.7f);
    }

    private void handleParryOrBrake() {
        if (phase != Phase.REEL) return;

        boolean inParryWindow = (surgeTelegraph && surgeTelegraphTimer <= 0.48f)
            || (surgeActive && parryWindowTimer > 0.0f);

        if (inParryWindow && !parryLockedThisWave && parryCooldown <= 0.0f) {
            // ★ RED SURGE PARRY! ★
            surgeTelegraph = false;
            surgeActive = false;
            parryWindowTimer = 0.0f;
            controlsReversed = false;
            calmTimer = Math.max(2.6f, 4.8f - start.tier * 0.35f) + rng.nextFloat() * 0.8f;
            brakeTimer = 1.65f;
            tension = Math.max(0.0f, tension - 26.0f);
            reelProgress = Math.min(100.0f, reelProgress + 8.0f);
            parrySuccessCount++;
            parryCooldown = 1.4f;
            combo = Math.min(MAX_COMBO, combo + 1);
            comboPeak = Math.max(comboPeak, combo);
            comboGrace = 1.4f;

            triggerFlash(COL_GOLD, 0.28f);
            triggerShake(0.20f, 3.8f);
            spawnBurst(54, 194 - Math.round(fishY * 156.0f), 16, COL_GOLD, 64.0f);
            showFloatPopup("★ PARRY! +8% · -26 CĂNG", COL_GOLD, 0.0f);
            playSound(SoundEvents.ITEM_SHIELD_BLOCK, 1.25f, 0.78f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.68f, 0.65f);
            return;
        }

        if (surgeTelegraph && surgeTelegraphTimer > 0.48f) {
            parryLockedThisWave = true;
            showFloatPopup("SỚM QUÁ! Khóa Parry đợt này", COL_RED, 0.0f);
            triggerShake(0.12f, 2.2f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.78f, 0.55f);
            return;
        }

        if (brakeLeft > 0) {
            brakeLeft--;
            brakeTimer = 2.0f;
            showFloatPopup("✦ PHANH CƯỚC (2.0s)", COL_GOLD, 0.0f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.12f, 0.62f);
        } else {
            showFloatPopup("Hết lượt phanh!", COL_MUTED, 0.0f);
            playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.70f, 0.45f);
        }
    }

    private void handleFreezeTap() {
        freezeTapsLeft--;
        triggerShake(0.08f, 1.8f);
        float pitch = 1.25f + (freezeTapsMax - freezeTapsLeft) * 0.14f;
        playSound(SoundEvents.BLOCK_GLASS_BREAK, pitch, 0.40f);
        int barCenterPx = 194 - Math.round((barY + currentBarH * 0.5f) * 156.0f);
        spawnBurst(54, barCenterPx, 6, COL_ICE, 38.0f);
        if (freezeTapsLeft <= 0) {
            frozen = false;
            spawnBurst(54, barCenterPx, 14, COL_ICE, 60.0f);
            showFloatPopup("❄ VỠ BĂNG!", COL_ICE, 0.0f);
            triggerFlash(COL_ICE, 0.16f);
        }
    }

    private void submitToServer(boolean snapped, String reason) {
        if (submitted) return;
        submitted = true;
        holdActive = false;
        phase = Phase.WAITING;
        ClientPlayNetworking.send(
            FishingPackets.SUBMIT_RESULT,
            FishingPackets.buildSubmitResult(start.sessionId, hookScore, reelScore, landScore, snapped, reason)
        );
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (phase == Phase.RESULT) {
            if (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_ENTER) {
                close();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_W) {
            boolean freshPress = !spaceHeld;
            spaceHeld = true;
            holdActive = spaceHeld || mouseHeld;
            if (freshPress) {
                handleActionPress();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_Q) {
            boolean fresh = !qHeld;
            qHeld = true;
            if (fresh) useSlack();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_E) {
            boolean fresh = !eHeld;
            eHeld = true;
            if (fresh) handleParryOrBrake();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_W) {
            spaceHeld = false;
            holdActive = spaceHeld || mouseHeld;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_Q) {
            qHeld = false;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_E) {
            eHeld = false;
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        if (phase == Phase.RESULT) {
            close();
            return true;
        }
        mouseHeld = true;
        holdActive = spaceHeld || mouseHeld;
        handleActionPress();
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            mouseHeld = false;
            holdActive = spaceHeld || mouseHeld;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void handleActionPress() {
        switch (phase) {
            case BITE_WAIT -> handleBiteWaitStrike();
            case HOOK -> triggerHookStrike();
            case REEL -> {
                if (frozen) handleFreezeTap();
            }
            case LAND -> triggerLandStrike();
            default -> {}
        }
    }

    // =========================================================================
    // RENDERING HELPERS
    // =========================================================================

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int withAlpha(int rgb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0x00FFFFFF);
    }

    private void drawRectBorder(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + 1, color);
        ctx.fill(x, y + h - 1, x + w, y + h, color);
        ctx.fill(x, y, x + 1, y + h, color);
        ctx.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void drawScaledCenteredText(DrawContext ctx, String text, int cx, int y, int maxW, int color) {
        if (text == null || text.isEmpty()) return;
        int w = this.textRenderer.getWidth(text);
        if (w <= maxW || w == 0) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, text, cx, y, color);
            return;
        }
        float scale = Math.max(0.60f, (float) maxW / (float) w);
        ctx.getMatrices().push();
        ctx.getMatrices().translate((float) cx, (float) (y + 4), 0.0f);
        ctx.getMatrices().scale(scale, scale, 1.0f);
        ctx.drawCenteredTextWithShadow(this.textRenderer, text, 0, -4, color);
        ctx.getMatrices().pop();
    }

    private void drawScaledText(DrawContext ctx, String text, int x, int y, int maxW, int color, boolean shadow) {
        if (text == null || text.isEmpty()) return;
        int w = this.textRenderer.getWidth(text);
        if (w <= maxW || w == 0) {
            ctx.drawText(this.textRenderer, text, x, y, color, shadow);
            return;
        }
        float scale = Math.max(0.62f, (float) maxW / (float) w);
        ctx.getMatrices().push();
        ctx.getMatrices().translate((float) x, (float) y, 0.0f);
        ctx.getMatrices().scale(scale, scale, 1.0f);
        ctx.drawText(this.textRenderer, text, 0, 0, color, shadow);
        ctx.getMatrices().pop();
    }

    private void drawRingBand(DrawContext ctx, int cx, int cy, float innerR, float outerR, int color) {
        int iR = Math.max(0, (int) Math.floor(innerR));
        int oR = Math.min(60, (int) Math.ceil(outerR));
        float iR2 = innerR * innerR;
        float oR2 = outerR * outerR;
        for (int dy = -oR; dy <= oR; dy++) {
            float dy2 = dy * dy;
            if (dy2 > oR2) continue;
            int outX = (int) Math.round(Math.sqrt(oR2 - dy2));
            if (dy2 >= iR2 || iR <= 0) {
                ctx.fill(cx - outX, cy + dy, cx + outX + 1, cy + dy + 1, color);
            } else {
                int inX = (int) Math.floor(Math.sqrt(iR2 - dy2));
                if (outX >= inX) {
                    ctx.fill(cx - outX, cy + dy, cx - inX, cy + dy + 1, color);
                    ctx.fill(cx + inX + 1, cy + dy, cx + outX + 1, cy + dy + 1, color);
                }
            }
        }
    }

    private void drawPixelFish(DrawContext ctx, int cx, int cy, int bodyColor, int finColor, int eyeColor, boolean glowBorder) {
        if (glowBorder) {
            drawRectBorder(ctx, cx - 10, cy - 6, 20, 12, COL_GOLD);
        }
        // Tail fin (left)
        ctx.fill(cx - 8, cy - 3, cx - 5, cy + 3, finColor);
        ctx.fill(cx - 9, cy - 4, cx - 7, cy - 2, finColor);
        ctx.fill(cx - 9, cy + 2, cx - 7, cy + 4, finColor);
        // Body
        ctx.fill(cx - 5, cy - 3, cx + 6, cy + 3, bodyColor);
        ctx.fill(cx - 3, cy - 4, cx + 4, cy + 4, bodyColor);
        // Dorsal & ventral fins
        ctx.fill(cx - 2, cy - 5, cx + 2, cy - 4, finColor);
        ctx.fill(cx - 1, cy + 4, cx + 2, cy + 5, finColor);
        // Nose & eye
        ctx.fill(cx + 6, cy - 2, cx + 8, cy + 2, bodyColor);
        ctx.fill(cx + 3, cy - 2, cx + 5, cy, eyeColor);
    }

    // =========================================================================
    // MAIN RENDER
    // =========================================================================

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (!closingAfterResult) {
            long now = System.nanoTime();
            float dt = (now - lastTickNanos) / 1_000_000_000.0f;
            lastTickNanos = now;
            updateSim(dt);
        }

        // Translucent dark SMP backdrop
        ctx.fill(0, 0, this.width, this.height, 0xAC05080F);

        int pw = 312;
        int ph = (phase == Phase.RESULT) ? 216 : 240;
        int px = (this.width - pw) / 2;
        int py = (this.height - ph) / 2;

        float ox = 0.0f;
        float oy = 0.0f;
        if (shakeTimer > 0.0f && shakeMag > 0.0f) {
            float decay = shakeTimer * 4.0f;
            ox = (rng.nextFloat() - 0.5f) * 2.0f * Math.min(shakeMag, shakeMag * decay);
            oy = (rng.nextFloat() - 0.5f) * 2.0f * Math.min(shakeMag, shakeMag * decay);
        }

        ctx.getMatrices().push();
        ctx.getMatrices().translate(ox, oy, 0.0f);

        // Panel shell
        ctx.fill(px, py, px + pw, py + ph, COL_BG);
        int outerBorder = tierBorder;
        if (phase == Phase.REEL && surgeActive) {
            outerBorder = (Math.sin(animTime * 18.0) > 0) ? COL_RED : COL_AMBER;
        } else if (phase == Phase.REEL && surgeTelegraph) {
            outerBorder = (Math.sin(animTime * 22.0) > 0) ? COL_GOLD : COL_RED;
        } else if (phase == Phase.BITE_WAIT && biteState == 2) {
            outerBorder = COL_GOLD;
        }
        drawRectBorder(ctx, px, py, pw, ph, outerBorder);
        drawRectBorder(ctx, px + 2, py + 2, pw - 4, ph - 4, COL_BORDER);

        // Header bar
        ctx.fill(px + 3, py + 3, px + pw - 3, py + 26, COL_PANEL);
        String tierStr = "T" + start.tier + " · " + FishSpecies.tierName(start.tier);
        int titleCol = start.tier == 5 ? COL_GOLD : (start.tier == 4 ? COL_RED : COL_BRIGHT);
        drawScaledCenteredText(ctx, start.shadowTitle + "  [" + tierStr + "]", px + pw / 2, py + 10, pw - 16, titleCol);

        switch (phase) {
            case BITE_WAIT -> renderBiteWaitStage(ctx, px, py, pw, ph);
            case HOOK, HOOK_FLASH -> renderHookStage(ctx, px, py, pw, ph);
            case REEL -> renderReelStage(ctx, px, py, pw, ph);
            case LAND -> renderLandStage(ctx, px, py, pw, ph);
            case WAITING -> drawScaledCenteredText(ctx, "Đang gửi kết quả lên máy chủ...", px + pw / 2, py + ph / 2, pw - 24, COL_CYAN);
            case RESULT -> renderResultCard(ctx, px, py, pw, ph);
        }

        // Particles (panel-local coordinates)
        for (int i = 0; i < MAX_PARTICLES; i++) {
            if (pLife[i] > 0.0f) {
                int alpha = Math.round(255.0f * (pLife[i] / pMaxLife[i]));
                int sx = px + Math.round(pX[i]);
                int sy = py + Math.round(pY[i]);
                ctx.fill(sx - 1, sy - 1, sx + 2, sy + 2, withAlpha(pCol[i], alpha));
            }
        }

        // Hit-flash overlay
        if (flashTimer > 0.0f) {
            int alpha = Math.round(70.0f * (flashTimer / flashDuration));
            ctx.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, withAlpha(flashColor, alpha));
        }

        ctx.getMatrices().pop();
    }

    private void renderBiteWaitStage(DrawContext ctx, int px, int py, int pw, int ph) {
        String totalStages = start.hasLandStep ? "3" : "2";
        drawScaledCenteredText(ctx, "GIAI ĐOẠN 1/" + totalStages + " — CANH CẮN CÂU!", px + pw / 2, py + 38, pw - 20, COL_CYAN);
        drawScaledCenteredText(ctx, "Bỏ qua mồi giả (...) · Chỉ nhấn [SPACE]/LMB khi thấy [!] VÀNG!", px + pw / 2, py + 52, pw - 18, COL_TEXT);

        // Pond radar box
        int cx = px + pw / 2;
        int cy = py + 118;
        int rw = 160;
        int rh = 82;
        ctx.fill(cx - rw / 2, cy - rh / 2, cx + rw / 2, cy + rh / 2, COL_PANEL_ALT);
        drawRectBorder(ctx, cx - rw / 2, cy - rh / 2, rw, rh, biteState == 2 ? COL_GOLD : (biteState == 1 ? COL_CYAN : COL_BORDER));

        // Concentric water ripple
        float rMax = biteState == 2 ? 38.0f : (biteState == 1 ? 26.0f : 18.0f);
        float rNow = 6.0f + rippleProgress * rMax;
        int ripAlpha = Math.round((1.0f - rippleProgress) * (biteState == 2 ? 230 : 140));
        int ripCol = biteState == 2 ? COL_GOLD : (biteState == 1 ? COL_CYAN : COL_BORDER);
        drawRingBand(ctx, cx, cy + 4, Math.max(2.0f, rNow - 2.0f), rNow, withAlpha(ripCol, ripAlpha));

        // Pixel-art bobber
        float bobOsc = (float) Math.sin(animTime * 4.5f) * 2.0f;
        int by = cy + Math.round(bobOsc + bobberDip);
        ctx.fill(cx - 4, by - 5, cx + 4, by + 1, COL_RED);
        ctx.fill(cx - 4, by + 1, cx + 4, by + 5, 0xFFEAF2FF);
        ctx.fill(cx - 1, by - 10, cx + 1, by - 5, 0xFFFFFFFF);
        drawRectBorder(ctx, cx - 5, by - 6, 10, 12, 0xFF0A0F18);

        // State signifier
        if (biteState == 2) {
            ctx.fill(cx - 18, by - 36, cx + 18, by - 15, withAlpha(COL_BG, 220));
            drawRectBorder(ctx, cx - 18, by - 36, 36, 21, COL_GOLD);
            ctx.drawCenteredTextWithShadow(this.textRenderer, "★ ! ★", cx, by - 30, COL_GOLD);
        } else if (biteState == 1) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, "nhấp...", cx, by - 22, COL_CYAN);
        } else {
            ctx.drawCenteredTextWithShadow(this.textRenderer, "Đang rình mồi...", cx, by - 22, COL_MUTED);
        }

        if (biteBannerTimer > 0.0f) {
            drawScaledCenteredText(ctx, biteBanner, cx, py + 172, pw - 20, biteBannerColor);
        } else if (start.loseFishOnStage1MissHighTier && start.tier >= 4) {
            drawScaledCenteredText(ctx, "⚠ T" + start.tier + ": Nhấn nhầm mồi giả hoặc hụt GĐ1 = Mất cá!", cx, py + 172, pw - 20, COL_RED);
        } else {
            drawScaledCenteredText(ctx, "Mồi giả còn rình: ~" + Math.max(0, fakeBitesRemaining) + " nhịp  |  Phạt hiện tại: -" + (int) hookPenalty + "đ",
                cx, py + 172, pw - 20, COL_MUTED);
        }
        drawScaledCenteredText(ctx, "[SPACE / LMB] Giật khi có [!] VÀNG   |   [ESC] Thu cần", cx, py + ph - 20, pw - 20, 0xFF607089);
    }

    private void renderHookStage(DrawContext ctx, int px, int py, int pw, int ph) {
        String totalStages = start.hasLandStep ? "3" : "2";
        drawScaledCenteredText(ctx, "GIAI ĐOẠN 1/" + totalStages + " — GIẬT CẦN!", px + pw / 2, py + 44, pw - 20, COL_GOLD);
        drawScaledCenteredText(ctx, "Nhấn [SPACE] hoặc Chuột trái khi vạch trúng vùng vàng", px + pw / 2, py + 60, pw - 20, COL_TEXT);

        int bx = px + 26;
        int by = py + 106;
        int bw = pw - 52;
        int bh = 26;

        ctx.fill(bx, by, bx + bw, by + bh, COL_PANEL);
        drawRectBorder(ctx, bx, by, bw, bh, COL_BORDER);

        int sx1 = bx + Math.round((sweetCenter - sweetHalfWidth) * bw);
        int sx2 = bx + Math.round((sweetCenter + sweetHalfWidth) * bw);
        ctx.fill(Math.max(bx + 1, sx1), by + 1, Math.min(bx + bw - 1, sx2), by + bh - 1, 0xFF1D6B4A);

        int gx1 = bx + Math.round((sweetCenter - sweetHalfWidth * 0.45f) * bw);
        int gx2 = bx + Math.round((sweetCenter + sweetHalfWidth * 0.45f) * bw);
        ctx.fill(Math.max(bx + 1, gx1), by + 1, Math.min(bx + bw - 1, gx2), by + bh - 1, COL_GOLD);

        int cx = bx + Math.round(hookPos * (bw - 4));
        ctx.fill(cx, by - 5, cx + 4, by + bh + 5, COL_BRIGHT);

        if (phase == Phase.HOOK_FLASH) {
            drawScaledCenteredText(ctx, hookBanner, px + pw / 2, py + 154, pw - 20, hookBannerColor);
        } else {
            String goal = "Mục tiêu điểm vòng: ≥ " + start.minStageScore
                + (hookPenalty > 0 ? "  |  Phạt phản xạ: -" + (int) hookPenalty + "đ" : "");
            drawScaledCenteredText(ctx, goal, px + pw / 2, py + 154, pw - 20, hookPenalty > 0 ? COL_AMBER : COL_MUTED);
            if (start.loseFishOnStage1MissHighTier && start.tier >= 4) {
                drawScaledCenteredText(ctx, "⚠ T" + start.tier + ": Điểm GĐ1 dưới " + start.minStageScore + " sẽ làm tuột cá!",
                    px + pw / 2, py + 170, pw - 20, COL_RED);
            }
        }
    }

    private void renderReelStage(DrawContext ctx, int px, int py, int pw, int ph) {
        int colX = px + 36;
        int colY = py + 38;
        int colW = 36;
        int colH = 156;

        // Column shell
        ctx.fill(colX, colY, colX + colW, colY + colH, COL_PANEL_ALT);
        int colBorder = surgeTelegraph ? COL_GOLD : (surgeActive ? COL_RED : (frozen ? COL_ICE : COL_CYAN));
        drawRectBorder(ctx, colX, colY, colW, colH, colBorder);

        // Water current chevrons for SHRINK_BAR during Surge
        if (start.bossMechanic == BossMechanic.SHRINK_BAR && surgeActive) {
            String arrow = currentDir > 0 ? "▲" : "▼";
            int shift = (int) ((animTime * 28.0f) % 18.0f) * (currentDir > 0 ? -1 : 1);
            for (int y = colY + 14; y < colY + colH - 12; y += 22) {
                int ay = y + shift;
                if (ay > colY + 2 && ay < colY + colH - 10) {
                    ctx.drawText(this.textRenderer, arrow, colX + 2, ay, withAlpha(COL_RED, 165), false);
                    ctx.drawText(this.textRenderer, arrow, colX + colW - 9, ay, withAlpha(COL_RED, 165), false);
                }
            }
        }

        // Catch bar with Lõi Vàng (Golden Core)
        int barPxH = Math.max(10, Math.round(currentBarH * colH));
        int barTop = colY + colH - Math.round((barY + currentBarH) * colH);
        int barBot = Math.min(colY + colH - 1, barTop + barPxH);
        int barColor = frozen ? COL_ICE
            : (controlsReversed ? COL_VIOLET
            : (brakeTimer > 0.0f ? COL_GOLD
            : (fishInCore ? COL_GOLD : COL_GREEN)));
        ctx.fill(colX + 3, barTop, colX + colW - 3, barBot, withAlpha(barColor, frozen ? 185 : 155));
        drawRectBorder(ctx, colX + 3, barTop, colW - 6, barBot - barTop, barColor);

        // Lõi Vàng inner zone
        int corePxH = Math.max(4, Math.round(barPxH * 0.38f));
        int coreTop = barTop + (barPxH - corePxH) / 2;
        ctx.fill(colX + 4, coreTop, colX + colW - 4, coreTop + corePxH,
            withAlpha(COL_GOLD, fishInCore ? 210 : 105));

        // Reverse control indicator arrows on bar
        if (controlsReversed && !frozen) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, "▼", colX + colW / 2, Math.max(colY + 2, barTop + 1), COL_VIOLET);
        }

        // Ice cracks overlay when frozen
        if (frozen) {
            int cracks = freezeTapsMax - freezeTapsLeft;
            for (int c = 0; c <= cracks; c++) {
                int cyCrack = barTop + Math.min(barBot - barTop - 1, (c + 1) * (barBot - barTop) / (freezeTapsMax + 1));
                ctx.fill(colX + 4, cyCrack, colX + colW - 4, cyCrack + 1, 0xFFFFFFFF);
            }
        }

        // Motion trail for fast AI dashes
        int baseFishCol = surgeActive ? COL_RED : (start.tier == 5 ? COL_GOLD : COL_BRIGHT);
        for (int i = trailY.length - 1; i >= 0; i--) {
            int ty = colY + colH - Math.round(trailY[i] * colH);
            int tAlpha = Math.max(0, 72 - i * 16);
            ctx.fill(colX + 12, ty - 2, colX + colW - 12, ty + 2, withAlpha(baseFishCol, tAlpha));
        }

        // Decoy clones (DECOY_CLONES upgraded: 3 clones + rhythmic glint pulse on real fish)
        int fy = colY + colH - Math.round(fishY * colH);
        if (start.bossMechanic == BossMechanic.DECOY_CLONES) {
            int dy1 = colY + colH - Math.round(decoy1Y * colH);
            int dy2 = colY + colH - Math.round(decoy2Y * colH);
            int dy3 = colY + colH - Math.round(decoy3Y * colH);
            drawPixelFish(ctx, colX + colW / 2, dy1, 0xFF3E6F92, 0xFF284B66, 0xFFC5D2E8, false);
            drawPixelFish(ctx, colX + colW / 2, dy2, 0xFF3E6F92, 0xFF284B66, 0xFFC5D2E8, false);
            drawPixelFish(ctx, colX + colW / 2, dy3, 0xFF3E6F92, 0xFF284B66, 0xFFC5D2E8, false);
        }

        // Real fish silhouette
        boolean glintNow = (start.bossMechanic == BossMechanic.DECOY_CLONES && glintActiveTimer > 0.0f);
        int realBody = glintNow ? COL_GOLD : (start.bossMechanic == BossMechanic.DECOY_CLONES ? 0xFF4580AA : baseFishCol);
        int realFin = glintNow ? 0xFFFFFFFF : (surgeActive ? COL_AMBER : COL_CYAN);
        drawPixelFish(ctx, colX + colW / 2, fy, realBody, realFin, 0xFF0A0F18, glintNow);

        if (glintNow) {
            float prog = 1.0f - (glintActiveTimer / 0.42f);
            drawRingBand(ctx, colX + colW / 2, fy, 6.0f + prog * 10.0f, 8.0f + prog * 10.0f,
                withAlpha(COL_GOLD, Math.round(230 * (1.0f - prog))));
        }

        // Boss: ABYSSAL_DARKNESS mask + Sonar scan wave + fish ping highlight
        if (darknessAlpha > 0.05f && start.bossMechanic == BossMechanic.ABYSSAL_DARKNESS) {
            int alpha = Math.min(238, Math.round(darknessAlpha * 255.0f));
            int maskCol = withAlpha(0x03060C, alpha);
            int sonarY = colY + colH - Math.round(sonarPos * colH);
            int bandHalf = 9;
            // Cover column outside sonar scan band & pinged fish window
            for (int row = colY + 1; row < colY + colH - 1; row += 2) {
                boolean inSonar = Math.abs(row - sonarY) <= bandHalf;
                boolean inPing = sonarPingAlpha > 0.10f && Math.abs(row - fy) <= 13;
                if (!inSonar && !inPing) {
                    ctx.fill(colX + 1, row, colX + colW - 1, Math.min(colY + colH - 1, row + 2), maskCol);
                }
            }
            // Sonar scan line
            ctx.fill(colX + 1, Math.max(colY + 1, sonarY - 1), colX + colW - 1, Math.min(colY + colH - 1, sonarY + 1), withAlpha(COL_BRIGHT, 190));
            // Keep player's own catch bar outline subtly visible inside darkness
            drawRectBorder(ctx, colX + 3, barTop, colW - 6, barBot - barTop, withAlpha(COL_GREEN, 165));
            if (sonarPingAlpha > 0.12f) {
                drawRingBand(ctx, colX + colW / 2, fy, 7.0f, 9.0f, withAlpha(COL_BRIGHT, Math.round(230 * sonarPingAlpha)));
            }
        }

        // Surge Telegraph chevron indicator above column
        if (surgeTelegraph) {
            drawScaledCenteredText(ctx, "⚡!", colX + colW / 2, colY - 11, colW + 12,
                surgeTelegraphTimer <= 0.48f ? COL_GOLD : COL_AMBER);
        }

        // Rhythm glint indicator below column for DECOY_CLONES
        if (start.bossMechanic == BossMechanic.DECOY_CLONES) {
            float gRatio = 1.0f - clamp(glintCooldown / Math.max(0.1f, glintPeriod), 0.0f, 1.0f);
            ctx.fill(colX, colY + colH + 5, colX + colW, colY + colH + 9, COL_PANEL);
            ctx.fill(colX, colY + colH + 5, colX + Math.round(gRatio * colW), colY + colH + 9, COL_GOLD);
            drawScaledCenteredText(ctx, "Nhịp lóe", colX + colW / 2, colY + colH + 12, colW + 18, COL_GOLD);
        } else {
            drawScaledCenteredText(ctx, fishInCore ? "★LÕI★" : (fishInBar ? "GIỮ" : "TRƯỢT"),
                colX + colW / 2, colY + colH + 8, colW + 14, fishInCore ? COL_GOLD : (fishInBar ? COL_GREEN : COL_RED));
        }

        // Progress bar beside column
        int pgX = colX + colW + 10;
        int pgW = 12;
        ctx.fill(pgX, colY, pgX + pgW, colY + colH, 0xFF0E1624);
        drawRectBorder(ctx, pgX, colY, pgW, colH, COL_BORDER);
        int filledH = Math.round((reelProgress / 100.0f) * (colH - 2));
        ctx.fill(pgX + 1, colY + colH - 1 - filledH, pgX + pgW - 1, colY + colH - 1,
            fishInCore ? COL_GOLD : COL_GREEN);

        // Right info panel (generous width ~188px!)
        int ix = pgX + pgW + 14;
        int maxIW = px + pw - 14 - ix;
        String stageTitle = "GĐ 2/" + (start.hasLandStep ? "3" : "2") + " — KÉO CÁ";
        ctx.drawText(this.textRenderer, stageTitle, ix, py + 36, COL_BRIGHT, true);
        drawScaledText(ctx, "AI: " + behavior.badge + (aiTelegraph ? " !" : ""), ix, py + 48, maxIW, COL_CYAN, false);

        ctx.drawText(this.textRenderer, String.format(Locale.ROOT, "Tiến độ: %.0f%%", reelProgress), ix, py + 64, COL_GREEN, true);
        if (combo > 0) {
            drawScaledText(ctx, "COMBO ×" + combo, ix + 84, py + 64, maxIW - 84, COL_GOLD, true);
        }

        ctx.drawText(this.textRenderer, String.format(Locale.ROOT, "Căng dây: %.0f%%", tension), ix, py + 78, tension > 72 ? COL_RED : COL_GOLD, true);
        ctx.fill(ix, py + 90, ix + maxIW, py + 98, COL_PANEL);
        int tw = Math.round((tension / 100.0f) * maxIW);
        ctx.fill(ix, py + 90, ix + tw, py + 98, tension > 72 ? COL_RED : COL_GOLD);
        drawRectBorder(ctx, ix, py + 90, maxIW, 8, COL_BORDER);

        ctx.drawText(this.textRenderer, String.format(Locale.ROOT, "Thời gian: %.1fs", timeLeft), ix, py + 105, timeLeft < 8 ? COL_RED : 0xFFFFFFFF, true);

        // Status banner line (Surge / Parry window / Brake / Controls)
        boolean inParryWindow = (surgeTelegraph && surgeTelegraphTimer <= 0.48f)
            || (surgeActive && parryWindowTimer > 0.0f);
        if (inParryWindow && !parryLockedThisWave && parryCooldown <= 0.0f) {
            drawScaledText(ctx, "⚡ [E] PARRY NGAY!", ix, py + 122, maxIW, COL_GOLD, true);
        } else if (surgeTelegraph) {
            drawScaledText(ctx, "⚠ Sắp Giật Đỏ... canh [E]!", ix, py + 122, maxIW, COL_AMBER, true);
        } else if (surgeActive) {
            String msg = controlsReversed ? "⚠ ĐẢO CHIỀU (BÃO SÉT)!" : "⚠ GIẬT ĐỎ (SURGE)!";
            drawScaledText(ctx, msg, ix, py + 122, maxIW, controlsReversed ? COL_VIOLET : COL_RED, true);
        } else if (brakeTimer > 0.0f) {
            drawScaledText(ctx, "✦ PHANH / CHOÁNG CÁ", ix, py + 122, maxIW, COL_GOLD, true);
        } else if (parrySuccessCount > 0) {
            drawScaledText(ctx, "★ Parry trúng: " + parrySuccessCount + " lần", ix, py + 122, maxIW, COL_GREEN, false);
        }

        // Boss info line
        if (frozen) {
            drawScaledText(ctx, "❄ BĂNG! Nhấp SPACE ×" + freezeTapsLeft, ix, py + 136, maxIW, COL_ICE, true);
        } else if (start.bossMechanic != BossMechanic.NONE) {
            drawScaledText(ctx, "Boss: " + start.bossMechanic.badge, ix, py + 136, maxIW, COL_GOLD, true);
            drawScaledText(ctx, start.bossMechanic.hint, ix, py + 148, maxIW, COL_MUTED, false);
        }

        // Floating event popup
        if (floatTimer > 0.0f) {
            int fAlpha = Math.min(255, Math.round(floatTimer * 280.0f));
            drawScaledText(ctx, floatText, ix, py + 162 + Math.round(floatY * 0.25f), maxIW, withAlpha(floatColor, fAlpha), true);
        }

        // Controls guide
        drawScaledText(ctx, "[SPACE/LMB] Giữ kéo · Lõi Vàng = Combo", ix, py + 180, maxIW, COL_TEXT, false);
        drawScaledText(ctx, "[Q] Xả cước (" + slackLeft + ")", ix, py + 193, maxIW, slackLeft > 0 ? COL_CYAN : 0xFF607089, false);
        drawScaledText(ctx, "[E] Parry / Phanh (" + brakeLeft + ")", ix, py + 206, maxIW, (inParryWindow || brakeLeft > 0) ? COL_GOLD : 0xFF607089, false);
    }

    private void renderLandStage(DrawContext ctx, int px, int py, int pw, int ph) {
        int cx = px + pw / 2;
        int cy = py + 120;

        drawScaledCenteredText(ctx, "GIAI ĐOẠN 3/3 — VÒNG KHÓA CO TÂM!", cx, py + 36, pw - 20, COL_GOLD);
        drawScaledCenteredText(ctx, "Vòng " + Math.min(start.landRounds, landRoundsDone + 1) + "/" + start.landRounds
            + " — Nhấn [SPACE]/LMB khi vòng xanh chạm vòng vàng", cx, py + 50, pw - 18, COL_TEXT);

        // Arena backdrop circle
        drawRingBand(ctx, cx, cy, 0.0f, 51.0f, COL_PANEL_ALT);
        drawRingBand(ctx, cx, cy, 50.0f, 51.5f, COL_BORDER);

        // Crosshair axes
        ctx.fill(cx - 48, cy, cx + 49, cy + 1, withAlpha(COL_BORDER, 150));
        ctx.fill(cx, cy - 48, cx + 1, cy + 49, withAlpha(COL_BORDER, 150));

        // Static target zone ring (green outer + golden core)
        drawRingBand(ctx, cx, cy, Math.max(2.0f, targetRadius - zoneHalfPx), targetRadius + zoneHalfPx, withAlpha(COL_GREEN, 165));
        drawRingBand(ctx, cx, cy, Math.max(1.0f, targetRadius - coreHalfPx), targetRadius + coreHalfPx, COL_GOLD);

        // Center target fish dot
        ctx.fill(cx - 3, cy - 3, cx + 4, cy + 4, start.tier == 5 ? COL_GOLD : COL_BRIGHT);

        // Shrinking lock ring
        if (landDelayTimer <= 0.0f) {
            float dist = Math.abs(lockRadius - targetRadius);
            int lockCol = (dist <= coreHalfPx + 1.0f) ? COL_GOLD
                : ((dist <= zoneHalfPx + 1.5f) ? COL_GREEN : COL_BRIGHT);
            drawRingBand(ctx, cx, cy, Math.max(1.0f, lockRadius - 2.2f), lockRadius + 1.8f, lockCol);
        }

        // Shockwave on strike
        if (landShockAlpha > 0.05f) {
            drawRingBand(ctx, cx, cy, Math.max(1.0f, landShockRadius - 2.0f), landShockRadius + 2.0f,
                withAlpha(landShockColor, Math.round(landShockAlpha * 230.0f)));
        }

        // Round pips
        int pipGap = 16;
        int startPipX = cx - ((start.landRounds - 1) * pipGap) / 2;
        int pipY = py + 182;
        for (int i = 0; i < start.landRounds; i++) {
            int pCol = switch (landRoundMarks[i]) {
                case 3 -> COL_GOLD;
                case 2 -> COL_GREEN;
                case 1 -> COL_RED;
                default -> (i == landRoundsDone ? COL_BRIGHT : COL_BORDER);
            };
            ctx.fill(startPipX + i * pipGap - 4, pipY - 4, startPipX + i * pipGap + 4, pipY + 4, pCol);
            drawRectBorder(ctx, startPipX + i * pipGap - 4, pipY - 4, 8, 8, COL_BG);
        }

        if (landFeedbackTimer > 0.0f) {
            drawScaledCenteredText(ctx, landFeedback, cx, py + 198, pw - 20, landFeedbackColor);
        } else {
            drawScaledCenteredText(ctx, String.format(Locale.ROOT, "Giật: %.0f  |  Kéo: %.0f  |  Parry: %d",
                hookScore, reelScore, parrySuccessCount), cx, py + 198, pw - 20, COL_CYAN);
        }
        drawScaledCenteredText(ctx, "[SPACE / LMB] Chốt vòng khóa   |   [ESC] Thu cần", cx, py + ph - 18, pw - 20, 0xFF607089);
    }

    private void renderResultCard(DrawContext ctx, int px, int py, int pw, int ph) {
        if (serverResult == null) return;
        int cx = px + pw / 2;

        // Scaled item showcase slot (36x36 framing crisp 1.5x icon)
        int slotX = cx - 18;
        int slotY = py + 34;
        ctx.fill(slotX, slotY, slotX + 36, slotY + 36, COL_PANEL);
        drawRectBorder(ctx, slotX, slotY, 36, 36, serverResult.quality.argbColor);
        if (!resultStack.isEmpty()) {
            ctx.getMatrices().push();
            ctx.getMatrices().translate((float) (slotX + 6), (float) (slotY + 6), 0.0f);
            ctx.getMatrices().scale(1.5f, 1.5f, 1.0f);
            ctx.drawItem(resultStack, 0, 0);
            ctx.getMatrices().pop();
        }

        drawScaledCenteredText(ctx, serverResult.quality.headline(), cx, py + 78, pw - 20, serverResult.quality.argbColor);
        drawScaledCenteredText(ctx, serverResult.displayName, cx, py + 93, pw - 20, 0xFFFFFFFF);

        if (serverResult.passed) {
            drawScaledCenteredText(ctx,
                String.format(Locale.ROOT, "%.2f kg  |  %d cm  |  AI: %s",
                    serverResult.weightKg, serverResult.lengthCm, behavior.badge),
                cx, py + 109, pw - 20, COL_CYAN);
        } else {
            drawScaledCenteredText(ctx, serverResult.statusNote, cx, py + 109, pw - 22, COL_RED);
        }

        String scoreLine = serverResult.hasLandStep
            ? String.format(Locale.ROOT, "Giật %.0f · Kéo %.0f · Khóa %.0f → Tổng %.1f/%d",
                serverResult.hookScore, serverResult.reelScore, serverResult.landScore, serverResult.totalScore, serverResult.passScore)
            : String.format(Locale.ROOT, "Giật %.0f · Kéo %.0f → Tổng %.1f/%d",
                serverResult.hookScore, serverResult.reelScore, serverResult.totalScore, serverResult.passScore);
        drawScaledCenteredText(ctx, scoreLine, cx, py + 131, pw - 20, 0xFFD6E0F0);

        drawScaledCenteredText(ctx,
            String.format(Locale.ROOT, "Combo đỉnh: ×%d  |  Parry thành công: %d  |  Lõi Vàng: %.1fs",
                comboPeak, parrySuccessCount, coreHoldTime),
            cx, py + 148, pw - 20, COL_GOLD);

        if (serverResult.passed) {
            drawScaledCenteredText(ctx,
                String.format(Locale.ROOT, "Xác suất rolls: HT %.2f%% | TX %.1f%% | Chuẩn %.1f%%",
                    serverResult.htPct, serverResult.txPct, serverResult.stdPct),
                cx, py + 165, pw - 20, COL_MUTED);
        }

        drawScaledCenteredText(ctx, "[SPACE / CLICK / ESC] Đóng", cx, py + ph - 22, pw - 20, COL_GOLD);
    }
}
