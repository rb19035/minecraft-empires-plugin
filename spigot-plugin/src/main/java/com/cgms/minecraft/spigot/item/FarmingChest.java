/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.item;

import com.cgms.minecraft.spigot.plugin.MinecraftEmpiresConstants;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.NonNull;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A named chest that a Farmer NPC can be paired with (see {@code /empire-cmd pair}). The farmer works the farmland
 * around wherever the chest is placed, takes seeds from it and puts its harvest in it.
 * <p>
 * Like the Bell of Teleportation, the item and the placed block carry this object's UUID in their persistent data
 * ({@link MinecraftEmpiresConstants#FARMING_CHEST_UUID_FIELD}), and {@link FarmingChestManager} saves every chest to
 * disk so it survives a restart.
 */
public class FarmingChest implements Serializable
{
    private static final long serialVersionUID = 1L;

    private String uuid;
    private String name;
    private String ownerUUID;
    private PlacedItemBlock farmingChestBlock;

    public FarmingChest()
    {
        this.uuid = UUID.randomUUID().toString();
    }

    public FarmingChest( @NonNull String name, @NonNull String ownerUUID )
    {
        this();
        this.name = name;
        this.ownerUUID = ownerUUID;
    }

    /**
     * @return the location of the placed chest, or null if it is not placed (or its world is not loaded)
     */
    public Location determineSpigotLocationOfPlacedChest()
    {
        return this.farmingChestBlock == null ? null : this.farmingChestBlock.toLocation();
    }

    @JsonIgnore
    public boolean isPlaced()
    {
        return this.farmingChestBlock != null;
    }

    public void configureFarmingChestBlockFromSpigotBlock( Block block )
    {
        this.farmingChestBlock = new PlacedItemBlock( block );
    }

    public void clearLocationOfPlacedChest()
    {
        this.farmingChestBlock = null;
    }

    /**
     * @return the text shown on the item and as the chest's title, e.g. "Farming Chest: north-field"
     */
    @JsonIgnore
    public String getDisplayName()
    {
        return MinecraftEmpiresConstants.FARMING_CHEST + ": " + this.name;
    }

    /**
     * Builds the chest item a player holds and places, tagged with this chest's UUID.
     */
    @JsonIgnore
    public ItemStack getSpigotItemStack()
    {
        ItemStack itemStack = new ItemStack( Material.CHEST, 1 );

        ItemMeta meta = itemStack.getItemMeta();
        meta.setItemName( MinecraftEmpiresConstants.FARMING_CHEST );
        meta.setDisplayName( getDisplayName() );
        meta.setLore( List.of( "Pair a Farmer with this chest:", "/empire-cmd pair <farmer> " + this.name ) );
        meta.getPersistentDataContainer().set(
                NamespacedKey.minecraft( MinecraftEmpiresConstants.FARMING_CHEST_UUID_FIELD ),
                PersistentDataType.STRING,
                this.uuid
        );
        itemStack.setItemMeta( meta );

        return itemStack;
    }

    public String getUuid()
    {
        return uuid;
    }

    public void setUuid( @NonNull String uuid )
    {
        this.uuid = uuid;
    }

    public String getName()
    {
        return name;
    }

    public void setName( String name )
    {
        this.name = name;
    }

    public String getOwnerUUID()
    {
        return ownerUUID;
    }

    public void setOwnerUUID( String ownerUUID )
    {
        this.ownerUUID = ownerUUID;
    }

    public PlacedItemBlock getFarmingChestBlock()
    {
        return farmingChestBlock;
    }

    public void setFarmingChestBlock( PlacedItemBlock farmingChestBlock )
    {
        this.farmingChestBlock = farmingChestBlock;
    }

    @Override
    public boolean equals( Object o )
    {
        if ( this == o ) return true;
        if ( o == null || getClass() != o.getClass() ) return false;

        FarmingChest that = (FarmingChest) o;
        return Objects.equals( uuid, that.uuid );
    }

    @Override
    public int hashCode()
    {
        return Objects.hashCode( uuid );
    }
}
