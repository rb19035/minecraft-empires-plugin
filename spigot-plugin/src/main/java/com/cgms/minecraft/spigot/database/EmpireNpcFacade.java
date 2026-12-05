/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.database;

import com.cgms.minecraft.spigot.empire.Empire;
import com.cgms.minecraft.spigot.empire.EmpireNPC;
import com.cgms.minecraft.spigot.plugin.EntityType;
import com.cgms.minecraft.spigot.plugin.NpcType;
import org.apache.commons.text.StringEscapeUtils;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The empire_npc table: one row per NPC an empire owns, keyed by the Citizens NPC's UUID. This is the plugin's own
 * record of each NPC's name, type and empire, so it doesn't depend on how Citizens or Spigot store them.
 * <p>
 * Rows are cached by UUID; listeners look NPCs up on every spawn and death.
 */
public class EmpireNpcFacade extends DatabaseFacade<EmpireNPC>
{
    private static final Logger LOGGER = org.slf4j.LoggerFactory.getLogger( EmpireNpcFacade.class );
    private static final EmpireNpcFacade INSTANCE = new EmpireNpcFacade();
    private static final Map<String, EmpireNPC> EMPIRE_NPC_BY_UUID_CACHE = new ConcurrentHashMap<>();


    private EmpireNpcFacade()
    {
        initEmpireNpcTable();
    }

    public static EmpireNpcFacade getInstance()
    {
        return INSTANCE;
    }

    @Override
    public void create( @NonNull EmpireNPC object )
    {
        try ( PreparedStatement statement = DATABASE_CONNECTION.prepareStatement( INSERT_EMPIRE_NPC_SQL, Statement.RETURN_GENERATED_KEYS ) )
        {
            statement.setString( 1, StringEscapeUtils.escapeJava( object.getName() ) );
            statement.setString( 2, object.getEntityType().name() );
            statement.setString( 3, object.getNpcType().name() );
            statement.setInt( 4, object.getEmpire().getId() );
            statement.setString( 5, object.getUuid() );
            statement.executeUpdate();

            try ( ResultSet generatedKeys = statement.getGeneratedKeys() )
            {
                if ( generatedKeys.next() )
                {
                    object.setId( generatedKeys.getInt( 1 ) );
                    LOGGER.debug( "Generated ID for Empire NPC: {}", object.getId() );
                }
            }

            EMPIRE_NPC_BY_UUID_CACHE.put( object.getUuid(), object );
        }
        catch ( SQLException e )
        {
            LOGGER.error( "Failed to create empire npc", e );
            throw new RuntimeException( e );
        }
    }

    /**
     * Saves the NPC's name (the only column that can change).
     */
    @Override
    public void update( @NonNull EmpireNPC object )
    {
        try ( PreparedStatement statement = DATABASE_CONNECTION.prepareStatement( UPDATE_EMPIRE_NPC_NAME_SQL ) )
        {
            statement.setString( 1, StringEscapeUtils.escapeJava( object.getName() ) );
            statement.setString( 2, object.getUuid() );
            statement.executeUpdate();

            EMPIRE_NPC_BY_UUID_CACHE.put( object.getUuid(), object );

            LOGGER.debug( "Updated Empire NPC {}: {}", object.getUuid(), object.getName() );

        }  catch ( SQLException e )
        {
            LOGGER.error( "Failed to update empire npc", e );
            throw new RuntimeException( e );
        }
    }

    @Override
    public void delete( @NonNull EmpireNPC object )
    {
        deleteByUuid( object.getUuid() );
    }

    /**
     * Deletes the row for this Citizens NPC UUID, if there is one.
     */
    public void deleteByUuid( @NonNull String uuid )
    {
        try ( PreparedStatement statement = DATABASE_CONNECTION.prepareStatement( DELETE_EMPIRE_NPC_BY_UUID_SQL ) )
        {
            statement.setString( 1, uuid );
            int deleted = statement.executeUpdate();
            EMPIRE_NPC_BY_UUID_CACHE.remove( uuid );

            LOGGER.debug( "Deleted {} Empire NPC row(s) for {}.", deleted, uuid );

        } catch ( SQLException e )
        {
            LOGGER.error( "Failed to delete empire npc {}", uuid, e );
            throw new RuntimeException( e );
        }
    }

    @Override
    public EmpireNPC findById( int id )
    {
        List<EmpireNPC> found = query( SELECT_EMPIRE_NPC_BY_ID_SQL, statement -> statement.setInt( 1, id ), null );
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * Names are only unique within an empire; prefer {@link #findByEmpire(Empire)}.
     *
     * @return the first NPC with this name, or null
     */
    @Override
    public EmpireNPC findByName( @NonNull String name )
    {
        List<EmpireNPC> found = query( SELECT_EMPIRE_NPC_BY_NAME_SQL,
                statement -> statement.setString( 1, StringEscapeUtils.escapeJava( name ) ), null );
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * @return the empire NPC with this Citizens NPC UUID, or null if it isn't an empire NPC
     */
    public EmpireNPC findByUuid( @NonNull String uuid )
    {
        EmpireNPC cached = EMPIRE_NPC_BY_UUID_CACHE.get( uuid );
        if ( cached != null )
        {
            return cached;
        }

        List<EmpireNPC> found = query( SELECT_EMPIRE_NPC_BY_UUID_SQL, statement -> statement.setString( 1, uuid ), null );
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * @return every NPC the empire owns, oldest first
     */
    public List<EmpireNPC> findByEmpire( @NonNull Empire empire )
    {
        return query( SELECT_EMPIRE_NPCS_BY_EMPIRE_SQL, statement -> statement.setInt( 1, empire.getId() ), empire );
    }

    @FunctionalInterface
    private interface StatementBinder
    {
        void bind( PreparedStatement statement ) throws SQLException;
    }

    /**
     * Runs a SELECT on empire_npc and caches the rows. The returned NPCs have no Citizens {@code NPC} attached.
     *
     * @param empire the empire every row belongs to, if known; otherwise each row's empire is looked up by id
     */
    private List<EmpireNPC> query( String sql, StatementBinder binder, Empire empire )
    {
        List<EmpireNPC> npcs = new ArrayList<>();
        try ( PreparedStatement statement = DATABASE_CONNECTION.prepareStatement( sql ) )
        {
            binder.bind( statement );
            try ( ResultSet resultSet = statement.executeQuery() )
            {
                while ( resultSet.next() )
                {
                    EmpireNPC npc = new EmpireNPC();
                    npc.setId( resultSet.getInt( "id" ) );
                    npc.setName( StringEscapeUtils.unescapeJava( resultSet.getString( "name" ) ) );
                    npc.setEntityType( EntityType.valueOf( resultSet.getString( "entity_type" ) ) );
                    npc.setNpcType( NpcType.valueOf( resultSet.getString( "npc_type" ) ) );
                    npc.setUuid( resultSet.getString( "uuid" ) );
                    npc.setEmpire( empire != null ? empire : EmpireFacade.getInstance().findById( resultSet.getInt( "empire_id" ) ) );

                    EMPIRE_NPC_BY_UUID_CACHE.put( npc.getUuid(), npc );
                    npcs.add( npc );
                }
            }
        } catch ( SQLException e )
        {
            LOGGER.error( "Failed to load empire npcs", e );
            throw new RuntimeException( e );
        }
        return npcs;
    }

    private void initEmpireNpcTable()
    {
        try ( Statement s = DATABASE_CONNECTION.createStatement() )
        {
            s.executeUpdate( CREATE_EMPIRE_NPC_TABLE_SQL );
            s.executeUpdate( CREATE_EMPIRE_NPC_TABLE_NAME_INDEX_SQL );
            s.executeUpdate( CREATE_EMPIRE_NPC_TABLE_EMPIRE_INDEX_SQL );

        } catch ( SQLException e )
        {
            LOGGER.error( "Failed to create empire table", e );
            throw new RuntimeException( e );
        }
    }

    private static final String CREATE_EMPIRE_NPC_TABLE_SQL =
            "CREATE TABLE IF NOT EXISTS empire_npc (" +
            " id INTEGER PRIMARY KEY AUTOINCREMENT," +
            " name TEXT NOT NULL," +
            " entity_type TEXT NOT NULL," +
            " npc_type TEXT NOT NULL," +
            " empire_id INTEGER NOT NULL," +
            " uuid TEXT NOT NULL," +
            " FOREIGN KEY (empire_id) REFERENCES empire(id) ON DELETE CASCADE" +
            ");";

    private static final String CREATE_EMPIRE_NPC_TABLE_NAME_INDEX_SQL =
            "CREATE UNIQUE INDEX IF NOT EXISTS " +
            "empire_npc_uuid_index ON empire_npc (uuid);";

    private static final String CREATE_EMPIRE_NPC_TABLE_EMPIRE_INDEX_SQL =
            "CREATE INDEX IF NOT EXISTS " +
            "empire_npc_empire_index ON empire_npc (empire_id);";

    private static final String INSERT_EMPIRE_NPC_SQL =
            "INSERT INTO empire_npc (name, entity_type, npc_type, empire_id, uuid) " +
            "VALUES (?, ?, ?, ?, ?)";

    private static final String UPDATE_EMPIRE_NPC_NAME_SQL = "UPDATE empire_npc SET name = ? WHERE uuid = ?";
    private static final String DELETE_EMPIRE_NPC_BY_UUID_SQL = "DELETE FROM empire_npc WHERE uuid = ?";
    private static final String SELECT_EMPIRE_NPC_BY_ID_SQL = "SELECT * FROM empire_npc WHERE id = ?";
    private static final String SELECT_EMPIRE_NPC_BY_NAME_SQL = "SELECT * FROM empire_npc WHERE name = ?";
    private static final String SELECT_EMPIRE_NPC_BY_UUID_SQL = "SELECT * FROM empire_npc WHERE uuid = ?";
    private static final String SELECT_EMPIRE_NPCS_BY_EMPIRE_SQL = "SELECT * FROM empire_npc WHERE empire_id = ? ORDER BY id";
}
