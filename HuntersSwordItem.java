package com.tiago.huntersblade.item;

import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.item.Item;
import net.minecraft.util.Rarity;

public class HuntersSwordItem extends SwordItem {

    public HuntersSwordItem() {
        super(ToolMaterial.NETHERITE, new Item.Settings()
                .maxCount(1)
                .rarity(Rarity.EPIC)
                .fireproof()
        );
    }
}
