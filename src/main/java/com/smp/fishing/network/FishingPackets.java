package com.smp.fishing.network;

import com.smp.fishing.SmpFishingMod;
import com.smp.fishing.model.BossMechanic;
import com.smp.fishing.model.FishBehavior;
import com.smp.fishing.model.FishQuality;
import com.smp.fishing.model.FishingResult;
import com.smp.fishing.model.FishingSessionStart;
import com.smp.fishing.service.FishingSessionManager;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.UUID;

public final class FishingPackets {
    public static final Identifier START_SESSION = new Identifier(SmpFishingMod.MOD_ID, "start_session");
    public static final Identifier SUBMIT_RESULT = new Identifier(SmpFishingMod.MOD_ID, "submit_result");
    public static final Identifier SHOW_RESULT = new Identifier(SmpFishingMod.MOD_ID, "show_result");
    public static final Identifier ABORT_SESSION = new Identifier(SmpFishingMod.MOD_ID, "abort_session");

    private FishingPackets() {}

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(SUBMIT_RESULT, (server, player, handler, buf, responseSender) -> {
            UUID sessionId = buf.readUuid();
            double hookScore = buf.readDouble();
            double reelScore = buf.readDouble();
            double landScore = buf.readDouble();
            boolean snapped = buf.readBoolean();
            String reason = buf.readString(96);
            server.execute(() -> FishingSessionManager.handleSubmit(player, sessionId, hookScore, reelScore, landScore, snapped, reason));
        });

        ServerPlayNetworking.registerGlobalReceiver(ABORT_SESSION, (server, player, handler, buf, responseSender) -> {
            UUID sessionId = buf.readUuid();
            server.execute(() -> FishingSessionManager.handleAbort(player, sessionId));
        });
    }

    public static void sendStartSession(ServerPlayerEntity player, FishingSessionStart start) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeUuid(start.sessionId);
        buf.writeLong(start.seed);
        buf.writeInt(start.tier);
        buf.writeInt(start.passScore);
        buf.writeInt(start.minStageScore);
        buf.writeBoolean(start.hasLandStep);
        buf.writeInt(start.landRounds);
        buf.writeFloat(start.barHeight);
        buf.writeInt(start.slackCharges);
        buf.writeInt(start.brakeCharges);
        buf.writeString(start.bossMechanic == null ? "none" : start.bossMechanic.id, 32);
        buf.writeString(start.behavior == null ? "mixed" : start.behavior.id, 24);
        buf.writeFloat(start.maxTimeSec);
        buf.writeFloat(start.htCapPct);
        buf.writeString(start.shadowTitle == null ? "Bóng Cá" : start.shadowTitle, 64);
        buf.writeInt(start.luckLevel);
        buf.writeBoolean(start.fakeBitesEnabled);
        buf.writeBoolean(start.loseFishOnStage1MissHighTier);
        ServerPlayNetworking.send(player, START_SESSION, buf);
    }

    public static FishingSessionStart readStartSession(PacketByteBuf buf) {
        FishingSessionStart start = new FishingSessionStart();
        start.sessionId = buf.readUuid();
        start.seed = buf.readLong();
        start.tier = buf.readInt();
        start.passScore = buf.readInt();
        start.minStageScore = buf.readInt();
        start.hasLandStep = buf.readBoolean();
        start.landRounds = buf.readInt();
        start.barHeight = buf.readFloat();
        start.slackCharges = buf.readInt();
        start.brakeCharges = buf.readInt();
        start.bossMechanic = BossMechanic.byId(buf.readString(32));
        start.behavior = FishBehavior.byId(buf.readString(24));
        start.maxTimeSec = buf.readFloat();
        start.htCapPct = buf.readFloat();
        start.shadowTitle = buf.readString(64);
        start.luckLevel = buf.readInt();
        start.fakeBitesEnabled = buf.readBoolean();
        start.loseFishOnStage1MissHighTier = buf.readBoolean();
        return start;
    }

    public static void sendShowResult(ServerPlayerEntity player, FishingResult res) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeUuid(res.sessionId);
        buf.writeString(res.speciesId == null ? "tangled_line" : res.speciesId, 64);
        buf.writeString(res.displayName == null ? "Cước Rối" : res.displayName, 96);
        buf.writeInt(res.tier);
        buf.writeBoolean(res.isBoss32);
        buf.writeString(res.quality == null ? "DEFECT" : res.quality.nbtToken, 24);
        buf.writeDouble(res.weightKg);
        buf.writeInt(res.lengthCm);
        buf.writeDouble(res.hookScore);
        buf.writeDouble(res.reelScore);
        buf.writeDouble(res.landScore);
        buf.writeDouble(res.totalScore);
        buf.writeInt(res.passScore);
        buf.writeInt(res.minStageScore);
        buf.writeBoolean(res.hasLandStep);
        buf.writeDouble(res.htPct);
        buf.writeDouble(res.txPct);
        buf.writeDouble(res.stdPct);
        buf.writeBoolean(res.passed);
        buf.writeBoolean(res.snapped);
        buf.writeBoolean(res.aborted);
        buf.writeString(res.statusNote == null ? "" : res.statusNote, 160);
        ServerPlayNetworking.send(player, SHOW_RESULT, buf);
    }

    public static FishingResult readShowResult(PacketByteBuf buf) {
        FishingResult res = new FishingResult();
        res.sessionId = buf.readUuid();
        res.speciesId = buf.readString(64);
        res.displayName = buf.readString(96);
        res.tier = buf.readInt();
        res.isBoss32 = buf.readBoolean();
        res.quality = FishQuality.byToken(buf.readString(24));
        res.weightKg = buf.readDouble();
        res.lengthCm = buf.readInt();
        res.hookScore = buf.readDouble();
        res.reelScore = buf.readDouble();
        res.landScore = buf.readDouble();
        res.totalScore = buf.readDouble();
        res.passScore = buf.readInt();
        res.minStageScore = buf.readInt();
        res.hasLandStep = buf.readBoolean();
        res.htPct = buf.readDouble();
        res.txPct = buf.readDouble();
        res.stdPct = buf.readDouble();
        res.passed = buf.readBoolean();
        res.snapped = buf.readBoolean();
        res.aborted = buf.readBoolean();
        res.statusNote = buf.readString(160);
        return res;
    }

    public static PacketByteBuf buildSubmitResult(UUID sessionId, double hookScore, double reelScore, double landScore, boolean snapped, String reason) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeUuid(sessionId);
        buf.writeDouble(hookScore);
        buf.writeDouble(reelScore);
        buf.writeDouble(landScore);
        buf.writeBoolean(snapped);
        buf.writeString(reason == null ? "" : reason, 96);
        return buf;
    }

    public static PacketByteBuf buildAbort(UUID sessionId) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeUuid(sessionId);
        return buf;
    }
}
