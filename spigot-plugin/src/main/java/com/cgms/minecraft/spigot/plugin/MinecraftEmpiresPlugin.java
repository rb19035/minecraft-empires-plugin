/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.plugin;

import com.cgms.minecraft.spigot.command.EmpireCommand;
import com.cgms.minecraft.spigot.command.EmpireCommandTabCompleter;
import com.cgms.minecraft.spigot.command.MagicItemsGuiCommand;
import com.cgms.minecraft.spigot.command.NpcGuiCommand;
import com.cgms.minecraft.spigot.listener.*;
import com.cgms.minecraft.spigot.npc.FarmerTrait;
import com.cgms.minecraft.spigot.npc.NpcBedTrait;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.trait.TraitInfo;
import org.bukkit.event.Listener;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class MinecraftEmpiresPlugin extends JavaPlugin implements Listener
{
    private static final Logger LOGGER = LoggerFactory.getLogger( MinecraftEmpiresPlugin.class.getName() );
    private static final String EMPIRE_PLUGIN_DIR = "./plugins/Empires/";

    @Override
    public void onEnable()
    {
        try
        {
            // Create the Empires plugin directory if it does not already exist.
            Path path = Paths.get( EMPIRE_PLUGIN_DIR );
            Files.createDirectories(path);

            PluginManager pluginManager = getServer().getPluginManager();

            // Register custom Citizens traits so Citizens can recreate them when it loads saved NPCs
            CitizensAPI.getTraitFactory().registerTrait(
                    TraitInfo.create( FarmerTrait.class ).withName( FarmerTrait.TRAIT_NAME ) );
            CitizensAPI.getTraitFactory().registerTrait(
                    TraitInfo.create( NpcBedTrait.class ).withName( NpcBedTrait.TRAIT_NAME ) );

            // Load all the listeners
            pluginManager.registerEvents( new NpcNavigationCompleteListener(), this );
            pluginManager.registerEvents( new NpcSpawnItemDroppedListener(), this );
            pluginManager.registerEvents( new BellOfTeleportationBlockBreakListener( this ), this );
            pluginManager.registerEvents( new BellOfTeleportationBlockPlacedListener(), this );
            pluginManager.registerEvents( new BellOfTeleportationRingListener( this ), this );
            pluginManager.registerEvents( new BellOfTeleportationPickedUpListener( this ), this );
            pluginManager.registerEvents( new BellOfTeleportationOnBlockDropListener( this ), this );
            pluginManager.registerEvents( new GuiListener(), this );
            pluginManager.registerEvents( new NpcSpawnListener(), this );
            pluginManager.registerEvents( new NpcDeathListener(), this );
            pluginManager.registerEvents( new NpcRemoveListener(), this );
            pluginManager.registerEvents( new BlockPlacedListener(), this );
            pluginManager.registerEvents( new FarmingChestBlockPlacedListener(), this );
            pluginManager.registerEvents( new FarmingChestBlockDropListener(), this );
            pluginManager.registerEvents( new NpcBedBlockPlacedListener( this ), this );
            pluginManager.registerEvents( new NpcBedBlockBreakListener(), this );

            // Load all the commands and menus
            this.getCommand( "npc-gui" ).setExecutor( new NpcGuiCommand() );
            this.getCommand( "magic-gui" ).setExecutor( new MagicItemsGuiCommand( this ) );
            this.getCommand( "empire-cmd" ).setExecutor( new EmpireCommand() );
            this.getCommand( "empire-cmd" ).setTabCompleter( new EmpireCommandTabCompleter() );


//            SchedulerFactory sf = new StdSchedulerFactory();
//            Scheduler scheduler = sf.getScheduler();
//
//            // Init AI server heartbeat job
//            JobDetail job = JobBuilder.newJob( AiServerHeartbeatJob.class )
//                    .withIdentity("aiServerHeartbeatJob", "heartbeatGroup" )
//                    .build();
//
//            Trigger trigger = TriggerBuilder.newTrigger()
//                    .withIdentity("aiServerHeartbeatJobTrigger", "heartbeatGroup")
//                    .startNow()
//                    .withSchedule(CronScheduleBuilder.cronSchedule("0 0/5 * * * ?")) // Run every 5 minutes
//                    .build();
//
//            scheduler.scheduleJob(job, trigger);
//            scheduler.start();

            LOGGER.info( "Minecraft Empires Plugin has been enabled!" );

            Runtime.getRuntime().addShutdownHook( new Thread( new SystemShutdownHook() ) );

        } catch ( Exception e )
        {
            LOGGER.error( "Minecraft Empires Plugin failed to load!", e );
            throw new RuntimeException( e );
        }
    }

    @Override
    public void onDisable()
    {
        LOGGER.info("Minecraft Empires Plugin has been disabled!");
    }


}
