/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.item;

import java.util.regex.Pattern;

/**
 * Rules for the names players give their custom items (Farming Chests, NPC Beds, ...). Names are typed as single
 * command arguments, so they can't contain spaces.
 */
public final class EmpireItemNames
{
    public static final String RULES = "1-32 letters, numbers, - or _";
    private static final Pattern VALID_NAME = Pattern.compile( "[A-Za-z0-9_-]{1,32}" );

    private EmpireItemNames()
    {
    }

    public static boolean isValid( String name )
    {
        return name != null && VALID_NAME.matcher( name ).matches();
    }
}
