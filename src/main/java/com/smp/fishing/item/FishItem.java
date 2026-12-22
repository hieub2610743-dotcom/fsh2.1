package com.smp.fishing.item;

import com.smp.fishing.model.FishQuality;
import com.smp.fishing.model.FishSpecies;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public class FishItem extends Item {
    private final FishSpecies species;

    public FishItem(FishSpecies species, Settings settings) {
        super(settings);
        this.species = species;
    }

    public FishSpecies getSpecies() {
        return species;
    }

    @Override
    public Text getName(ItemStack stack) {
        Formatting color = switch (species.tier) {
            case 2 -> Formatting.AQUA;
            case 3 -> Formatting.LIGHT_PURPLE;
            case 4 -> Formatting.RED;
            case 5 -> Formatting.GOLD;
            default -> Formatting.WHITE;
        };
        return super.getName(stack).copy().formatted(color);
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        if (species.isBoss32) {
            return true;
        }
        NbtCompound nbt = stack.getNbt();
        if (nbt != null && nbt.contains("SmpForgeQuality", NbtElement.STRING_TYPE)) {
            return FishQuality.byToken(nbt.getString("SmpForgeQuality")) == FishQuality.LEGENDARY;
        }
        return super.hasGlint(stack);
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal("§8[T" + species.tier + " · " + FishSpecies.tierName(species.tier)
            + (species.isBoss32 ? " · Boss 32×32]" : "]")));
        tooltip.add(Text.literal("§7Môi trường: §f" + species.habitatDesc));

        NbtCompound nbt = stack.getNbt();
        if (nbt != null) {
            if (nbt.contains("WeightKg", NbtElement.DOUBLE_TYPE) || nbt.contains("LengthCm", NbtElement.INT_TYPE)) {
                double w = nbt.getDouble("WeightKg");
                int len = nbt.getInt("LengthCm");
                tooltip.add(Text.literal(String.format(Locale.ROOT, "§7Kích thước: §e%.2f kg §8| §b%d cm", w, len)));
            }
        }
        if (species.isBoss32 && species.bossMechanic != null && !species.bossMechanic.badge.isEmpty()) {
            tooltip.add(Text.literal("§6Cơ chế Boss: §f" + species.bossMechanic.badge + " §8— " + species.bossMechanic.hint));
        }
        tooltip.add(Text.literal("§8Giá tham khảo: §6" + species.referenceCopperValue + " đồng"));
    }
}
