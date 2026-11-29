/*
 * Copyright (c) 2026
 * SPDX-License-Identifier: MIT
 * The Cow Goes Moo Software (TCGMS)
 */

package com.cgms.minecraft.spigot.schedule.job;

import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AiServerHeartbeatJob implements Job
{
    private static final Logger LOGGER = LoggerFactory.getLogger( AiServerHeartbeatJob.class );

    public void execute( JobExecutionContext jobExecutionContext ) throws JobExecutionException
    {
        LOGGER.debug( "Executing server heartbeat job." );

        // TODO: Send the heartbeat to the AI server over REST.
    }
}
