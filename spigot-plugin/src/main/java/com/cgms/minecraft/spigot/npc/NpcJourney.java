/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.npc;

import net.citizensnpcs.api.ai.PathfinderType;
import net.citizensnpcs.api.npc.NPC;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Vector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Walks an NPC to a destination that may be well over Citizens' pathfinding range, such as from a farmer's house to
 * its farm. Any trait can use it:
 * <pre>{@code
 * Status status = journey.update( destination, arriveWithin, ticksSinceLastCall );
 * if ( status == Status.WALKING ) return;   // still on the way
 * // ARRIVED or TELEPORTED: the NPC is at the destination
 * }</pre>
 * <ul>
 *     <li><b>Hops:</b> trips longer than {@value #HOP_BLOCKS} blocks are split into hops to open ground along the
 *     way, so Citizens' range and search limits never apply to the trip as a whole.</li>
 *     <li><b>Timeout:</b> the NPC gives up only when it hasn't got any closer for {@value #STUCK_TIMEOUT_TICKS}
 *     ticks, so a long walk isn't cut short while a stuck NPC still is.</li>
 *     <li><b>Teleport fallback:</b> an NPC that is stuck, or whose route runs into unloaded chunks, is teleported to
 *     the destination.</li>
 * </ul>
 * One journey uses the NPC's navigator, so only one journey (or other movement) per NPC should be active at a time.
 * <p>
 * NPCs that walk between buildings should also call {@link #allowThroughDoors(NPC)} when they spawn.
 */
public class NpcJourney
{
    public enum Status
    {
        /** On the way. Call {@link #update} again later. */
        WALKING,
        /** Walked there. */
        ARRIVED,
        /** Couldn't walk there, so it was teleported. */
        TELEPORTED
    }

    private static final Logger LOGGER = LoggerFactory.getLogger( NpcJourney.class );

    /** Longest single hop, in blocks. Well inside Citizens' default 100-block pathfinding range. */
    static final int HOP_BLOCKS = 40;
    /** If no open ground is found for a hop, try hops this much shorter... */
    private static final int HOP_STEP_BLOCKS = 10;
    /** ...down to this length. */
    private static final int MIN_HOP_BLOCKS = 10;
    /** Give up and teleport after this many ticks without getting closer. */
    static final int STUCK_TIMEOUT_TICKS = 15 * 20;
    /** Getting at least this much closer (in blocks) counts as progress. */
    private static final double PROGRESS_BLOCKS = 1.0;
    /** How far above and below the NPC to look for open ground at the end of a hop. */
    private static final int VERTICAL_SEARCH = 12;

    private final NPC npc;

    private Location destination;
    private double closestSoFar;
    private int ticksWithoutProgress;

    public NpcJourney( NPC npc )
    {
        this.npc = npc;
    }

    /**
     * Moves the journey along. Call it regularly (e.g. once a second) with the same destination; a different
     * destination starts a new journey.
     *
     * @param destination  where the NPC should end up (a spot it can stand on, see {@link #standingSpotNextTo})
     * @param arriveWithin how close (in blocks) counts as arrived
     * @param elapsedTicks ticks since the previous call
     * @return whether the NPC is still walking, has arrived, or was teleported
     */
    public Status update( Location destination, double arriveWithin, int elapsedTicks )
    {
        if ( !npc.isSpawned() )
        {
            return Status.WALKING;
        }

        Location here = npc.getEntity().getLocation();
        if ( here.getWorld() != destination.getWorld() )
        {
            return teleport( destination );
        }

        double distance = here.distance( destination );
        if ( this.destination == null || !this.destination.equals( destination ) )
        {
            LOGGER.debug( "NPC {} setting off for {} ({} blocks away)", npc.getId(), destination, Math.round( distance ) );
            this.destination = destination.clone();
            this.closestSoFar = distance;
            this.ticksWithoutProgress = 0;
        }

        if ( distance <= arriveWithin )
        {
            finish();
            return Status.ARRIVED;
        }

        if ( distance < closestSoFar - PROGRESS_BLOCKS )
        {
            closestSoFar = distance;
            ticksWithoutProgress = 0;
        } else
        {
            ticksWithoutProgress += elapsedTicks;
            if ( ticksWithoutProgress >= STUCK_TIMEOUT_TICKS )
            {
                LOGGER.debug( "NPC {} made no progress towards {}; teleporting it there", npc.getId(), destination );
                return teleport( destination );
            }
        }

        if ( !npc.getNavigator().isNavigating() )
        {
            Location waypoint = nextWaypoint( here, destination );
            if ( waypoint == null )
            {
                LOGGER.debug( "NPC {} route to {} runs into unloaded chunks; teleporting it there", npc.getId(), destination );
                return teleport( destination );
            }
            npc.getNavigator().setTarget( waypoint );
            // setTarget() resets the local parameters, so they have to be set afterwards.
            npc.getNavigator().getLocalParameters().distanceMargin( 1.0 );
        }
        return Status.WALKING;
    }

    /**
     * @return true while the NPC is on its way somewhere
     */
    public boolean isActive()
    {
        return destination != null;
    }

    /**
     * Abandons the journey. The navigator is stopped only if this journey was using it.
     */
    public void cancel()
    {
        boolean wasActive = isActive();
        destination = null;
        if ( wasActive && npc.isSpawned() )
        {
            npc.getNavigator().cancelNavigation();
        }
    }

    private void finish()
    {
        destination = null;
        npc.getNavigator().cancelNavigation();
    }

    private Status teleport( Location to )
    {
        finish();
        npc.teleport( to, PlayerTeleportEvent.TeleportCause.PLUGIN );
        return Status.TELEPORTED;
    }

    /**
     * @return the destination itself if it's within one hop, otherwise open ground up to {@value #HOP_BLOCKS} blocks
     * towards it; null if that ground is in an unloaded chunk
     */
    private static Location nextWaypoint( Location from, Location destination )
    {
        Vector toDestination = destination.toVector().subtract( from.toVector() ).setY( 0 );
        if ( toDestination.length() <= HOP_BLOCKS )
        {
            return destination;
        }

        World world = from.getWorld();
        Vector direction = toDestination.normalize();
        for ( int hop = HOP_BLOCKS; hop >= MIN_HOP_BLOCKS; hop -= HOP_STEP_BLOCKS )
        {
            Location ahead = from.clone().add( direction.clone().multiply( hop ) );
            if ( !world.isChunkLoaded( ahead.getBlockX() >> 4, ahead.getBlockZ() >> 4 ) )
            {
                return null;
            }

            Location ground = findGround( world, ahead.getBlockX(), ahead.getBlockZ(), from.getBlockY() );
            if ( ground != null )
            {
                return ground;
            }
        }

        // No open ground found ahead (e.g. open water): let the pathfinder try the destination directly. If it
        // can't, the no-progress timeout teleports the NPC.
        return destination;
    }

    /**
     * Finds a spot the NPC can stand on in the column at x/z: first near the NPC's own height (so it stays on the
     * same level in caves and buildings), then on the surface.
     */
    private static Location findGround( World world, int x, int z, int nearY )
    {
        for ( int dy = 0; dy <= VERTICAL_SEARCH; dy++ )
        {
            if ( canStandAt( world.getBlockAt( x, nearY + dy, z ) ) )
            {
                return center( world.getBlockAt( x, nearY + dy, z ) );
            }
            if ( dy > 0 && canStandAt( world.getBlockAt( x, nearY - dy, z ) ) )
            {
                return center( world.getBlockAt( x, nearY - dy, z ) );
            }
        }

        Block surface = world.getHighestBlockAt( x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES ).getRelative( BlockFace.UP );
        return canStandAt( surface ) ? center( surface ) : null;
    }

    /**
     * @param feet the block the NPC's feet would be in
     */
    private static boolean canStandAt( Block feet )
    {
        Block head = feet.getRelative( BlockFace.UP );
        Block below = feet.getRelative( BlockFace.DOWN );
        return feet.isPassable() && !feet.isLiquid()
                && head.isPassable() && !head.isLiquid()
                && below.getType().isSolid();
    }

    /**
     * Lets this NPC open (and close) doors on its way, e.g. into its house at night. Only this NPC is affected;
     * the server's Citizens config is left alone.
     * <p>
     * Citizens only opens doors with its own pathfinder, so this also switches the NPC from the server's default
     * (usually {@code MINECRAFT}) to {@code CITIZENS}. Neither setting is saved with the NPC, so call this every time
     * it spawns.
     */
    public static void allowThroughDoors( NPC npc )
    {
        npc.data().set( NPC.Metadata.PATHFINDER_OPEN_DOORS, true );
        npc.getNavigator().getDefaultParameters().pathfinderType( PathfinderType.CITIZENS );
    }

    /**
     * A solid block such as a chest or bed can't be walked into, so this finds an open spot beside it to walk to.
     *
     * @return the centre of a free block next to {@code block}, or of the block above it if there is none
     */
    public static Location standingSpotNextTo( Block block )
    {
        for ( BlockFace face : new BlockFace[]{ BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST } )
        {
            Block feet = block.getRelative( face );
            if ( canStandAt( feet ) )
            {
                return center( feet );
            }
        }
        return center( block.getRelative( BlockFace.UP ) );
    }

    private static Location center( Block block )
    {
        return block.getLocation().add( 0.5, 0, 0.5 );
    }
}
