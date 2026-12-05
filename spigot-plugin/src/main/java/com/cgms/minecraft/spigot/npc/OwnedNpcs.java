/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.npc;

import com.cgms.minecraft.spigot.database.EmpireFacade;
import com.cgms.minecraft.spigot.database.EmpireNpcFacade;
import com.cgms.minecraft.spigot.empire.Empire;
import com.cgms.minecraft.spigot.empire.EmpireNPC;
import com.cgms.minecraft.spigot.plugin.NpcType;
import lombok.NonNull;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.npc.NPC;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Looks up the NPCs a player owns: the empire_npc rows of the empire the player leads, each joined to its NPC in the
 * Citizens registry.
 * <p>
 * Empire NPCs are named {@code <player>-<label>-<n>} per player and type ({@code doug-Farmer-1}, {@code doug-Knight-2},
 * see {@link NpcType#getNameLabel()}). Minecraft usernames contain only letters, digits and underscores, so the name
 * can be typed as a single command argument ({@code /empire-cmd pair doug-Farmer-1 north-field}).
 */
public final class OwnedNpcs
{
    private OwnedNpcs()
    {
    }

    /**
     * @return every NPC the player's empire owns that still exists in Citizens and matches the filter, oldest first,
     * each with its Citizens {@link EmpireNPC#getNpc() NPC} attached. Empty if the player has no empire.
     */
    public static List<EmpireNPC> find( @NonNull Player owner, @NonNull Predicate<EmpireNPC> filter )
    {
        List<EmpireNPC> owned = new ArrayList<>();
        for ( EmpireNPC empireNpc : records( owner ) )
        {
            NPC npc = CitizensAPI.getNPCRegistry().getByUniqueIdGlobal( UUID.fromString( empireNpc.getUuid() ) );
            if ( npc != null )
            {
                empireNpc.setNpc( npc );
                if ( filter.test( empireNpc ) )
                {
                    owned.add( empireNpc );
                }
            }
        }
        return owned;
    }

    /**
     * @return every NPC of this type the player owns
     */
    public static List<EmpireNPC> findByType( @NonNull Player owner, @NonNull NpcType npcType )
    {
        return find( owner, npc -> npc.getNpcType() == npcType );
    }

    /**
     * @param npcType the type the NPC must be, or null for any type
     * @return the player's NPC with this name (case-insensitive), or null if there isn't one
     */
    public static EmpireNPC findByName( @NonNull Player owner, @NonNull String name, NpcType npcType )
    {
        return find( owner, npc -> name.equalsIgnoreCase( npc.getName() ) && ( npcType == null || npc.getNpcType() == npcType ) )
                .stream().findFirst().orElse( null );
    }

    /**
     * @return the lowest unused "&lt;player&gt;-&lt;label&gt;-n" name for a new NPC of this type, e.g. "doug-Knight-1"
     */
    public static String nextName( @NonNull Player owner, @NonNull NpcType npcType )
    {
        // Check every name the empire has recorded, not just this type's, so a name is never handed out twice.
        Set<String> taken = records( owner ).stream().map( npc -> npc.getName().toLowerCase() ).collect( Collectors.toSet() );
        String prefix = owner.getName() + "-" + npcType.getNameLabel() + "-";
        for ( int n = 1; ; n++ )
        {
            String candidate = prefix + n;
            if ( !taken.contains( candidate.toLowerCase() ) )
            {
                return candidate;
            }
        }
    }

    /**
     * NPC names are typed as single command arguments, so only names without spaces can be used in commands.
     */
    public static boolean hasCommandFriendlyName( EmpireNPC npc )
    {
        return npc.getName() != null && !npc.getName().isBlank() && !npc.getName().contains( " " );
    }

    private static List<EmpireNPC> records( Player owner )
    {
        Empire empire = EmpireFacade.getInstance().findByPlayerUUID( owner.getUniqueId().toString() );
        return empire == null ? List.of() : EmpireNpcFacade.getInstance().findByEmpire( empire );
    }
}
