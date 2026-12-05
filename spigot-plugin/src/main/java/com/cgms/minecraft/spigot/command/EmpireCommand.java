/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.command;

import com.cgms.minecraft.spigot.exception.UniqueConstraintException;
import com.cgms.minecraft.spigot.database.EmpireFacade;
import com.cgms.minecraft.spigot.empire.Empire;
import com.cgms.minecraft.spigot.empire.EmpireLeaderEntityType;
import com.cgms.minecraft.spigot.empire.EmpireNPC;
import com.cgms.minecraft.spigot.item.EmpireItemNames;
import com.cgms.minecraft.spigot.item.FarmingChest;
import com.cgms.minecraft.spigot.item.FarmingChestManager;
import com.cgms.minecraft.spigot.item.NpcBed;
import com.cgms.minecraft.spigot.item.NpcBedManager;
import com.cgms.minecraft.spigot.npc.NpcBedTrait;
import com.cgms.minecraft.spigot.npc.OwnedNpcs;
import com.cgms.minecraft.spigot.npc.FarmerTrait;
import com.cgms.minecraft.spigot.plugin.NpcType;
import net.citizensnpcs.api.npc.NPC;
import org.bukkit.Location;
import org.apache.commons.text.StringEscapeUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EmpireCommand implements CommandExecutor
{
    private static final Logger LOGGER = LoggerFactory.getLogger( EmpireCommand.class.getName() );

    @Override
    public boolean onCommand( CommandSender sender, Command command, String label, String[] args )
    {
        EmpireFacade empireFacade = EmpireFacade.getInstance();
        Player player = (Player) sender;
        Empire empire = new Empire();

        if (!(sender instanceof Player ) )
        {
            sender.sendMessage("Only players can use this command.");
            LOGGER.debug( "Command sender is not a player." );
            return true;
        }

        if ( args.length == 0 )
        {
            player.sendMessage("Uhhmmm ... The command was empty. Nothing to see here. Move along.");
            return true;
        }

        try
        {
            if ( args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.CREATE_COMMAND ) )
            {
                if ( args[ 1 ] == null )
                {
                    player.sendMessage( "Empire name cannot be null. Please provide a valid empire name." );
                    return true;
                }

                empire.setName( StringEscapeUtils.escapeJava( args[ 1 ] ) );
                empire.setLeaderUUID( player.getUniqueId().toString() );
                empire.setLeaderName( player.getName() );
                empire.setLeaderType( EmpireLeaderEntityType.HUMAN_PLAYER );
                empireFacade.create( empire );

                LOGGER.debug( "Created Empire: " + empire.getName() );
                player.sendMessage( "Empire created successfully." );
            }
            else if ( args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.RENAME_COMMAND ) )
            {
                empire = empireFacade.findByPlayerUUID( player.getUniqueId().toString() );
                empire.setName( StringEscapeUtils.escapeJava( args[ 1 ] ) );
                empireFacade.update( empire );

                player.sendMessage( "Empire renamed successfully to: " + empire.getName() + "." );

            } else if ( args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.FARMING_CHEST_COMMAND ) )
            {
                createFarmingChest( player, args );

            } else if ( args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.PAIR_COMMAND ) )
            {
                pairFarmerWithChest( player, args );

            } else if ( args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.BED_COMMAND ) )
            {
                createNpcBed( player, args );

            } else if ( args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.PAIR_BED_COMMAND ) )
            {
                pairNpcWithBed( player, args );

            } else if ( args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.NPCS_COMMAND ) )
            {
                listNpcs( player, args );

            } else
            {
                player.sendMessage( "Empire command not found. Better luck next time." );
            }


            return true;

        } catch ( UniqueConstraintException e )
        {
            player.sendMessage( "An empire with that name already exists or you already own an empire (you can only own one empire)." );
            return true;
        }
    }

    /**
     * /empire-cmd farming-chest &lt;name&gt; : gives the player a new, named Farming Chest.
     * <p>
     * If the name is one of the player's farmers, the chest is paired with that farmer straight away. If the player
     * already has a chest with that name, the farmer is paired with it instead of a second one being made.
     */
    private void createFarmingChest( Player player, String[] args )
    {
        if ( args.length < 2 || !EmpireItemNames.isValid( args[ 1 ] ) )
        {
            player.sendMessage( "Usage: /empire-cmd " + EmpireCommandOptions.FARMING_CHEST_COMMAND
                    + " <name>  (" + EmpireItemNames.RULES + ")" );
            return;
        }

        FarmingChestManager farmingChestManager = FarmingChestManager.getInstance();
        String ownerUUID = player.getUniqueId().toString();
        EmpireNPC namesakeFarmer = OwnedNpcs.findByName( player, args[ 1 ], NpcType.FARMER );

        FarmingChest existing = farmingChestManager.retrieveFarmingChestByOwnerAndName( ownerUUID, args[ 1 ] );
        if ( existing != null )
        {
            if ( namesakeFarmer == null )
            {
                player.sendMessage( "You already have a Farming Chest named " + args[ 1 ] + "." );
            } else
            {
                pairFarmer( player, namesakeFarmer, existing );
            }
            return;
        }

        FarmingChest farmingChest = new FarmingChest( args[ 1 ], ownerUUID );
        farmingChestManager.updateFarmingChestMappings( farmingChest );

        ItemStack itemStack = farmingChest.getSpigotItemStack();
        player.getInventory().addItem( itemStack ).values()
                .forEach( leftover -> player.getWorld().dropItemNaturally( player.getLocation(), leftover ) );

        LOGGER.debug( "Created Farming Chest {} ({}) for {}.", farmingChest.getName(), farmingChest.getUuid(), player.getName() );
        player.sendMessage( "You received " + farmingChest.getDisplayName() + ". Place it beside your farmland." );

        if ( namesakeFarmer != null )
        {
            pairFarmer( player, namesakeFarmer, farmingChest );
        }
    }

    /**
     * /empire-cmd pair &lt;farmer&gt; &lt;chest&gt; : pairs one of the player's farmers with one of their Farming Chests.
     */
    private void pairFarmerWithChest( Player player, String[] args )
    {
        if ( args.length < 3 )
        {
            player.sendMessage( "Usage: /empire-cmd " + EmpireCommandOptions.PAIR_COMMAND + " <farmer-name> <chest-name>" );
            return;
        }

        EmpireNPC farmerRecord = OwnedNpcs.findByName( player, args[ 1 ], NpcType.FARMER );
        if ( farmerRecord == null )
        {
            player.sendMessage( "You don't have a farmer named " + args[ 1 ] + "." );
            return;
        }

        FarmingChest farmingChest = FarmingChestManager.getInstance()
                .retrieveFarmingChestByOwnerAndName( player.getUniqueId().toString(), args[ 2 ] );
        if ( farmingChest == null )
        {
            player.sendMessage( "You don't have a Farming Chest named " + args[ 2 ] + "." );
            return;
        }

        pairFarmer( player, farmerRecord, farmingChest );
    }

    private void pairFarmer( Player player, EmpireNPC farmerRecord, FarmingChest farmingChest )
    {
        NPC farmer = farmerRecord.getNpc();
        FarmerTrait farmerTrait = farmer.getOrAddTrait( FarmerTrait.class );
        farmerTrait.pairWith( farmingChest );

        LOGGER.debug( "Paired farmer {} with Farming Chest {} ({}).", farmerRecord.getName(), farmingChest.getName(), farmingChest.getUuid() );

        Location chestLocation = farmingChest.determineSpigotLocationOfPlacedChest();
        if ( chestLocation == null )
        {
            player.sendMessage( farmerRecord.getName() + " is paired with Farming Chest " + farmingChest.getName()
                    + ". It will start farming once the chest is placed." );
        } else
        {
            player.sendMessage( farmerRecord.getName() + " is paired with Farming Chest " + farmingChest.getName()
                    + " and will tend crops within " + farmerTrait.getFarmRadius() + " blocks of "
                    + chestLocation.getBlockX() + ", " + chestLocation.getBlockY() + ", " + chestLocation.getBlockZ() + "." );
        }
    }

    /**
     * /empire-cmd bed &lt;name&gt; : gives the player a new, named NPC Bed.
     * <p>
     * If the name is one of the player's NPCs, the bed is paired with that NPC straight away. If the player already
     * has a bed with that name, the NPC is paired with it instead of a second one being made.
     */
    private void createNpcBed( Player player, String[] args )
    {
        if ( args.length < 2 || !EmpireItemNames.isValid( args[ 1 ] ) )
        {
            player.sendMessage( "Usage: /empire-cmd " + EmpireCommandOptions.BED_COMMAND
                    + " <name>  (" + EmpireItemNames.RULES + ")" );
            return;
        }

        NpcBedManager npcBedManager = NpcBedManager.getInstance();
        String ownerUUID = player.getUniqueId().toString();
        EmpireNPC namesakeNpc = OwnedNpcs.findByName( player, args[ 1 ], null );

        NpcBed existing = npcBedManager.retrieveNpcBedByOwnerAndName( ownerUUID, args[ 1 ] );
        if ( existing != null )
        {
            if ( namesakeNpc == null )
            {
                player.sendMessage( "You already have an NPC Bed named " + args[ 1 ] + "." );
            } else
            {
                pairBed( player, namesakeNpc, existing );
            }
            return;
        }

        NpcBed npcBed = new NpcBed( args[ 1 ], ownerUUID );
        npcBedManager.updateNpcBedMappings( npcBed );

        player.getInventory().addItem( npcBed.getSpigotItemStack() ).values()
                .forEach( leftover -> player.getWorld().dropItemNaturally( player.getLocation(), leftover ) );

        LOGGER.debug( "Created NPC Bed {} ({}) for {}.", npcBed.getName(), npcBed.getUuid(), player.getName() );
        player.sendMessage( "You received " + npcBed.getDisplayName() + "." );

        if ( namesakeNpc != null )
        {
            pairBed( player, namesakeNpc, npcBed );
        }
    }

    /**
     * /empire-cmd pair-bed &lt;npc&gt; &lt;bed&gt; : pairs one of the player's NPCs with one of their NPC Beds. The NPC sleeps
     * there at night. A bed belongs to one NPC at a time, and an NPC has one bed.
     */
    private void pairNpcWithBed( Player player, String[] args )
    {
        if ( args.length < 3 )
        {
            player.sendMessage( "Usage: /empire-cmd " + EmpireCommandOptions.PAIR_BED_COMMAND + " <npc-name> <bed-name>" );
            return;
        }

        EmpireNPC ownedRecord = OwnedNpcs.findByName( player, args[ 1 ], null );
        if ( ownedRecord == null )
        {
            player.sendMessage( "You don't have an NPC named " + args[ 1 ] + "." );
            return;
        }

        NpcBed npcBed = NpcBedManager.getInstance().retrieveNpcBedByOwnerAndName( player.getUniqueId().toString(), args[ 2 ] );
        if ( npcBed == null )
        {
            player.sendMessage( "You don't have an NPC Bed named " + args[ 2 ] + "." );
            return;
        }

        pairBed( player, ownedRecord, npcBed );
    }

    private void pairBed( Player player, EmpireNPC npcRecord, NpcBed npcBed )
    {
        npcRecord.getNpc().getOrAddTrait( NpcBedTrait.class ).pairWith( npcBed );

        LOGGER.debug( "Paired NPC {} with NPC Bed {} ({}).", npcRecord.getName(), npcBed.getName(), npcBed.getUuid() );

        player.sendMessage( npcRecord.getName() + " will sleep in NPC Bed " + npcBed.getName() + " at night"
                + ( npcBed.isPlaced() ? "." : " once the bed is placed." ) );
    }

    /**
     * /empire-cmd npcs [type] : lists the player's NPCs, optionally only one type, with buttons to copy their names or
     * start a pairing command.
     */
    private void listNpcs( Player player, String[] args )
    {
        NpcType npcType = null;
        if ( args.length >= 2 )
        {
            npcType = NpcType.fromCommandName( args[ 1 ] );
            if ( npcType == null )
            {
                player.sendMessage( "Unknown NPC type " + args[ 1 ] + ". Types: " + String.join( ", ", NpcType.commandNames() ) + "." );
                return;
            }
        }

        NpcListMessage.send( player, npcType );
    }
}
