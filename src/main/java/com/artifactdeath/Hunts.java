package com.artifactdeath;

import java.util.EnumMap;
import java.util.Map;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/** The one hour lock that starts when an artifact is sent home, with its boss bar. */
final class Hunts {
   private final ArtifactDeathPlugin plugin;
   private final long duration;
   private final long reveal;
   private final Map<Kind, Long> ends = new EnumMap<>(Kind.class);
   private final Map<Kind, BossBar> bars = new EnumMap<>(Kind.class);

   Hunts(ArtifactDeathPlugin plugin) {
      this.plugin = plugin;
      this.duration = Math.max(1, plugin.getConfig().getInt("hunt.lock-minutes", 60)) * 60000L;
      this.reveal = Math.max(1, plugin.getConfig().getInt("hunt.reveal-minutes", 5)) * 60000L;
      YamlConfiguration y = Store.load(plugin, "hunts.yml");
      for (Kind k : Kind.values()) {
         if (y.getLong(k.id) > System.currentTimeMillis()) {
            this.ends.put(k, y.getLong(k.id));
         }
      }
   }

   long remaining(Kind k) {
      Long end = this.ends.get(k);
      return end == null ? 0L : Math.max(0L, end - System.currentTimeMillis());
   }

   void start(Kind k, String playerName) {
      Bukkit.broadcast(Component.text(playerName + " had their pockets so full that the ", NamedTextColor.GREEN)
            .append(k.displayName())
            .append(Component.text(" was sent back home", NamedTextColor.GREEN).decoration(TextDecoration.BOLD, false)));
      this.ends.put(k, System.currentTimeMillis() + this.duration);
      this.save();
      this.tick();
   }

   /** Run once a second. */
   void tick() {
      for (Kind k : Kind.values()) {
         if (!this.ends.containsKey(k)) {
            continue;
         }
         long left = this.remaining(k);
         if (left <= 0L) {
            this.ends.remove(k);
            this.save();
            this.hide(k);
            continue;
         }
         float progress = Math.max(0.0F, Math.min(1.0F, (float) left / this.duration));
         BossBar bar = this.bars.computeIfAbsent(k, x -> BossBar.bossBar(Component.empty(), 1.0F, x.bar, BossBar.Overlay.PROGRESS));
         bar.name(this.title(k, this.duration - left));
         bar.progress(progress);
         for (Player p : Bukkit.getOnlinePlayers()) {
            p.showBossBar(bar);
         }
      }
   }

   private Component title(Kind k, long elapsed) {
      TextComponent.Builder out = Component.text();
      out.append(k.displayName()).append(Component.text(" is capturable, it is located at ", k.color));
      Store.Spot spot = this.plugin.portals().entrance(k);
      if (spot == null) {
         return out.append(Component.text("an unknown place", k.color)).build();
      }
      int shown = (int) Math.max(0L, elapsed / this.reveal);
      shown = this.number(out, "X: ", spot.x(), shown, k);
      this.number(out, "  Z: ", spot.z(), shown, k);
      return out.build();
   }

   /** Adds one coordinate, showing at most "shown" digits; returns how many are left for the next. */
   private int number(TextComponent.Builder out, String label, int value, int shown, Kind k) {
      out.append(Component.text(label, NamedTextColor.WHITE));
      String digits = Integer.toString(Math.abs(value));
      if (value < 0 && shown > 0) {
         out.append(Component.text("-", k.color));
      }
      for (int i = 0; i < digits.length(); i++) {
         if (i < shown) {
            out.append(Component.text(digits.charAt(i), k.color));
         } else {
            out.append(Component.text("8", k.color).decoration(TextDecoration.OBFUSCATED, true));
         }
      }
      return Math.max(0, shown - digits.length());
   }

   private void hide(Kind k) {
      BossBar bar = this.bars.remove(k);
      if (bar != null) {
         for (Player p : Bukkit.getOnlinePlayers()) {
            p.hideBossBar(bar);
         }
      }
   }

   void shutdown() {
      for (Kind k : Kind.values()) {
         this.hide(k);
      }
   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      this.ends.forEach((k, v) -> y.set(k.id, v));
      Store.save(this.plugin, y, "hunts.yml");
   }
}
