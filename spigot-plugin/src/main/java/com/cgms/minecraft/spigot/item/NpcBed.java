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
import org.bukkit.block.data.type.Bed;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A named bed that an NPC can be paired with (see {@code /empire-cmd pair-bed}). The NPC goes back to it at night to
 * sleep. It isn't tied to any one kind of NPC: any NPC with an {@code NpcBedTrait} can use it.
 * <p>
 * A bed is paired with at most one NPC at a time ({@link #getPairedNpcUuid()}). Like the Farming Chest, the item and
 * both halves of the placed bed carry this object's UUID in their persistent data
 * ({@link MinecraftEmpiresConstants#NPC_BED_UUID_FIELD}), and {@link NpcBedManager} saves every bed to disk so it
 * survives a restart.
 */
public class NpcBed implements Serializable
{
    private static final long serialVersionUID = 1L;
    private static final Material BED_MATERIAL = Material.RED_BED;

    private String uuid;
    private String name;
    private String ownerUUID;
    private String pairedNpcUuid;
    /** The foot half of the placed bed. */
    private PlacedItemBlock bedBlock;

    public NpcBed()
    {
        this.uuid = UUID.randomUUID().toString();
    }

    public NpcBed( @NonNull String name, @NonNull String ownerUUID )
    {
        this();
        this.name = name;
        this.ownerUUID = ownerUUID;
    }

    /**
     * @return the head half of the placed bed (where a sleeping NPC lies), or null if the bed is not placed, its
     * world or chunk is not loaded, or the block there is no longer a bed
     */
    @JsonIgnore
    public Block findHeadBlock()
    {
        Location footLocation = this.bedBlock == null ? null : this.bedBlock.toLocation();
        if ( footLocation == null
                || !footLocation.getWorld().isChunkLoaded( footLocation.getBlockX() >> 4, footLocation.getBlockZ() >> 4 ) )
        {
            return null;
        }

        Block foot = footLocation.getBlock();
        if ( !( foot.getBlockData() instanceof Bed bedData ) )
        {
            return null;
        }
        return bedData.getPart() == Bed.Part.HEAD ? foot : foot.getRelative( bedData.getFacing() );
    }

    @JsonIgnore
    public boolean isPlaced()
    {
        return this.bedBlock != null;
    }

    @JsonIgnore
    public boolean isPairedWith( UUID npcUuid )
    {
        return npcUuid != null && npcUuid.toString().equals( this.pairedNpcUuid );
    }

    public void configureBedBlockFromSpigotBlock( Block footBlock )
    {
        this.bedBlock = new PlacedItemBlock( footBlock );
    }

    public void clearLocationOfPlacedBed()
    {
        this.bedBlock = null;
    }

    /**
     * @return the text shown on the item, e.g. "NPC Bed: farmhouse-1"
     */
    @JsonIgnore
    public String getDisplayName()
    {
        return MinecraftEmpiresConstants.NPC_BED + ": " + this.name;
    }

    /**
     * Builds the bed item a player holds and places, tagged with this bed's UUID.
     */
    @JsonIgnore
    public ItemStack getSpigotItemStack()
    {
        ItemStack itemStack = new ItemStack( BED_MATERIAL, 1 );

        ItemMeta meta = itemStack.getItemMeta();
        meta.setItemName( MinecraftEmpiresConstants.NPC_BED );
        meta.setDisplayName( getDisplayName() );
        meta.setLore( List.of( "Pair an NPC with this bed:", "/empire-cmd pair-bed <npc> " + this.name ) );
        meta.getPersistentDataContainer().set(
                NamespacedKey.minecraft( MinecraftEmpiresConstants.NPC_BED_UUID_FIELD ),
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

    public String getPairedNpcUuid()
    {
        return pairedNpcUuid;
    }

    public void setPairedNpcUuid( String pairedNpcUuid )
    {
        this.pairedNpcUuid = pairedNpcUuid;
    }

    public PlacedItemBlock getBedBlock()
    {
        return bedBlock;
    }

    public void setBedBlock( PlacedItemBlock bedBlock )
    {
        this.bedBlock = bedBlock;
    }

    @Override
    public boolean equals( Object o )
    {
        if ( this == o ) return true;
        if ( o == null || getClass() != o.getClass() ) return false;

        NpcBed that = (NpcBed) o;
        return Objects.equals( uuid, that.uuid );
    }

    @Override
    public int hashCode()
    {
        return Objects.hashCode( uuid );
    }
}
