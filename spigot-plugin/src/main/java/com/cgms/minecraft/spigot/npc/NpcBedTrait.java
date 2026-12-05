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
import org.bukkit.entity.Villager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Citizens trait that gives any NPC a home bed: at night the NPC walks to its paired {@link NpcBed} and sleeps there,
 * and at dawn it wakes up. The bed can be any distance away: the walk uses {@link NpcJourney}, which goes in hops and
 * teleports the NPC home if it gets stuck.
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

    @Persist( "bed" )
    private String npcBedUuid;

    private int tickCounter;
    private boolean sleeping;
    /** The walk home; it may be a long way from where the NPC works. */
    private NpcJourney journey;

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
            if ( sleeping || journey().isActive() )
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

        // Bedtime: walk home (or be teleported there if the way is blocked), then lie down.
        NpcJourney.Status status = journey().update( NpcJourney.standingSpotNextTo( head ), 1.5, CHECK_INTERVAL_TICKS );
        if ( status != NpcJourney.Status.WALKING )
        {
            lieDown( head );
        }
    }

    @Override
    public void onSpawn()
    {
        // Lets the NPC through doors, e.g. into its house at night.
        NpcJourney.allowThroughDoors( npc );
    }

    @Override
    public void onDespawn()
    {
        journey().cancel();
        sleeping = false;
    }

    private void lieDown( Block head )
    {
        journey().cancel();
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
        journey().cancel();
        sleeping = false;
    }

    private NpcJourney journey()
    {
        if ( journey == null )
        {
            journey = new NpcJourney( npc );
        }
        return journey;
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

    private boolean isWithinReach( Block block )
    {
        Location npcLocation = npc.getEntity().getLocation();
        Location blockCenter = block.getLocation().add( 0.5, 0.5, 0.5 );
        return npcLocation.getWorld() == blockCenter.getWorld()
                && npcLocation.distanceSquared( blockCenter ) <= REACH * REACH;
    }
}
