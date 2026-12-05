/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.command;

import com.cgms.minecraft.spigot.empire.EmpireNPC;
import com.cgms.minecraft.spigot.item.FarmingChest;
import com.cgms.minecraft.spigot.item.FarmingChestManager;
import com.cgms.minecraft.spigot.item.NpcBed;
import com.cgms.minecraft.spigot.item.NpcBedManager;
import com.cgms.minecraft.spigot.npc.OwnedNpcs;
import com.cgms.minecraft.spigot.plugin.NpcType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

public class EmpireCommandTabCompleter implements TabCompleter
{
    @Override
    public List<String> onTabComplete( CommandSender sender, Command command, String label, String[] args )
    {
        if( args.length == 1 )
        {
            return startingWith( args[ 0 ], List.of(
                    EmpireCommandOptions.CREATE_COMMAND,
                    EmpireCommandOptions.RENAME_COMMAND,
                    EmpireCommandOptions.FARMING_CHEST_COMMAND,
                    EmpireCommandOptions.PAIR_COMMAND,
                    EmpireCommandOptions.BED_COMMAND,
                    EmpireCommandOptions.PAIR_BED_COMMAND,
                    EmpireCommandOptions.NPCS_COMMAND ) );
        }

        if ( args.length == 2 && args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.NPCS_COMMAND ) )
        {
            return startingWith( args[ 1 ], NpcType.commandNames() );
        }

        if ( sender instanceof Player player && args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.PAIR_COMMAND ) )
        {
            if ( args.length == 2 )
            {
                return startingWith( args[ 1 ], OwnedNpcs.findByType( player, NpcType.FARMER ).stream().map( EmpireNPC::getName ).toList() );
            }

            if ( args.length == 3 )
            {
                return startingWith( args[ 2 ], FarmingChestManager.getInstance()
                        .retrieveFarmingChestsByOwner( player.getUniqueId().toString() ).stream()
                        .map( FarmingChest::getName ).toList() );
            }
        }

        if ( sender instanceof Player player && args[ 0 ].equalsIgnoreCase( EmpireCommandOptions.PAIR_BED_COMMAND ) )
        {
            if ( args.length == 2 )
            {
                return startingWith( args[ 1 ], OwnedNpcs.find( player, OwnedNpcs::hasCommandFriendlyName ).stream()
                        .map( EmpireNPC::getName ).toList() );
            }

            if ( args.length == 3 )
            {
                return startingWith( args[ 2 ], NpcBedManager.getInstance()
                        .retrieveNpcBedsByOwner( player.getUniqueId().toString() ).stream()
                        .map( NpcBed::getName ).toList() );
            }
        }

        return List.of();
    }

    private static List<String> startingWith( String prefix, List<String> options )
    {
        String lowerPrefix = prefix.toLowerCase();
        return options.stream().filter( option -> option.toLowerCase().startsWith( lowerPrefix ) ).sorted().toList();
    }
}
