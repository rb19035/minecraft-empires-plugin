/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.npc;

import com.cgms.minecraft.spigot.item.FarmingChest;
import com.cgms.minecraft.spigot.item.FarmingChestManager;
import net.citizensnpcs.api.persistence.Persist;
import net.citizensnpcs.api.trait.Trait;
import net.citizensnpcs.api.trait.TraitName;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.data.Ageable;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Citizens trait that turns an NPC into a farmer.
 * <p>
 * The farmer is paired with a {@link FarmingChest} ({@code /empire-cmd pair <farmer> <chest>}). It works the
 * farmland within {@code farmRadius} blocks of wherever that chest is placed:
 * <ol>
 *     <li>harvests crops that are fully grown, replanting each one straight away from the seeds it drops,</li>
 *     <li>plants seeds on any empty farmland,</li>
 *     <li>walks back to the chest to drop off its harvest and pick up more seeds.</li>
 * </ol>
 * A farmer that is away from its farm, e.g. in the morning after sleeping in a house some way off, first walks to the
 * chest using {@link NpcJourney}. An unpaired farmer, or one whose chest has been picked up, stands idle. A farmer paired with a bed (see
 * {@link NpcBedTrait}) stops work at night and goes to sleep. Supported crops are listed in
 * {@link FarmCrop}. Citizens saves the paired chest's UUID and the radius with the NPC.
 * Items the farmer is carrying are not saved: when it despawns they go into the chest (or are dropped if the chest
 * is full or missing).
 */
@TraitName( FarmerTrait.TRAIT_NAME )
public class FarmerTrait extends Trait
{
    public static final String TRAIT_NAME = "empires-farmer";
    public static final int DEFAULT_FARM_RADIUS = 8;

    private static final Logger LOGGER = LoggerFactory.getLogger( FarmerTrait.class );

    /** How often (in ticks) the farmer decides what to do next. */
    private static final int THINK_INTERVAL_TICKS = 20;
    /** How close (in blocks) the farmer has to be to a block to work on it. */
    private static final double REACH = 2.5;
    /** Give up on a target the farmer cannot reach after this many ticks. */
    private static final int TASK_TIMEOUT_TICKS = 20 * 20;
    /** How long (in ms) to ignore a block the farmer failed to reach. */
    private static final long UNREACHABLE_COOLDOWN_MS = 60_000;
    /** How far above and below the chest the farmer looks for crops. */
    private static final int VERTICAL_SCAN = 3;
    /** The farmer takes up to this many seeds from the chest per trip. */
    private static final int SEEDS_TO_CARRY = 64;
    /** Head back to the chest once the farmer carries this many harvested (non-seed) items. */
    private static final int DEPOSIT_THRESHOLD = 128;
    /** A farmer this many blocks beyond its farm's edge walks back to the chest before it starts work. */
    private static final int FARM_EDGE_MARGIN = 3;

    @Persist( "farmingChest" )
    private String farmingChestUuid;

    @Persist( "radius" )
    private int farmRadius = DEFAULT_FARM_RADIUS;

    private final Inventory carried = Bukkit.createInventory( null, 27 );
    private final Map<Location, Long> unreachableUntil = new HashMap<>();

    private Task task = Task.IDLE;
    private Block target;
    private int tickCounter;
    private int taskTicks;

    /** Where the paired chest is right now; looked up from {@link FarmingChestManager} each time the farmer thinks. */
    private Location chestLocation;

    /** The walk to work, e.g. from the farmer's house in the morning. */
    private NpcJourney commute;

    private enum Task
    {
        IDLE,
        HARVEST,
        PLANT,
        VISIT_CHEST
    }

    public FarmerTrait()
    {
        super( TRAIT_NAME );
    }

    /**
     * Pairs this farmer with a Farming Chest. The farmer drops whatever it was doing and starts working the land
     * around the new chest.
     */
    public void pairWith( FarmingChest farmingChest )
    {
        this.farmingChestUuid = farmingChest == null ? null : farmingChest.getUuid();
        if ( npc != null && npc.isSpawned() )
        {
            npc.getNavigator().cancelNavigation();
        }
        resetTask();
    }

    /**
     * @return the paired chest, or null if the farmer is not paired (or its chest no longer exists)
     */
    public FarmingChest getFarmingChest()
    {
        return farmingChestUuid == null ? null : FarmingChestManager.getInstance().retrieveFarmingChestByUUID( farmingChestUuid );
    }

    public int getFarmRadius()
    {
        return farmRadius;
    }

    public void setFarmRadius( int farmRadius )
    {
        this.farmRadius = Math.max( 1, farmRadius );
    }

    @Override
    public void run()
    {
        if ( !npc.isSpawned() )
        {
            return;
        }

        if ( ++tickCounter < THINK_INTERVAL_TICKS )
        {
            return;
        }
        tickCounter = 0;

        // At night a farmer with a bed goes to sleep; NpcBedTrait has the navigator until morning.
        NpcBedTrait bedTrait = npc.getTraitNullable( NpcBedTrait.class );
        if ( bedTrait != null && bedTrait.isResting() )
        {
            commute().cancel();
            resetTask();
            return;
        }

        Location currentChestLocation = resolveChestLocation();
        if ( currentChestLocation == null )
        {
            // Not paired, or the chest has been picked up: stop and wait.
            if ( task != Task.IDLE || commute().isActive() )
            {
                commute().cancel();
                npc.getNavigator().cancelNavigation();
                resetTask();
            }
            chestLocation = null;
            return;
        }

        if ( !currentChestLocation.equals( chestLocation ) )
        {
            // The chest was moved: start over at the new farm.
            commute().cancel();
            npc.getNavigator().cancelNavigation();
            resetTask();
            chestLocation = currentChestLocation;
        }

        if ( !chestLocation.getWorld().isChunkLoaded( chestLocation.getBlockX() >> 4, chestLocation.getBlockZ() >> 4 ) )
        {
            return;
        }

        if ( isAwayFromFarm() )
        {
            // e.g. just woken up in a house some way off: walk to the chest first (teleported there if the way is
            // blocked), rather than setting off for individual crops that are out of reach.
            resetTask();
            NpcJourney.Status status = commute().update(
                    NpcJourney.standingSpotNextTo( chestLocation.getBlock() ), REACH, THINK_INTERVAL_TICKS );
            if ( status == NpcJourney.Status.WALKING )
            {
                return;
            }
        } else if ( commute().isActive() )
        {
            // Made it to the edge of the farm: get straight to work.
            commute().cancel();
        }

        if ( task == Task.IDLE )
        {
            chooseTask();
        } else
        {
            continueTask();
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
        commute().cancel();
        npc.getNavigator().cancelNavigation();
        resetTask();
        chestLocation = resolveChestLocation();
        unloadCarriedItems();
    }

    private NpcJourney commute()
    {
        if ( commute == null )
        {
            commute = new NpcJourney( npc );
        }
        return commute;
    }

    /**
     * @return true if the farmer is beyond the edge of its farm (plus a small margin)
     */
    private boolean isAwayFromFarm()
    {
        Location here = npc.getEntity().getLocation();
        if ( here.getWorld() != chestLocation.getWorld() )
        {
            return true;
        }
        int edge = farmRadius + FARM_EDGE_MARGIN;
        return Math.abs( here.getBlockX() - chestLocation.getBlockX() ) > edge
                || Math.abs( here.getBlockZ() - chestLocation.getBlockZ() ) > edge
                || Math.abs( here.getBlockY() - chestLocation.getBlockY() ) > VERTICAL_SCAN + FARM_EDGE_MARGIN;
    }

    private Location resolveChestLocation()
    {
        FarmingChest farmingChest = getFarmingChest();
        Location location = farmingChest == null ? null : farmingChest.determineSpigotLocationOfPlacedChest();
        return location == null || location.getWorld() == null ? null : location;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Deciding what to do
    // ------------------------------------------------------------------------------------------------------------

    private void chooseTask()
    {
        pruneUnreachable();

        if ( countHarvest() >= DEPOSIT_THRESHOLD || carried.firstEmpty() == -1 )
        {
            startTask( Task.VISIT_CHEST, chestLocation.getBlock() );
            return;
        }

        Block matureCrop = findNearest( this::isMatureCrop );
        if ( matureCrop != null )
        {
            startTask( Task.HARVEST, matureCrop );
            return;
        }

        Block emptyFarmland = findNearest( this::isEmptyFarmland );
        if ( emptyFarmland != null )
        {
            if ( hasSeeds( carried ) )
            {
                startTask( Task.PLANT, emptyFarmland );
                return;
            }

            Inventory chest = getChestInventory();
            if ( chest != null && hasSeeds( chest ) )
            {
                startTask( Task.VISIT_CHEST, chestLocation.getBlock() );
                return;
            }
        }

        // Nothing left to do in the field: drop off whatever was harvested.
        if ( countHarvest() > 0 )
        {
            startTask( Task.VISIT_CHEST, chestLocation.getBlock() );
        }
    }

    private void startTask( Task newTask, Block newTarget )
    {
        task = newTask;
        target = newTarget;
        taskTicks = 0;

        LOGGER.debug( "Farmer {} starting {} at {}", npc.getId(), newTask, newTarget.getLocation() );

        if ( !isWithinReach( newTarget ) )
        {
            navigateTo( newTarget );
        }
    }

    private void continueTask()
    {
        taskTicks += THINK_INTERVAL_TICKS;

        if ( isWithinReach( target ) )
        {
            npc.getNavigator().cancelNavigation();
            performTask();
            resetTask();
            return;
        }

        if ( taskTicks >= TASK_TIMEOUT_TICKS )
        {
            LOGGER.debug( "Farmer {} could not reach {}; skipping it for a while", npc.getId(), target.getLocation() );
            npc.getNavigator().cancelNavigation();
            unreachableUntil.put( target.getLocation(), System.currentTimeMillis() + UNREACHABLE_COOLDOWN_MS );
            resetTask();
            return;
        }

        if ( !npc.getNavigator().isNavigating() )
        {
            navigateTo( target );
        }
    }

    private void resetTask()
    {
        task = Task.IDLE;
        target = null;
        taskTicks = 0;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Doing the work
    // ------------------------------------------------------------------------------------------------------------

    private void performTask()
    {
        switch ( task )
        {
            case HARVEST -> harvest( target );
            case PLANT -> plant( target );
            case VISIT_CHEST -> visitChest();
            default ->
            {
            }
        }
    }

    private void harvest( Block block )
    {
        // The crop may have been harvested or trampled since the farmer set off.
        if ( !isMatureCrop( block ) )
        {
            return;
        }

        FarmCrop crop = FarmCrop.fromCropBlock( block.getType() );

        for ( ItemStack drop : block.getDrops() )
        {
            addToCarried( drop );
        }
        block.setType( Material.AIR );

        // Replant straight away with one of the seeds that just dropped.
        if ( removeOne( carried, crop.getSeed() ) )
        {
            block.setType( crop.getCropBlock() );
        }
    }

    private void plant( Block block )
    {
        if ( !isEmptyFarmland( block ) )
        {
            return;
        }

        for ( ItemStack item : carried.getContents() )
        {
            if ( item == null )
            {
                continue;
            }

            FarmCrop crop = FarmCrop.fromSeed( item.getType() );
            if ( crop != null && removeOne( carried, item.getType() ) )
            {
                block.setType( crop.getCropBlock() );
                return;
            }
        }
    }

    private void visitChest()
    {
        Inventory chest = getChestInventory();
        if ( chest == null )
        {
            LOGGER.warn( "Farmer {} expected its Farming Chest at {} but there is no chest there",
                    npc.getId(), chestLocation );
            return;
        }

        // Drop off everything, seeds included...
        for ( int slot = 0; slot < carried.getSize(); slot++ )
        {
            ItemStack item = carried.getItem( slot );
            if ( item == null )
            {
                continue;
            }

            Map<Integer, ItemStack> leftover = chest.addItem( item );
            carried.setItem( slot, leftover.isEmpty() ? null : leftover.values().iterator().next() );
        }

        // ...then pick up a fresh supply of seeds.
        int needed = SEEDS_TO_CARRY;
        for ( int slot = 0; slot < chest.getSize() && needed > 0; slot++ )
        {
            ItemStack item = chest.getItem( slot );
            if ( item == null || FarmCrop.fromSeed( item.getType() ) == null )
            {
                continue;
            }

            int take = Math.min( needed, item.getAmount() );
            ItemStack taken = item.clone();
            taken.setAmount( take );

            Map<Integer, ItemStack> leftover = carried.addItem( taken );
            int actuallyTaken = take - leftover.values().stream().mapToInt( ItemStack::getAmount ).sum();

            item.setAmount( item.getAmount() - actuallyTaken );
            chest.setItem( slot, item.getAmount() > 0 ? item : null );
            needed -= actuallyTaken;

            if ( actuallyTaken < take )
            {
                break; // the farmer's pockets are full
            }
        }
    }

    private void unloadCarriedItems()
    {
        if ( carried.isEmpty() )
        {
            return;
        }

        Inventory chest = chestLocation == null ? null : getChestInventory();
        Location dropAt = npc.getEntity() != null ? npc.getEntity().getLocation() : chestLocation;

        for ( ItemStack item : carried.getContents() )
        {
            if ( item == null )
            {
                continue;
            }

            Map<Integer, ItemStack> leftover = chest != null ? chest.addItem( item ) : Map.of( 0, item );
            if ( dropAt != null && dropAt.getWorld() != null )
            {
                leftover.values().forEach( stack -> dropAt.getWorld().dropItemNaturally( dropAt, stack ) );
            }
        }
        carried.clear();
    }

    // ------------------------------------------------------------------------------------------------------------
    // Finding work
    // ------------------------------------------------------------------------------------------------------------

    private Block findNearest( Predicate<Block> matcher )
    {
        World world = chestLocation.getWorld();
        Location from = npc.getEntity().getLocation();
        long now = System.currentTimeMillis();

        Block closest = null;
        double closestDistance = Double.MAX_VALUE;

        for ( int x = -farmRadius; x <= farmRadius; x++ )
        {
            for ( int y = -VERTICAL_SCAN; y <= VERTICAL_SCAN; y++ )
            {
                for ( int z = -farmRadius; z <= farmRadius; z++ )
                {
                    Block block = world.getBlockAt(
                            chestLocation.getBlockX() + x, chestLocation.getBlockY() + y, chestLocation.getBlockZ() + z );

                    if ( !matcher.test( block ) )
                    {
                        continue;
                    }

                    Long skipUntil = unreachableUntil.get( block.getLocation() );
                    if ( skipUntil != null && skipUntil > now )
                    {
                        continue;
                    }

                    double distance = block.getLocation().distanceSquared( from );
                    if ( distance < closestDistance )
                    {
                        closest = block;
                        closestDistance = distance;
                    }
                }
            }
        }
        return closest;
    }

    private boolean isMatureCrop( Block block )
    {
        return FarmCrop.fromCropBlock( block.getType() ) != null
                && block.getBlockData() instanceof Ageable ageable
                && ageable.getAge() >= ageable.getMaximumAge();
    }

    private boolean isEmptyFarmland( Block block )
    {
        // "block" is the air block above the farmland, which is where the crop goes.
        return block.getType() == Material.AIR
                && block.getRelative( BlockFace.DOWN ).getType() == Material.FARMLAND;
    }

    private void pruneUnreachable()
    {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Location, Long>> it = unreachableUntil.entrySet().iterator();
        while ( it.hasNext() )
        {
            if ( it.next().getValue() <= now )
            {
                it.remove();
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Movement
    // ------------------------------------------------------------------------------------------------------------

    private void navigateTo( Block block )
    {
        Location destination = block.getType().isSolid()
                ? NpcJourney.standingSpotNextTo( block )
                : block.getLocation().add( 0.5, 0, 0.5 );
        npc.getNavigator().setTarget( destination );
        // setTarget() resets the local parameters, so they have to be set afterwards.
        npc.getNavigator().getLocalParameters().distanceMargin( 1.0 );
    }

    private boolean isWithinReach( Block block )
    {
        Location npcLocation = npc.getEntity().getLocation();
        Location blockCenter = block.getLocation().add( 0.5, 0.5, 0.5 );
        return npcLocation.getWorld() == blockCenter.getWorld()
                && npcLocation.distanceSquared( blockCenter ) <= REACH * REACH;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Inventory helpers
    // ------------------------------------------------------------------------------------------------------------

    private Inventory getChestInventory()
    {
        Block block = chestLocation.getBlock();
        BlockState state = block.getState();
        return state instanceof Container container ? container.getInventory() : null;
    }

    private void addToCarried( ItemStack item )
    {
        Map<Integer, ItemStack> leftover = carried.addItem( item );
        // Pockets full: leave the rest on the ground rather than lose it.
        leftover.values().forEach( stack ->
                npc.getEntity().getWorld().dropItemNaturally( npc.getEntity().getLocation(), stack ) );
    }

    private static boolean hasSeeds( Inventory inventory )
    {
        for ( ItemStack item : inventory.getContents() )
        {
            if ( item != null && FarmCrop.fromSeed( item.getType() ) != null )
            {
                return true;
            }
        }
        return false;
    }

    private static boolean removeOne( Inventory inventory, Material material )
    {
        return inventory.removeItem( new ItemStack( material, 1 ) ).isEmpty();
    }

    /**
     * Items the farmer should take back to the chest: anything that isn't a seed (wheat, beetroot), plus seeds
     * beyond what it needs for planting. Carrots and potatoes count as seeds, so this keeps a carrot or potato
     * farmer from holding on to its whole harvest.
     */
    private int countHarvest()
    {
        int nonSeeds = 0;
        int seeds = 0;
        for ( ItemStack item : carried.getContents() )
        {
            if ( item == null )
            {
                continue;
            }

            if ( FarmCrop.fromSeed( item.getType() ) == null )
            {
                nonSeeds += item.getAmount();
            } else
            {
                seeds += item.getAmount();
            }
        }
        return nonSeeds + Math.max( 0, seeds - SEEDS_TO_CARRY );
    }
}
