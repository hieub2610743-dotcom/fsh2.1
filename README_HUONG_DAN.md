# SMP Fishing v1.0.1 — Câu Cá Hardcore (Fabric 1.20.1)

Hệ thống câu cá minigame Hardcore 3 giai đoạn dành cho server SMP (MC 1.20.1), tích hợp 23 loài cá + 5 Boss Thủy Quái `32×32`, server-roll chống gian lận, giới hạn gộp cá Cổ đại/Boss (`T4 + T5 ≤ 0.10%`), và ghi nhãn NBT phẩm chất tương thích thẳng với **`smp_market`**.

## 1. Cấu trúc nội dung
- **23 loài cá** (`18` texture `16×16` + `5` Boss `32×32`) & vật phẩm câu hụt **`Cước Rối`** (`smp_fishing:tangled_line`).
- **5 cơ chế Boss riêng biệt:**
  1. `crimson_dragonfish` (Long Ngư Xích Huyết) — **Co thanh hứng** khi giật đỏ.
  2. `glacial_narwhal` (Kỳ Lân Băng Hà) — **Đóng băng thanh** (nhấp `SPACE` 3 lần rã băng).
  3. `thunderbolt_leviathan` (Thủy Lôi Leviathan) — **Đảo ngược điều khiển** khi giật đỏ.
  4. `golden_coral_king` (Hoàng Kim San Hô Vương) — **Bóng giả** (bám đúng bóng viền sáng vàng).
  5. `abyssal_ancient_fish` (U Minh Cổ Ngư) — **Vực tối** từng đợt.
- **Minigame 3 giai đoạn:** Giật cần → Kéo cá (Stardew + Surge + `[Q]` Xả cước / `[E]` Phanh) → Chốt vợt (`T3–T5`).

## 2. Cấu hình mặc định (`config/smp_fishing.json`)
- **Tỉ lệ Tier nền:** `T1 = 55.00%`, `T2 = 32.00%`, `T3 = 12.90%`, `T4 = 0.08%`, `T5 = 0.02%`.
- **Trần gộp `T4 + T5` (`combinedHighTierCapPercent`):** **`0.10%`** (Luck mặc định KHÔNG phá trần).
- **Trần phẩm chất Huyền thoại (`legendaryQualityMaxPercent`):** **`1.0%`**.
- **Chống hack thời gian:** `minSessionMsT1..T5` (`2200–5200 ms`) & `maxSessionMs` (`120000 ms`).
- **Giới hạn nghề Ngư dân (đồng bộ `smp_economy_jobs-v10.zip`):** `requireFisherTag = true`, `fisherTag = "smp_fisher"` — chỉ người chơi có tag `smp_fisher` mới vào được minigame (người khác bị hủy phao, báo đỏ actionbar và không nhận cá/XP vanilla). Lệnh `/smpfishing test <1..5>` của OP 2 vẫn hoạt động bình thường.

## 3. Tương thích với `smp_market`
Mỗi con cá câu lên được gắn đồng thời:
- NBT root: `SmpForgeQuality` (`DEFECT` / `STANDARD` / `FINE` / `LEGENDARY`) & `quality` (`defect` / `standard` / `fine` / `legendary`), kèm `WeightKg`, `LengthCm`, `FishSpecies`, `FishTier`, `BossFish`.
- Dòng `display.Lore` tương thích bộ lọc của `ForgeQualityDetector`.

## 4. Lệnh `/smpfishing`
- `/smpfishing info` — Xem tỉ lệ hiệu dụng và giới hạn trần hiện tại.
- `/smpfishing rates` — Xem biome, độ may mắn, nước mở và danh sách loài cá đủ điều kiện tại vị trí đứng.
- `/smpfishing test <1..5>` *(OP 2)* — Chạy thử minigame theo Tier (Tier 5 gọi Boss ngẫu nhiên).
- `/smpfishing give <species_id|tangled_line> [defect|standard|fine|legendary]` *(OP 2)* — Trao cá mẫu.
- `/smpfishing reload` *(OP 2)* — Tải lại `config/smp_fishing.json`.

## 5. Build file `.jar` bằng GitHub Actions
1. Giải nén zip và đẩy toàn bộ nội dung trong thư mục `smp-fishing-fabric-1.20.1/` lên 1 GitHub repo mới (giữ nguyên thư mục ẩn `.github/workflows/build.yml`; nếu upload web bị mất `.github`, tạo `.github/workflows/build.yml` và dán từ `smp-fishing-build.yml`).
2. Vào tab **Actions** → chạy workflow **Build SMP Fishing Mod (.jar)** → tải Artifact **`smp-fishing-1.20.1-jar`**.
3. Thả `smp-fishing-1.0.1.jar` cùng `fabric-api` (và tùy chọn `smp-market-1.0.0.jar`) vào thư mục `mods/` của cả server và client (MC 1.20.1).
