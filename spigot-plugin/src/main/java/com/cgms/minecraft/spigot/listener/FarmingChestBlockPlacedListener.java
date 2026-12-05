/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.listener;

import com.cgms.minecraft.spigot.item.FarmingChest;
import com.cgms.minecraft.spigot.item.FarmingChestManager;
import com.cgms.minecraft.spigot.plugin.MinecraftEmpiresConstants;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * When a Farming Chest item is placed, records where it is and tags the chest block with the Farming Chest's UUID,
 * so any farmer paired with it starts working the land around it.
 */
public class FarmingChestBlockPlacedListener implements Listener
{
    private static final Logger LOGGER = LoggerFactory.getLogger( FarmingChestBlockPlacedListener.class.getName() );

    @EventHandler( priority = EventPriority.MONITOR, ignoreCancelled = true )
    public void onBlockPlace( BlockPlaceEvent event )
    {
        if ( event.getBlockPlaced().getType() != Material.CHEST )
        {
            return;
        }

        ItemStack placedItem = event.getItemInHand();
        if ( !placedItem.hasItemMeta() )
        {
            return;
        }

        FarmingChestManager farmingChestManager = FarmingChestManager.getInstance();
        FarmingChest farmingChest = farmingChestManager.retrieveFarmingChestFromPersistentDataContainer(
                placedItem.getItemMeta().getPersistentDataContainer()
        );

        if ( farmingChest == null )
        {
            return;
        }

        LOGGER.debug( "Farming Chest {} ({}) placed.", farmingChest.getName(), farmingChest.getUuid() );

        Block placedBlock = event.getBlockPlaced();
        farmingChest.configureFarmingChestBlockFromSpigotBlock( placedBlock );
        farmingChestManager.updateFarmingChestMappings( farmingChest );

        Chest chestState = (Chest) placedBlock.getState();
        chestState.getPersistentDataContainer().set(
                NamespacedKey.minecraft( MinecraftEmpiresConstants.FARMING_CHEST_UUID_FIELD ),
                PersistentDataType.STRING,
                farmingChest.getUuid()
        );
        chestState.setCustomName( farmingChest.getDisplayName() );
        chestState.update();

        event.getPlayer().sendMessage( "Placed " + farmingChest.getDisplayName()
                + ". Paired farmers will tend the farmland around it." );
    }
}
