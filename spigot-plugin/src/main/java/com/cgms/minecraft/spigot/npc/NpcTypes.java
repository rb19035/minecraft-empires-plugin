/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.npc;

import com.cgms.minecraft.spigot.database.EmpireNpcFacade;
import com.cgms.minecraft.spigot.empire.EmpireNPC;
import com.cgms.minecraft.spigot.plugin.NpcType;
import lombok.NonNull;
import net.citizensnpcs.api.npc.NPC;

/**
 * Looks up which {@link NpcType} a Citizens NPC is, from its empire_npc row.
 */
public final class NpcTypes
{
    private NpcTypes()
    {
    }

    /**
     * @return the NPC's type, or null if it isn't an empire NPC
     */
    public static NpcType of( @NonNull NPC npc )
    {
        EmpireNPC empireNpc = EmpireNpcFacade.getInstance().findByUuid( npc.getUniqueId().toString() );
        return empireNpc == null ? null : empireNpc.getNpcType();
    }
}
