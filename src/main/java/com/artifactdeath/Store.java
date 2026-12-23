package com.artifactdeath;

import java.io.File;
import java.io.IOException;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/** Small helpers for the data files. Worlds are saved by name so they can load late. */
final class Store {
   private Store() {
   }

   /** A block position in a named world. */
   record Spot(String world, int x, int y, int z) {
      static Spot of(Location l) {
         return new Spot(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ());
      }

      World bukkitWorld() {
         return Bukkit.getWorld(this.world);
      }

      /** Bottom centre of the block, or null when the world is not loaded. */
      Location center() {
         World w = this.bukkitWorld();
         return w == null ? null : new Location(w, this.x + 0.5, this.y, this.z + 0.5);
      }

      boolean loaded() {
         World w = this.bukkitWorld();
         return w != null && w.isChunkLoaded(this.x >> 4, this.z >> 4);
      }

      void write(ConfigurationSection s) {
         s.set("world", this.world);
         s.set("x", this.x);
         s.set("y", this.y);
         s.set("z", this.z);
      }

      static Spot read(ConfigurationSection s) {
         return s == null ? null : new Spot(s.getString("world"), s.getInt("x"), s.getInt("y"), s.getInt("z"));
      }
   }

   static YamlConfiguration load(ArtifactDeathPlugin plugin, String name) {
      return YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), name));
   }

   static void save(ArtifactDeathPlugin plugin, YamlConfiguration y, String name) {
      try {
         plugin.getDataFolder().mkdirs();
         y.save(new File(plugin.getDataFolder(), name));
      } catch (IOException e) {
         plugin.getLogger().severe("Could not save " + name + ": " + e.getMessage());
      }
   }

   static String clock(long ms) {
      long s = Math.max(0L, (ms + 999L) / 1000L);
      return String.format("%d:%02d", s / 60, s % 60);
   }
}
