/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.listener;

import com.cgms.minecraft.spigot.item.NpcBed;
import com.cgms.minecraft.spigot.item.NpcBedManager;
import com.cgms.minecraft.spigot.plugin.MinecraftEmpiresConstants;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * When an NPC Bed item is placed, records where it is and tags both halves of the bed with the NPC Bed's UUID.
 */
public class NpcBedBlockPlacedListener implements Listener
{
    private static final Logger LOGGER = LoggerFactory.getLogger( NpcBedBlockPlacedListener.class.getName() );
    private final Plugin plugin;

    public NpcBedBlockPlacedListener( Plugin plugin )
    {
        this.plugin = plugin;
    }

    @EventHandler( priority = EventPriority.MONITOR, ignoreCancelled = true )
    public void onBlockPlace( BlockPlaceEvent event )
    {
        if ( !Tag.BEDS.isTagged( event.getBlockPlaced().getType() ) )
        {
            return;
        }

        ItemStack placedItem = event.getItemInHand();
        if ( !placedItem.hasItemMeta() )
        {
            return;
        }

        NpcBed npcBed = NpcBedManager.getInstance().retrieveNpcBedFromPersistentDataContainer(
                placedItem.getItemMeta().getPersistentDataContainer()
        );

        if ( npcBed == null )
        {
            return;
        }

        // The head half of a bed may not exist yet while this event runs, so tag the bed on the next tick.
        Block placedBlock = event.getBlockPlaced();
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask( plugin, () -> tagPlacedBed( npcBed, placedBlock, player ) );
    }

    private void tagPlacedBed( NpcBed npcBed, Block placedBlock, Player player )
    {
        if ( !( placedBlock.getBlockData() instanceof Bed bedData ) )
        {
            return; // broken again before the next tick
        }

        Block foot = bedData.getPart() == Bed.Part.FOOT ? placedBlock : placedBlock.getRelative( bedData.getFacing().getOppositeFace() );
        Block head = foot.getRelative( bedData.getFacing() );

        tag( foot, npcBed );
        tag( head, npcBed );

        npcBed.configureBedBlockFromSpigotBlock( foot );
        NpcBedManager.getInstance().updateNpcBedMappings( npcBed );

        LOGGER.debug( "NPC Bed {} ({}) placed.", npcBed.getName(), npcBed.getUuid() );
        player.sendMessage( "Placed " + npcBed.getDisplayName() + "." );
    }

    private static void tag( Block block, NpcBed npcBed )
    {
        if ( block.getState() instanceof TileState state )
        {
            state.getPersistentDataContainer().set(
                    NamespacedKey.minecraft( MinecraftEmpiresConstants.NPC_BED_UUID_FIELD ),
                    PersistentDataType.STRING,
                    npcBed.getUuid()
            );
            state.update();
        }
    }
}
