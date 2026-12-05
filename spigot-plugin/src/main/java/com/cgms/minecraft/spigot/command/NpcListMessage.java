/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.command;

import com.cgms.minecraft.spigot.empire.EmpireNPC;
import com.cgms.minecraft.spigot.item.FarmingChest;
import com.cgms.minecraft.spigot.item.NpcBed;
import com.cgms.minecraft.spigot.npc.FarmerTrait;
import com.cgms.minecraft.spigot.npc.NpcBedTrait;
import com.cgms.minecraft.spigot.npc.OwnedNpcs;
import com.cgms.minecraft.spigot.plugin.NpcType;
import lombok.NonNull;
import net.citizensnpcs.api.npc.NPC;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;

/**
 * Builds the chat output of {@code /empire-cmd npcs [type]}: one line per NPC the player owns, nearest first, with
 * buttons that copy the NPC's name or fill in a pairing command.
 */
public final class NpcListMessage
{
    /** Chat shows about ten lines at once, so longer lists are cut short and the player is told to filter. */
    static final int MAX_ENTRIES = 10;

    private NpcListMessage()
    {
    }

    /**
     * Sends the player the list of their NPCs, optionally only those of one type.
     *
     * @param npcType the type to list, or null for all types
     */
    public static void send( @NonNull Player player, NpcType npcType )
    {
        List<Entry> entries = OwnedNpcs.find( player, npc -> npcType == null || npc.getNpcType() == npcType ).stream()
                .map( npc -> new Entry( npc, distance( player, npc.getNpc() ) ) )
                .sorted( Comparator.comparingDouble( Entry::distance ) )
                .toList();

        String what = npcType == null ? "NPCs" : npcType.getDisplayName() + " NPCs";
        if ( entries.isEmpty() )
        {
            player.sendMessage( ChatColor.YELLOW + "You don't have any " + what + "." );
            return;
        }

        String shown = entries.size() > MAX_ENTRIES ? "showing the nearest " + MAX_ENTRIES + " of " + entries.size()
                : entries.size() + ( entries.size() == 1 ? " NPC" : " NPCs" ) + ", nearest first";
        player.sendMessage( ChatColor.GOLD + "Your " + what + ChatColor.GRAY + " (" + shown + ")" );

        entries.stream().limit( MAX_ENTRIES ).forEach( entry -> player.spigot().sendMessage( line( entry ) ) );

        if ( entries.size() > MAX_ENTRIES && npcType == null )
        {
            player.sendMessage( ChatColor.GRAY + "Filter by type: /empire-cmd " + EmpireCommandOptions.NPCS_COMMAND
                    + " <" + String.join( "|", NpcType.commandNames() ) + ">" );
        }
    }

    private static BaseComponent[] line( Entry entry )
    {
        NPC npc = entry.npc();
        String name = entry.name();
        boolean usable = OwnedNpcs.hasCommandFriendlyName( entry.empireNpc() );
        FarmingChest chest = entry.type() == NpcType.FARMER ? farmingChestOf( npc ) : null;
        NpcBed bed = bedOf( npc );

        ComponentBuilder builder = new ComponentBuilder( name ).color( usable ? ChatColor.WHITE : ChatColor.GRAY )
                .event( new HoverEvent( HoverEvent.Action.SHOW_TEXT, new Text( details( entry, chest, bed, usable ) ) ) );

        builder.append( " " + entry.type().getDisplayName(), ComponentBuilder.FormatRetention.NONE ).color( ChatColor.DARK_AQUA );
        builder.append( " " + formatDistance( entry.distance() ) ).color( ChatColor.GRAY );

        if ( entry.type() == NpcType.FARMER && chest == null )
        {
            builder.append( " no chest" ).color( ChatColor.RED );
        }

        if ( !usable )
        {
            // Spawned before NPCs got command-friendly names: nothing to copy or pair.
            builder.append( " (old name)" ).color( ChatColor.DARK_GRAY );
            return builder.create();
        }

        button( builder, "Copy", ChatColor.AQUA, new ClickEvent( ClickEvent.Action.COPY_TO_CLIPBOARD, name ),
                "Copy " + name + " to the clipboard" );

        if ( entry.type() == NpcType.FARMER )
        {
            button( builder, "Pair chest", ChatColor.GREEN,
                    suggest( EmpireCommandOptions.PAIR_COMMAND, name ), "Pair " + name + " with a Farming Chest" );
        }

        button( builder, "Pair bed", ChatColor.GREEN,
                suggest( EmpireCommandOptions.PAIR_BED_COMMAND, name ), "Pair " + name + " with an NPC Bed" );

        return builder.create();
    }

    private static void button( ComponentBuilder builder, String label, ChatColor color, ClickEvent click, String hover )
    {
        builder.append( " [" + label + "]", ComponentBuilder.FormatRetention.NONE ).color( color )
                .event( click )
                .event( new HoverEvent( HoverEvent.Action.SHOW_TEXT, new Text( hover ) ) );
    }

    /**
     * Fills the chat box with the pairing command, ending in a space so tab completion offers the chest or bed names.
     */
    private static ClickEvent suggest( String subcommand, String npcName )
    {
        return new ClickEvent( ClickEvent.Action.SUGGEST_COMMAND, "/empire-cmd " + subcommand + " " + npcName + " " );
    }

    private static String details( Entry entry, FarmingChest chest, NpcBed bed, boolean usable )
    {
        StringBuilder text = new StringBuilder( entry.type().getDisplayName() );

        Location location = locationOf( entry.npc() );
        if ( location != null && location.getWorld() != null )
        {
            text.append( "\nAt " ).append( location.getBlockX() ).append( ", " ).append( location.getBlockY() )
                    .append( ", " ).append( location.getBlockZ() ).append( " in " ).append( location.getWorld().getName() );
        }
        if ( !entry.npc().isSpawned() )
        {
            text.append( "\nNot spawned (unloaded or dead)" );
        }
        if ( entry.type() == NpcType.FARMER )
        {
            text.append( "\nFarming Chest: " ).append( chest == null ? "none" : chest.getName() );
        }
        text.append( "\nBed: " ).append( bed == null ? "none" : bed.getName() );
        if ( !usable )
        {
            text.append( "\nSpawned before NPCs got command-friendly names, so it can't be used in commands." );
        }
        return text.toString();
    }

    private static FarmingChest farmingChestOf( NPC npc )
    {
        FarmerTrait farmerTrait = npc.getTraitNullable( FarmerTrait.class );
        return farmerTrait == null ? null : farmerTrait.getFarmingChest();
    }

    private static NpcBed bedOf( NPC npc )
    {
        NpcBedTrait bedTrait = npc.getTraitNullable( NpcBedTrait.class );
        return bedTrait == null ? null : bedTrait.getNpcBed();
    }

    private static Location locationOf( NPC npc )
    {
        return npc.isSpawned() ? npc.getEntity().getLocation() : npc.getStoredLocation();
    }

    /**
     * @return the distance in blocks, or {@link Double#MAX_VALUE} if the NPC's location is unknown or in another world
     */
    private static double distance( Player player, NPC npc )
    {
        Location location = locationOf( npc );
        if ( location == null || location.getWorld() == null || !location.getWorld().equals( player.getWorld() ) )
        {
            return Double.MAX_VALUE;
        }
        return location.distance( player.getLocation() );
    }

    private static String formatDistance( double distance )
    {
        return distance == Double.MAX_VALUE ? "far away" : Math.round( distance ) + "m";
    }

    private record Entry( EmpireNPC empireNpc, double distance )
    {
        NPC npc()
        {
            return empireNpc.getNpc();
        }

        NpcType type()
        {
            return empireNpc.getNpcType();
        }

        String name()
        {
            return empireNpc.getName();
        }
    }
}
