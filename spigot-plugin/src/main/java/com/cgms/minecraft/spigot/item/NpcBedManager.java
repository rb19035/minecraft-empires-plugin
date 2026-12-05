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
 * Keeps track of every {@link NpcBed} and saves them to {@code ./plugins/Empires/npcBeds.json}, the same
 * way {@link FarmingChestManager} does for Farming Chests.
 */
public class NpcBedManager
{
    private static final Logger LOGGER = LoggerFactory.getLogger( NpcBedManager.class );
    private static final File NPC_BED_JSON_FILE = new File( "./plugins/Empires/npcBeds.json" );
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .enable( SerializationFeature.INDENT_OUTPUT )
            .disable( DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES );
    private static final NpcBedManager INSTANCE = new NpcBedManager();

    private final Map<String, NpcBed> uuidNpcBedMap = new ConcurrentHashMap<>();

    private NpcBedManager()
    {
        if ( NPC_BED_JSON_FILE.exists() )
        {
            try
            {
                NpcBeds npcBeds = OBJECT_MAPPER.readValue( NPC_BED_JSON_FILE, NpcBeds.class );
                if ( npcBeds.getBeds() != null )
                {
                    for ( NpcBed npcBed : npcBeds.getBeds() )
                    {
                        this.uuidNpcBedMap.put( npcBed.getUuid(), npcBed );
                    }
                }

            } catch ( IOException e )
            {
                LOGGER.error( "Error could not load NpcBed mappings: {}", e.getMessage() );
                throw new RuntimeException( e );
            }
        }
    }

    public static NpcBedManager getInstance()
    {
        return INSTANCE;
    }

    public NpcBed retrieveNpcBedFromPersistentDataContainer( @NonNull PersistentDataContainer persistentDataContainer )
    {
        String uuid = persistentDataContainer.get(
                NamespacedKey.minecraft( MinecraftEmpiresConstants.NPC_BED_UUID_FIELD ),
                PersistentDataType.STRING );

        return uuid == null ? null : this.retrieveNpcBedByUUID( uuid );
    }

    public NpcBed retrieveNpcBedByUUID( @NonNull String uuid )
    {
        return this.uuidNpcBedMap.get( uuid );
    }

    /**
     * @return the player's bed with this name (case-insensitive), or null if they don't have one
     */
    public NpcBed retrieveNpcBedByOwnerAndName( @NonNull String ownerUUID, @NonNull String name )
    {
        return this.uuidNpcBedMap.values().stream()
                .filter( bed -> ownerUUID.equals( bed.getOwnerUUID() ) && name.equalsIgnoreCase( bed.getName() ) )
                .findFirst()
                .orElse( null );
    }

    public List<NpcBed> retrieveNpcBedsByOwner( @NonNull String ownerUUID )
    {
        return this.uuidNpcBedMap.values().stream()
                .filter( bed -> ownerUUID.equals( bed.getOwnerUUID() ) )
                .toList();
    }

    /**
     * @return the beds currently paired with this NPC (normally at most one)
     */
    public List<NpcBed> retrieveNpcBedsPairedWith( @NonNull String npcUuid )
    {
        return this.uuidNpcBedMap.values().stream()
                .filter( bed -> npcUuid.equals( bed.getPairedNpcUuid() ) )
                .toList();
    }

    public void updateNpcBedMappings( NpcBed... npcBeds )
    {
        for ( NpcBed npcBed : npcBeds )
        {
            if ( npcBed.getUuid() != null )
            {
                this.uuidNpcBedMap.put( npcBed.getUuid(), npcBed );
            }
        }

        this.saveNpcBedMappingsToDisk();
    }

    private synchronized void saveNpcBedMappingsToDisk()
    {
        try
        {
            NPC_BED_JSON_FILE.getParentFile().mkdirs();
            NpcBeds npcBeds = new NpcBeds( this.uuidNpcBedMap.values().stream().toList() );
            OBJECT_MAPPER.writeValue( NPC_BED_JSON_FILE, npcBeds );

        } catch ( IOException e )
        {
            LOGGER.error( "Error saving NpcBed mappings to disk: {}", e.getMessage() );
            throw new RuntimeException( e );
        }
    }
}
