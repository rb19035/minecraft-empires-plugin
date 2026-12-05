/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.listener;

import com.cgms.minecraft.spigot.database.EmpireNpcFacade;
import net.citizensnpcs.api.event.NPCRemoveEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Deletes an NPC's empire_npc row when the NPC is destroyed for good (killed fighters, {@code /npc remove}), so the
 * empire's record and the name it held don't linger. Citizens fires this only from {@code NPC.destroy()}, not when
 * NPCs are unloaded at shutdown.
 */
public class NpcRemoveListener implements Listener
{
    @EventHandler( priority = EventPriority.MONITOR )
    public void onNpcRemove( NPCRemoveEvent event )
    {
        EmpireNpcFacade.getInstance().deleteByUuid( event.getNPC().getUniqueId().toString() );
    }
}
