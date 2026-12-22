package com.smp.fishing.item;

import com.smp.fishing.SmpFishingMod;
import com.smp.fishing.model.FishSpecies;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

import java.util.EnumMap;
import java.util.Map;

public final class ModItems {
    public static final Map<FishSpecies, Item> FISH_ITEMS = new EnumMap<>(FishSpecies.class);
    public static Item TANGLED_LINE;
    public static ItemGroup FISHING_TAB;

    private ModItems() {}

    public static void register() {
        for (FishSpecies species : FishSpecies.values()) {
            Rarity rarity = switch (species.tier) {
                case 2 -> Rarity.UNCOMMON;
                case 3 -> Rarity.RARE;
                case 4, 5 -> Rarity.EPIC;
                default -> Rarity.COMMON;
            };
            int maxStack = species.isBoss32 ? 1 : 16;
            Item item = new FishItem(species, new FabricItemSettings().maxCount(maxStack).rarity(rarity));
            Registry.register(Registries.ITEM, new Identifier(SmpFishingMod.MOD_ID, species.id), item);
            FISH_ITEMS.put(species, item);
        }

        TANGLED_LINE = Registry.register(
            Registries.ITEM,
            new Identifier(SmpFishingMod.MOD_ID, "tangled_line"),
            new TangledLineItem(new FabricItemSettings().maxCount(64).rarity(Rarity.COMMON))
        );

        FISHING_TAB = Registry.register(
            Registries.ITEM_GROUP,
            new Identifier(SmpFishingMod.MOD_ID, "fishing_tab"),
            FabricItemGroup.builder()
                .icon(() -> new ItemStack(FISH_ITEMS.get(FishSpecies.CRIMSON_DRAGONFISH)))
                .displayName(Text.translatable("itemGroup.smp_fishing.fishing_tab"))
                .entries((displayContext, entries) -> {
                    for (FishSpecies sp : FishSpecies.values()) {
                        entries.add(FISH_ITEMS.get(sp));
                    }
                    entries.add(TANGLED_LINE);
                })
                .build()
        );
    }

    public static Item getFishItem(FishSpecies species) {
        return FISH_ITEMS.get(species);
    }

    public static int fishCount() {
        return FISH_ITEMS.size();
    }
}
