/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.item;

import com.cgms.minecraft.spigot.plugin.MinecraftEmpiresConstants;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.NonNull;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps track of every {@link FarmingChest} and saves them to {@code ./plugins/Empires/farmingChests.json}, the same
 * way {@link BellOfTeleportationManager} does for bells.
 */
public class FarmingChestManager
{
    private static final Logger LOGGER = LoggerFactory.getLogger( FarmingChestManager.class );
    private static final File FARMING_CHEST_JSON_FILE = new File( "./plugins/Empires/farmingChests.json" );
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .enable( SerializationFeature.INDENT_OUTPUT )
            .disable( DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES );
    private static final FarmingChestManager INSTANCE = new FarmingChestManager();

    private final Map<String, FarmingChest> uuidFarmingChestMap = new ConcurrentHashMap<>();

    private FarmingChestManager()
    {
        if ( FARMING_CHEST_JSON_FILE.exists() )
        {
            try
            {
                FarmingChests farmingChests = OBJECT_MAPPER.readValue( FARMING_CHEST_JSON_FILE, FarmingChests.class );
                if ( farmingChests.getChests() != null )
                {
                    for ( FarmingChest farmingChest : farmingChests.getChests() )
                    {
                        this.uuidFarmingChestMap.put( farmingChest.getUuid(), farmingChest );
                    }
                }

            } catch ( IOException e )
            {
                LOGGER.error( "Error could not load FarmingChest mappings: {}", e.getMessage() );
                throw new RuntimeException( e );
            }
        }
    }

    public static FarmingChestManager getInstance()
    {
        return INSTANCE;
    }

    public FarmingChest retrieveFarmingChestFromPersistentDataContainer( @NonNull PersistentDataContainer persistentDataContainer )
    {
        String uuid = persistentDataContainer.get(
                NamespacedKey.minecraft( MinecraftEmpiresConstants.FARMING_CHEST_UUID_FIELD ),
                PersistentDataType.STRING );

        return uuid == null ? null : this.retrieveFarmingChestByUUID( uuid );
    }

    public FarmingChest retrieveFarmingChestByUUID( @NonNull String uuid )
    {
        return this.uuidFarmingChestMap.get( uuid );
    }

    /**
     * @return the player's chest with this name (case-insensitive), or null if they don't have one
     */
    public FarmingChest retrieveFarmingChestByOwnerAndName( @NonNull String ownerUUID, @NonNull String name )
    {
        return this.uuidFarmingChestMap.values().stream()
                .filter( chest -> ownerUUID.equals( chest.getOwnerUUID() ) && name.equalsIgnoreCase( chest.getName() ) )
                .findFirst()
                .orElse( null );
    }

    public List<FarmingChest> retrieveFarmingChestsByOwner( @NonNull String ownerUUID )
    {
        return this.uuidFarmingChestMap.values().stream()
                .filter( chest -> ownerUUID.equals( chest.getOwnerUUID() ) )
                .toList();
    }

    public void updateFarmingChestMappings( FarmingChest... farmingChests )
    {
        for ( FarmingChest farmingChest : farmingChests )
        {
            if ( farmingChest.getUuid() != null )
            {
                this.uuidFarmingChestMap.put( farmingChest.getUuid(), farmingChest );
            }
        }

        this.saveFarmingChestMappingsToDisk();
    }

    private synchronized void saveFarmingChestMappingsToDisk()
    {
        try
        {
            FARMING_CHEST_JSON_FILE.getParentFile().mkdirs();
            FarmingChests farmingChests = new FarmingChests( this.uuidFarmingChestMap.values().stream().toList() );
            OBJECT_MAPPER.writeValue( FARMING_CHEST_JSON_FILE, farmingChests );

        } catch ( IOException e )
        {
            LOGGER.error( "Error saving FarmingChest mappings to disk: {}", e.getMessage() );
            throw new RuntimeException( e );
        }
    }
}
