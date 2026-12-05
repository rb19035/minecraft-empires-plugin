/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.listener;

import com.cgms.minecraft.spigot.item.FarmingChest;
import com.cgms.minecraft.spigot.item.FarmingChestManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * When a placed Farming Chest is broken, it drops the Farming Chest item (still carrying its UUID) instead of a plain
 * chest, and is marked as no longer placed. Paired farmers stop working until it is placed again.
 * <p>
 * Explosions don't fire {@link BlockDropItemEvent}, so they would turn a Farming Chest into a plain chest. Farming
 * Chests are therefore blast-proof.
 */
public class FarmingChestBlockDropListener implements Listener
{
    private static final Logger LOGGER = LoggerFactory.getLogger( FarmingChestBlockDropListener.class.getName() );

    @EventHandler( priority = EventPriority.HIGH, ignoreCancelled = true )
    public void onBlockDrop( BlockDropItemEvent event )
    {
        FarmingChest farmingChest = findFarmingChest( event.getBlockState() );
        if ( farmingChest == null )
        {
            return;
        }

        LOGGER.debug( "Farming Chest {} ({}) broken.", farmingChest.getName(), farmingChest.getUuid() );

        // Swap the plain chest drop for the Farming Chest item. The chest's contents are dropped separately.
        for ( Item item : event.getItems() )
        {
            if ( item.getItemStack().getType() == Material.CHEST )
            {
                item.setItemStack( farmingChest.getSpigotItemStack() );
                break;
            }
        }

        farmingChest.clearLocationOfPlacedChest();
        FarmingChestManager.getInstance().updateFarmingChestMappings( farmingChest );
    }

    @EventHandler( priority = EventPriority.HIGH, ignoreCancelled = true )
    public void onEntityExplode( EntityExplodeEvent event )
    {
        protectFarmingChests( event.blockList() );
    }

    @EventHandler( priority = EventPriority.HIGH, ignoreCancelled = true )
    public void onBlockExplode( BlockExplodeEvent event )
    {
        protectFarmingChests( event.blockList() );
    }

    private void protectFarmingChests( List<Block> blocks )
    {
        blocks.removeIf( block -> block.getType() == Material.CHEST && findFarmingChest( block.getState() ) != null );
    }

    private FarmingChest findFarmingChest( BlockState blockState )
    {
        if ( !( blockState instanceof Chest chestState ) )
        {
            return null;
        }
        return FarmingChestManager.getInstance()
                .retrieveFarmingChestFromPersistentDataContainer( chestState.getPersistentDataContainer() );
    }
}
