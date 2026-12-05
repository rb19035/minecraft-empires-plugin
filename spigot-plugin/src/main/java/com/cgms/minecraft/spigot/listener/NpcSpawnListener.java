/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.listener;

import com.cgms.minecraft.spigot.empire.NpcEquipmentUtility;
import com.cgms.minecraft.spigot.database.EmpireNpcFacade;
import com.cgms.minecraft.spigot.empire.EmpireNPC;
import com.cgms.minecraft.spigot.plugin.NpcType;
import net.citizensnpcs.api.event.NPCSpawnEvent;
import net.citizensnpcs.api.npc.NPC;
import net.citizensnpcs.api.trait.trait.Owner;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

public class NpcSpawnListener implements Listener
{
    private static final Logger LOGGER = LoggerFactory.getLogger( NpcSpawnListener.class );

    @EventHandler
    public void onNpcSpawn( NPCSpawnEvent event )
    {
        NPC npc = event.getNPC();
        EmpireNPC empireNpc = EmpireNpcFacade.getInstance().findByUuid( npc.getUniqueId().toString() );
        if ( empireNpc == null )
        {
            return;
        }

        NpcType npcType = empireNpc.getNpcType();
        LOGGER.debug( "Empire NPC {} ({}) spawned.", empireNpc.getName(), npcType );

        // NPCs spawned before the owner fix have no Citizens owner; give them their empire's leader.
        Owner owner = npc.getOrAddTrait( Owner.class );
        if ( owner.getOwnerId() == null && empireNpc.getEmpire() != null )
        {
            owner.setOwner( UUID.fromString( empireNpc.getEmpire().getLeaderUUID() ) );
        }

        // Re-equip fighters every time they spawn (e.g. after a chunk reload or server restart).
        switch ( npcType )
        {
            case ARMORED_KNIGHT -> NpcEquipmentUtility.setNpcKnightEquipment( npc );
            case FOOT_SOLDIER -> NpcEquipmentUtility.setNpcFootSoldierEquipment( npc );
            case BODY_GUARD -> NpcEquipmentUtility.setNpcBodyguardEquipment( npc );
            case ARCHER -> NpcEquipmentUtility.setNpcArcherEquipment( npc );
            case VILLAGER, FARMER ->
            {
                // No equipment.
            }
        }
    }
}
