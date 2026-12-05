/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.item;

import java.util.List;

/**
 * JSON wrapper for the list of {@link NpcBed}s saved to disk by {@link NpcBedManager}.
 */
public class NpcBeds
{
    public List<NpcBed> beds;

    public NpcBeds()
    {
    }

    public NpcBeds( List<NpcBed> beds )
    {
        this.beds = beds;
    }

    public List<NpcBed> getBeds()
    {
        return beds;
    }

    public void setBeds( List<NpcBed> beds )
    {
        this.beds = beds;
    }
}
