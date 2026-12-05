/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.listener;

import com.cgms.minecraft.spigot.database.EmpireFacade;
import com.cgms.minecraft.spigot.database.EmpireNpcFacade;
import com.cgms.minecraft.spigot.empire.Empire;
import com.cgms.minecraft.spigot.empire.EmpireNPC;
import com.cgms.minecraft.spigot.command.EmpireCommandOptions;
import com.cgms.minecraft.spigot.npc.OwnedNpcs;
import com.cgms.minecraft.spigot.plugin.EntityType;
import com.cgms.minecraft.spigot.plugin.NpcType;
import net.citizensnpcs.api.npc.NPC;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NpcSpawnItemDroppedListener implements Listener
{
    private static final Logger LOGGER = LoggerFactory.getLogger( NpcSpawnItemDroppedListener.class.getName() );

    @EventHandler
    public void onDrop( PlayerDropItemEvent event )
    {
        LOGGER.debug( "PlayerDropItemEvent caught for custom NPC." );

        Player player = event.getPlayer();
        NPC npc = null;

        Item droppedItem = event.getItemDrop();
        if ( droppedItem.getItemStack().getType() == Material.PLAYER_HEAD )
        {
            String itemDroppedName = droppedItem.getItemStack().getItemMeta().getDisplayName();

            LOGGER.debug( "PlayerDropItemEvent caught for custom NPC {}", itemDroppedName );

            EmpireNpcFacade empireNpcFacade = EmpireNpcFacade.getInstance();
            EmpireFacade empireFacade = EmpireFacade.getInstance();
            Empire empire = empireFacade.findByPlayerUUID( player.getUniqueId().toString() );

            if( empire == null )
            {
                LOGGER.debug( "No empire found for player UUID: {}", player.getUniqueId() );
                player.sendMessage("You have not joined an empire yet. Please create an empire to spawn NPCs.");
                return;
            }

            NpcType npcType = NpcType.fromDisplayName( itemDroppedName );
            if ( npcType == null )
            {
                LOGGER.debug( "Dropped player head {} is not an NPC spawn item.", itemDroppedName );
                return;
            }

            // Every NPC gets a unique, space-free name (e.g. doug-Knight-1) so it can be named in commands.
            EmpireNPC empireNPC = new EmpireNPC(
                    OwnedNpcs.nextName( player, npcType ),
                    deriveEntityType( npcType ),
                    npcType,
                    empire
            );

            empireNpcFacade.create( empireNPC );
            empireNPC.spawn( event.getItemDrop().getLocation() );

            if ( npcType == NpcType.FARMER )
            {
                player.sendMessage( empireNPC.getName() + " is ready to work. Pair it with a Farming Chest: /empire-cmd "
                        + EmpireCommandOptions.PAIR_COMMAND + " " + empireNPC.getName() + " <chest-name>" );
            } else
            {
                player.sendMessage( empireNPC.getName() + " has joined your empire. See all your NPCs with /empire-cmd "
                        + EmpireCommandOptions.NPCS_COMMAND + "." );
            }

            droppedItem.remove();
        }
    }

    private static EntityType deriveEntityType( NpcType npcType )
    {
        return switch ( npcType )
        {
            case FARMER, VILLAGER -> EntityType.VILLAGER;
            case ARMORED_KNIGHT, BODY_GUARD, FOOT_SOLDIER, ARCHER -> EntityType.PLAYER;
        };
    }
}
