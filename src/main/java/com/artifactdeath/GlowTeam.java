package com.artifactdeath;

import java.util.LinkedHashSet;
import java.util.Set;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

final class GlowTeam {
   private static final String NAME = "ad_yellow";

   private GlowTeam() {
   }

   private static Set<Scoreboard> boards() {
      Set<Scoreboard> set = new LinkedHashSet<>();
      set.add(Bukkit.getScoreboardManager().getMainScoreboard());

      for (Player p : Bukkit.getOnlinePlayers()) {
         set.add(p.getScoreboard());
      }

      return set;
   }

   static void addYellow(Entity e) {
      e.setGlowing(true);

      for (Scoreboard sb : boards()) {
         Team t = sb.getTeam("ad_yellow");
         if (t == null) {
            t = sb.registerNewTeam("ad_yellow");
         }

         t.color(NamedTextColor.YELLOW);
         t.addEntry(e.getUniqueId().toString());
      }
   }

   static void remove(Entity e) {
      for (Scoreboard sb : boards()) {
         Team t = sb.getTeam("ad_yellow");
         if (t != null) {
            t.removeEntry(e.getUniqueId().toString());
         }
      }
   }
}
