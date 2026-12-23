package com.artifactdeath;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/** The artifact beacons, the blocks they replaced, and the protected area around them. */
final class Beacons {
   private static final double RADIUS = 80.0;

   private record Beacon(Store.Spot spot, List<String> old) {
   }

   private final ArtifactDeathPlugin plugin;
   private final List<Beacon> beacons = new ArrayList<>();

   Beacons(ArtifactDeathPlugin plugin) {
      this.plugin = plugin;
      this.load();
   }

   boolean isProtected(Block b) {
      for (Beacon beacon : this.beacons) {
         Store.Spot s = beacon.spot;
         if (!s.world().equals(b.getWorld().getName())) {
            continue;
         }
         double dx = b.getX() - s.x();
         double dy = b.getY() - s.y();
         double dz = b.getZ() - s.z();
         // Sphere around the beacon, plus the whole column above it.
         if (dx * dx + dy * dy + dz * dz <= RADIUS * RADIUS || dx == 0 && dz == 0 && dy > 0) {
            return true;
         }
      }
      return false;
   }

   void spawn(Player p, Kind k) {
      World w = p.getWorld();
      int x = p.getLocation().getBlockX();
      int z = p.getLocation().getBlockZ();
      int y = p.getLocation().getBlockY() - 5;
      if (y - 1 < w.getMinHeight()) {
         p.sendMessage(Component.text("Too low to place a beacon here.", NamedTextColor.RED));
         return;
      }
      for (Beacon other : this.beacons) {
         Store.Spot s = other.spot;
         if (s.world().equals(w.getName()) && Math.abs(s.x() - x) <= 2 && Math.abs(s.z() - z) <= 2) {
            p.sendMessage(Component.text("There is already a beacon here.", NamedTextColor.RED));
            return;
         }
      }
      Material glass = k == Kind.TOTEM ? Material.PURPLE_STAINED_GLASS : Material.YELLOW_STAINED_GLASS;
      List<Block> blocks = new ArrayList<>();
      List<Material> types = new ArrayList<>();
      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            blocks.add(w.getBlockAt(x + dx, y - 1, z + dz));
            types.add(Material.IRON_BLOCK);
         }
      }
      blocks.add(w.getBlockAt(x, y, z));
      types.add(Material.BEACON);
      int top = Math.min(w.getMaxHeight() - 1, Math.max(y + 1, w.getHighestBlockYAt(x, z)));
      for (int cy = y + 1; cy <= top; cy++) {
         Block b = w.getBlockAt(x, cy, z);
         if (b.getType() != Material.BEDROCK && (cy == y + 1 || !b.getType().isAir())) {
            blocks.add(b);
            types.add(glass);
         }
      }
      for (Block b : blocks) {
         if (b.getState() instanceof TileState || b.getType() == Material.END_PORTAL_FRAME) {
            p.sendMessage(Component.text("A container, sign or other special block is in the way at "
                  + b.getX() + " " + b.getY() + " " + b.getZ() + ".", NamedTextColor.RED));
            return;
         }
      }
      List<String> old = new ArrayList<>();
      for (Block b : blocks) {
         old.add(b.getX() + "," + b.getY() + "," + b.getZ() + ";" + b.getBlockData().getAsString());
      }
      this.beacons.add(new Beacon(new Store.Spot(w.getName(), x, y, z), old));
      this.save();
      for (int i = 0; i < blocks.size(); i++) {
         blocks.get(i).setType(types.get(i), false);
      }
      p.sendMessage(Component.text("Artifact beacon placed.", k.color));
   }

   void removeNear(Player p) {
      int removed = 0;
      for (Beacon beacon : new ArrayList<>(this.beacons)) {
         Store.Spot s = beacon.spot;
         double flat = Math.hypot(s.x() + 0.5 - p.getLocation().getX(), s.z() + 0.5 - p.getLocation().getZ());
         if (!s.world().equals(p.getWorld().getName()) || flat > 30.0) {
            continue;
         }
         for (String line : beacon.old) {
            String[] parts = line.split(";", 2);
            String[] at = parts[0].split(",");
            p.getWorld().getBlockAt(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2]))
                  .setBlockData(Bukkit.createBlockData(parts[1]), false);
         }
         this.beacons.remove(beacon);
         removed++;
      }
      this.save();
      p.sendMessage(Component.text(removed == 0 ? "No artifact beacon within 30 blocks."
            : "Removed " + removed + " beacon(s) and restored the blocks.", NamedTextColor.GRAY));
   }

   private void load() {
      ConfigurationSection all = Store.load(this.plugin, "beacons.yml").getConfigurationSection("beacons");
      if (all == null) {
         return;
      }
      for (String key : all.getKeys(false)) {
         ConfigurationSection s = all.getConfigurationSection(key);
         this.beacons.add(new Beacon(Store.Spot.read(s), s.getStringList("old")));
      }
   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      int i = 0;
      for (Beacon b : this.beacons) {
         ConfigurationSection s = y.createSection("beacons." + i++);
         b.spot.write(s);
         s.set("old", b.old);
      }
      Store.save(this.plugin, y, "beacons.yml");
   }
}
