/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.plugin;

import java.util.Arrays;
import java.util.List;

/**
 * The kinds of NPC an empire can have.
 * <p>
 * Each type has three names: the display name shown in the NPC GUI ("Armored Knight"), the label used inside NPC names
 * ({@code doug-Knight-1}), and a single lowercase word that players type in commands ({@code /empire-cmd npcs knight}).
 */
public enum NpcType
{
    ARMORED_KNIGHT( MinecraftEmpiresConstants.NPC_ARMORED_KNIGHT_TYPE, "Knight", "knight", true ),
    BODY_GUARD( MinecraftEmpiresConstants.NPC_BODYGUARD_TYPE, "Bodyguard", "bodyguard", true ),
    FOOT_SOLDIER( MinecraftEmpiresConstants.NPC_FOOT_SOLDIER_TYPE, "Soldier", "soldier", true ),
    ARCHER( MinecraftEmpiresConstants.NPC_ARCHER_TYPE, "Archer", "archer", true ),
    VILLAGER( MinecraftEmpiresConstants.NPC_VILLAGER_TYPE, "Villager", "villager", false ),
    FARMER( MinecraftEmpiresConstants.NPC_FARMER_TYPE, "Farmer", "farmer", false );

    private final String displayName;
    private final String nameLabel;
    private final String commandName;
    private final boolean combat;

    NpcType( String displayName, String nameLabel, String commandName, boolean combat )
    {
        this.displayName = displayName;
        this.nameLabel = nameLabel;
        this.commandName = commandName;
        this.combat = combat;
    }

    /**
     * @return the name shown to players, e.g. "Armored Knight"
     */
    public String getDisplayName()
    {
        return displayName;
    }

    /**
     * @return the word used in this type's NPC names, e.g. "Knight" in {@code doug-Knight-1}. NPCs spawned before
     * the naming change were called {@code doug: Knight}, with the same label.
     */
    public String getNameLabel()
    {
        return nameLabel;
    }

    /**
     * @return the single lowercase word players type for this type in commands, e.g. "knight"
     */
    public String getCommandName()
    {
        return commandName;
    }

    /**
     * @return true for the Sentinel fighters (knight, bodyguard, soldier, archer)
     */
    public boolean isCombat()
    {
        return combat;
    }

    /**
     * @return the type with this command name (case-insensitive), or null if there isn't one
     */
    public static NpcType fromCommandName( String commandName )
    {
        return Arrays.stream( values() ).filter( type -> type.commandName.equalsIgnoreCase( commandName ) ).findFirst().orElse( null );
    }

    /**
     * @return the type with this display name (case-insensitive), as used on the NPC GUI's spawn items, or null
     */
    public static NpcType fromDisplayName( String displayName )
    {
        return Arrays.stream( values() ).filter( type -> type.displayName.equalsIgnoreCase( displayName ) ).findFirst().orElse( null );
    }

    /**
     * @return the type whose name label matches (case-insensitive), or null
     */
    public static NpcType fromNameLabel( String nameLabel )
    {
        return Arrays.stream( values() ).filter( type -> type.nameLabel.equalsIgnoreCase( nameLabel ) ).findFirst().orElse( null );
    }

    /**
     * @return every type's command name, in declaration order
     */
    public static List<String> commandNames()
    {
        return Arrays.stream( values() ).map( NpcType::getCommandName ).toList();
    }
}
