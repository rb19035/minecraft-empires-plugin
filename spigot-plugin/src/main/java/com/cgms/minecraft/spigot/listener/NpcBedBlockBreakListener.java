/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.listener;

import com.cgms.minecraft.spigot.item.NpcBed;
import com.cgms.minecraft.spigot.item.NpcBedManager;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.type.Bed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * When either half of a placed NPC Bed is broken, the whole bed is removed and drops the NPC Bed item (still
 * carrying its UUID) instead of a plain bed. The bed keeps its pairing, so the NPC uses it again once it is placed.
 * <p>
 * Explosions would turn an NPC Bed into a plain bed, so NPC Beds are blast-proof.
 */
public class NpcBedBlockBreakListener implements Listener
{
    private static final Logger LOGGER = LoggerFactory.getLogger( NpcBedBlockBreakListener.class.getName() );

    @EventHandler( priority = EventPriority.HIGH, ignoreCancelled = true )
    public void onBlockBreak( BlockBreakEvent event )
    {
        Block broken = event.getBlock();
        NpcBed npcBed = findNpcBed( broken );
        if ( npcBed == null )
        {
            return;
        }

        LOGGER.debug( "NPC Bed {} ({}) broken.", npcBed.getName(), npcBed.getUuid() );

        // Remove the other half ourselves (without drops) and stop the vanilla bed drop.
        Block otherHalf = otherHalf( broken );
        if ( otherHalf != null && Tag.BEDS.isTagged( otherHalf.getType() ) )
        {
            otherHalf.setType( Material.AIR, false );
        }
        event.setDropItems( false );

        if ( event.getPlayer().getGameMode() != GameMode.CREATIVE )
        {
            broken.getWorld().dropItemNaturally( broken.getLocation().add( 0.5, 0.5, 0.5 ), npcBed.getSpigotItemStack() );
        }

        npcBed.clearLocationOfPlacedBed();
        NpcBedManager.getInstance().updateNpcBedMappings( npcBed );
    }

    @EventHandler( priority = EventPriority.HIGH, ignoreCancelled = true )
    public void onEntityExplode( EntityExplodeEvent event )
    {
        protectNpcBeds( event.blockList() );
    }

    @EventHandler( priority = EventPriority.HIGH, ignoreCancelled = true )
    public void onBlockExplode( BlockExplodeEvent event )
    {
        protectNpcBeds( event.blockList() );
    }

    private void protectNpcBeds( List<Block> blocks )
    {
        blocks.removeIf( block -> findNpcBed( block ) != null );
    }

    private static NpcBed findNpcBed( Block block )
    {
        if ( !Tag.BEDS.isTagged( block.getType() ) || !( block.getState() instanceof TileState state ) )
        {
            return null;
        }
        return NpcBedManager.getInstance().retrieveNpcBedFromPersistentDataContainer( state.getPersistentDataContainer() );
    }

    private static Block otherHalf( Block block )
    {
        if ( !( block.getBlockData() instanceof Bed bedData ) )
        {
            return null;
        }
        return bedData.getPart() == Bed.Part.FOOT
                ? block.getRelative( bedData.getFacing() )
                : block.getRelative( bedData.getFacing().getOppositeFace() );
    }
}
