/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.item;

import java.util.List;

/**
 * JSON wrapper for the list of {@link FarmingChest}s saved to disk by {@link FarmingChestManager}.
 */
public class FarmingChests
{
    public List<FarmingChest> chests;

    public FarmingChests()
    {
    }

    public FarmingChests( List<FarmingChest> chests )
    {
        this.chests = chests;
    }

    public List<FarmingChest> getChests()
    {
        return chests;
    }

    public void setChests( List<FarmingChest> chests )
    {
        this.chests = chests;
    }
}
