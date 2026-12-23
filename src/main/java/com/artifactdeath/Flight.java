package com.artifactdeath;

import org.bukkit.scheduler.BukkitRunnable;

abstract class Flight extends BukkitRunnable {
   abstract void flushNow();
}
