package com.artifactdeath;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ArtifactDeathPlugin extends JavaPlugin {
   private Cfg cfg;
   private Artifacts artifacts;
   private Delivery delivery;
   private Rituals rituals;
   private final Weather weather = new Weather();
   private final Set<Flight> flights = new HashSet<>();

   private Homes homes;
   private Hunts hunts;
   private Portals portals;
   private Displays displays;
   private Beacons beacons;

   public void onEnable() {
      this.saveDefaultConfig();
      this.cfg = new Cfg(this.getConfig());
      this.artifacts = new Artifacts();
      this.delivery = new Delivery(this);
      this.rituals = new Rituals(this);
      this.getServer().getPluginManager().registerEvents(new DeathListener(this), this);
      this.getServer().getPluginManager().registerEvents(new FreezeListener(this.rituals), this);
      this.homes = new Homes(this);
      this.hunts = new Hunts(this);
      this.portals = new Portals(this);
      this.displays = new Displays(this);
      this.beacons = new Beacons(this);
      this.getServer().getPluginManager().registerEvents(this.homes, this);
      this.getServer().getPluginManager().registerEvents(this.displays, this);
      this.getServer().getPluginManager().registerEvents(new ProtectListener(this.beacons, this.displays), this);
      Commands commands = new Commands(this);
      for (String name : this.getDescription().getCommands().keySet()) {
         this.getCommand(name).setExecutor(commands);
      }
      this.getServer().getScheduler().runTaskTimer(this, () -> {
         this.portals.tick();
         this.displays.tick();
      }, 1L, 1L);
      this.getServer().getScheduler().runTaskTimer(this, () -> {
         this.hunts.tick();
         this.homes.tick();
         this.delivery.deliverAll();
      }, 20L, 20L);
   }

   public void onDisable() {
      if (this.rituals != null) {
         this.rituals.finishAllNow();
      }

      for (Flight f : new ArrayList<>(this.flights)) {
         f.flushNow();
      }

      if (this.hunts != null) {
         this.hunts.shutdown();
      }

      if (this.displays != null) {
         this.displays.shutdown();
      }
   }

   /** The killer's id if they already hold an artifact, else null. */
   UUID fullHands(UUID killer) {
      Player p = killer == null ? null : this.getServer().getPlayer(killer);
      return p != null && this.artifacts.holdsAny(p) ? killer : null;
   }

   Homes homes() {
      return this.homes;
   }

   Hunts hunts() {
      return this.hunts;
   }

   Portals portals() {
      return this.portals;
   }

   Displays displays() {
      return this.displays;
   }

   Beacons beacons() {
      return this.beacons;
   }

   Cfg cfg() {
      return this.cfg;
   }

   Artifacts artifacts() {
      return this.artifacts;
   }

   Delivery delivery() {
      return this.delivery;
   }

   Rituals rituals() {
      return this.rituals;
   }

   Weather weather() {
      return this.weather;
   }

   Set<Flight> flights() {
      return this.flights;
   }
}
