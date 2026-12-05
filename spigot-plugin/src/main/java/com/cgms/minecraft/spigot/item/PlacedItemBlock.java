/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.item;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.io.Serializable;
import java.util.Objects;

/**
 * Where a placed custom item block (a {@link FarmingChest}, an {@link NpcBed}, ...) is in the world.
 */
public class PlacedItemBlock implements Serializable
{
    private int locationX;
    private int locationY;
    private int locationZ;
    private String worldName;

    public PlacedItemBlock()
    {
    }

    public PlacedItemBlock( Block block )
    {
        this.locationX = block.getX();
        this.locationY = block.getY();
        this.locationZ = block.getZ();
        this.worldName = block.getWorld().getName();
    }

    /**
     * @return the location of the placed chest, or null if its world is not loaded
     */
    @JsonIgnore
    public Location toLocation()
    {
        World world = Bukkit.getWorld( this.worldName );
        return world == null ? null : new Location( world, this.locationX, this.locationY, this.locationZ );
    }

    public boolean isAt( Block block )
    {
        return block.getX() == this.locationX
                && block.getY() == this.locationY
                && block.getZ() == this.locationZ
                && block.getWorld().getName().equals( this.worldName );
    }

    public int getLocationX()
    {
        return locationX;
    }

    public void setLocationX( int locationX )
    {
        this.locationX = locationX;
    }

    public int getLocationY()
    {
        return locationY;
    }

    public void setLocationY( int locationY )
    {
        this.locationY = locationY;
    }

    public int getLocationZ()
    {
        return locationZ;
    }

    public void setLocationZ( int locationZ )
    {
        this.locationZ = locationZ;
    }

    public String getWorldName()
    {
        return worldName;
    }

    public void setWorldName( String worldName )
    {
        this.worldName = worldName;
    }

    @Override
    public boolean equals( Object o )
    {
        if ( this == o ) return true;
        if ( o == null || getClass() != o.getClass() ) return false;

        PlacedItemBlock that = (PlacedItemBlock) o;
        return locationX == that.locationX && locationY == that.locationY && locationZ == that.locationZ
                && Objects.equals( worldName, that.worldName );
    }

    @Override
    public int hashCode()
    {
        return Objects.hash( locationX, locationY, locationZ, worldName );
    }
}
