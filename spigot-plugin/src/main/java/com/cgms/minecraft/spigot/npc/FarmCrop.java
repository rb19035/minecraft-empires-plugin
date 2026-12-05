/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.npc;

import org.bukkit.Material;

/**
 * The crops a {@link FarmerTrait} knows how to plant and harvest, each paired with the item that plants it.
 * All of these grow on farmland.
 */
public enum FarmCrop
{
    WHEAT( Material.WHEAT, Material.WHEAT_SEEDS ),
    CARROTS( Material.CARROTS, Material.CARROT ),
    POTATOES( Material.POTATOES, Material.POTATO ),
    BEETROOTS( Material.BEETROOTS, Material.BEETROOT_SEEDS );

    private final Material cropBlock;
    private final Material seed;

    FarmCrop( Material cropBlock, Material seed )
    {
        this.cropBlock = cropBlock;
        this.seed = seed;
    }

    public Material getCropBlock()
    {
        return cropBlock;
    }

    public Material getSeed()
    {
        return seed;
    }

    /**
     * @return the crop grown from this block type, or null if the block is not a crop the farmer handles
     */
    public static FarmCrop fromCropBlock( Material material )
    {
        for ( FarmCrop crop : values() )
        {
            if ( crop.cropBlock == material )
            {
                return crop;
            }
        }
        return null;
    }

    /**
     * @return the crop this item plants, or null if the item is not a seed the farmer handles
     */
    public static FarmCrop fromSeed( Material material )
    {
        for ( FarmCrop crop : values() )
        {
            if ( crop.seed == material )
            {
                return crop;
            }
        }
        return null;
    }
}
