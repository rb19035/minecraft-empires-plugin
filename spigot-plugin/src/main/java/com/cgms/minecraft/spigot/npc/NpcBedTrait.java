/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.npc;

import com.cgms.minecraft.spigot.item.NpcBed;
import com.cgms.minecraft.spigot.item.NpcBedManager;
import net.citizensnpcs.api.persistence.Persist;
import net.citizensnpcs.api.trait.Trait;
import net.citizensnpcs.api.trait.TraitName;
import net.citizensnpcs.trait.SleepTrait;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Villager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Citizens trait that gives any NPC a home bed: at night the NPC walks to its paired {@link NpcBed} and sleeps there,
 * and at dawn it wakes up.
 * <p>
 * It isn't specific to farmers. Other traits that move the NPC around should check {@link #isResting()} and stand
 * down while it returns true, so the two don't fight over the navigator ({@link FarmerTrait} does this).
 * <p>
 * The paired bed's UUID is saved with the NPC by Citizens. The bed also records which NPC it belongs to, and this
 * trait ignores a bed that has since been paired with a different NPC.
 */
@TraitName( NpcBedTrait.TRAIT_NAME )
public class NpcBedTrait extends Trait
{
    public static final String TRAIT_NAME = "empires-bed";

    private static final Logger LOGGER = LoggerFactory.getLogger( NpcBedTrait.class );

    /** How often (in ticks) the NPC checks whether it's bedtime. */
    private static final int CHECK_INTERVAL_TICKS = 20;
    /** Vanilla lets players sleep from this time of day... */
    private static final long BEDTIME_START = 12542;
    /** ...until this time of day. */
    private static final long BEDTIME_END = 23460;
    /** How close (in blocks) to the bed the NPC must be to lie down. */
    private static final double REACH = 2.5;
    /** If the NPC still can't reach its bed after this many ticks, it is teleported there. */
    private static final int WALK_TIMEOUT_TICKS = 60 * 20;

    @Persist( "bed" )
    private String npcBedUuid;

    private int tickCounter;
    private boolean headingToBed;
    private int walkingTicks;
    private boolean sleeping;

    public NpcBedTrait()
    {
        super( TRAIT_NAME );
    }

    /**
     * Pairs this NPC with a bed. The bed is updated (and saved) to record its new owner, and any bed this NPC was
     * paired with before is released.
     */
    public void pairWith( NpcBed npcBed )
    {
        NpcBedManager npcBedManager = NpcBedManager.getInstance();
        String npcUuid = npc.getUniqueId().toString();

        for ( NpcBed previous : npcBedManager.retrieveNpcBedsPairedWith( npcUuid ) )
        {
            if ( !previous.equals( npcBed ) )
            {
                previous.setPairedNpcUuid( null );
                npcBedManager.updateNpcBedMappings( previous );
            }
        }

        if ( npcBed != null )
        {
            npcBed.setPairedNpcUuid( npcUuid );
            npcBedManager.updateNpcBedMappings( npcBed );
        }

        this.npcBedUuid = npcBed == null ? null : npcBed.getUuid();
        wakeUp();
    }

    /**
     * @return the paired bed, or null if there is none (or it has been given to another NPC)
     */
    public NpcBed getNpcBed()
    {
        if ( npcBedUuid == null )
        {
            return null;
        }
        NpcBed npcBed = NpcBedManager.getInstance().retrieveNpcBedByUUID( npcBedUuid );
        return npcBed != null && npcBed.isPairedWith( npc.getUniqueId() ) ? npcBed : null;
    }

    /**
     * @return true while it's night and the NPC has a placed bed to go to. Other traits should leave the NPC alone
     * while this is true.
     */
    public boolean isResting()
    {
        Block head = findBedHead();
        return head != null && isBedtime( head.getWorld() );
    }

    @Override
    public void run()
    {
        if ( !npc.isSpawned() )
        {
            return;
        }

        if ( ++tickCounter < CHECK_INTERVAL_TICKS )
        {
            return;
        }
        tickCounter = 0;

        Block head = findBedHead();
        if ( head == null || !isBedtime( head.getWorld() ) )
        {
            if ( sleeping || headingToBed )
            {
                wakeUp();
            }
            return;
        }

        if ( sleeping )
        {
            // Something (vanilla AI, damage) may have woken a villager up: lie down again on the next check.
            if ( npc.getEntity() instanceof Villager villager && !villager.isSleeping() )
            {
                sleeping = false;
            }
            return;
        }

        if ( isWithinReach( head ) )
        {
            lieDown( head );
            return;
        }

        if ( !headingToBed )
        {
            // Bedtime: take over the navigator from whatever the NPC was doing.
            LOGGER.debug( "NPC {} heading to bed at {}", npc.getId(), head.getLocation() );
            headingToBed = true;
            walkingTicks = 0;
            walkTo( head );
            return;
        }

        walkingTicks += CHECK_INTERVAL_TICKS;
        if ( walkingTicks >= WALK_TIMEOUT_TICKS )
        {
            LOGGER.debug( "NPC {} could not reach its bed; teleporting it there", npc.getId() );
            npc.getNavigator().cancelNavigation();
            npc.teleport( standingSpotNextTo( head ).add( 0.5, 0, 0.5 ),
                    org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN );
            lieDown( head );
            return;
        }

        if ( !npc.getNavigator().isNavigating() )
        {
            walkTo( head );
        }
    }

    @Override
    public void onDespawn()
    {
        headingToBed = false;
        sleeping = false;
    }

    private void lieDown( Block head )
    {
        npc.getNavigator().cancelNavigation();

        if ( npc.getEntity() instanceof Villager villager )
        {
            // Citizens' SleepTrait.setSleeping() always calls Villager.wakeup() first, and Spigot throws
            // IllegalStateException ("Cannot wakeup if not sleeping") when the villager is awake. So villagers are put
            // to bed directly, and any SleepTrait left over from earlier versions is removed.
            removeSleepTrait();
            if ( !villager.isSleeping() && !villager.sleep( head.getLocation() ) )
            {
                LOGGER.debug( "NPC {} could not lie down in its bed (occupied?); will retry", npc.getId() );
                return;
            }
        } else
        {
            npc.getOrAddTrait( SleepTrait.class ).setSleeping( head.getLocation() );
        }

        sleeping = true;
        headingToBed = false;
        LOGGER.debug( "NPC {} is asleep", npc.getId() );
    }

    private void wakeUp()
    {
        if ( npc.isSpawned() && npc.getEntity() instanceof Villager villager )
        {
            removeSleepTrait();
            if ( villager.isSleeping() )
            {
                villager.wakeup();
            }
        } else
        {
            SleepTrait sleepTrait = npc.getTraitNullable( SleepTrait.class );
            if ( sleepTrait != null && ( sleeping || sleepTrait.isSleeping() ) )
            {
                sleepTrait.setSleeping( null );
            }
        }
        if ( headingToBed && npc.isSpawned() )
        {
            npc.getNavigator().cancelNavigation();
        }
        sleeping = false;
        headingToBed = false;
        walkingTicks = 0;
    }

    private void removeSleepTrait()
    {
        if ( npc.hasTrait( SleepTrait.class ) )
        {
            npc.removeTrait( SleepTrait.class );
        }
    }

    private Block findBedHead()
    {
        NpcBed npcBed = getNpcBed();
        return npcBed == null ? null : npcBed.findHeadBlock();
    }

    private static boolean isBedtime( World world )
    {
        long time = world.getTime();
        return time >= BEDTIME_START && time <= BEDTIME_END;
    }

    private void walkTo( Block head )
    {
        npc.getNavigator().getLocalParameters().distanceMargin( 1.0 );
        npc.getNavigator().setTarget( standingSpotNextTo( head ).add( 0.5, 0, 0.5 ) );
    }

    /**
     * A bed is a solid block, so path to an open spot beside it.
     */
    private static Location standingSpotNextTo( Block bedHead )
    {
        for ( BlockFace face : new BlockFace[]{ BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST } )
        {
            Block feet = bedHead.getRelative( face );
            if ( feet.isPassable()
                    && feet.getRelative( BlockFace.UP ).isPassable()
                    && feet.getRelative( BlockFace.DOWN ).getType().isSolid() )
            {
                return feet.getLocation();
            }
        }
        return bedHead.getRelative( BlockFace.UP ).getLocation();
    }

    private boolean isWithinReach( Block block )
    {
        Location npcLocation = npc.getEntity().getLocation();
        Location blockCenter = block.getLocation().add( 0.5, 0.5, 0.5 );
        return npcLocation.getWorld() == blockCenter.getWorld()
                && npcLocation.distanceSquared( blockCenter ) <= REACH * REACH;
    }
}
