/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.listener;

import com.cgms.minecraft.spigot.npc.NpcTypes;
import com.cgms.minecraft.spigot.plugin.NpcType;
import net.citizensnpcs.api.event.NPCDeathEvent;
import net.citizensnpcs.api.npc.NPC;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class NpcDeathListener implements Listener
{
    @EventHandler
    public void onNPCDeath( NPCDeathEvent event )
    {
        NPC npc = event.getNPC();
        NpcType npcType = NpcTypes.of( npc );

        // Fallen fighters are gone for good rather than respawning. destroy() fires NPCRemoveEvent, and
        // NpcRemoveListener then deletes the empire_npc row.
        if ( npcType != null && npcType.isCombat() )
        {
            npc.setProtected( false );
            npc.destroy();
        }
    }
}
