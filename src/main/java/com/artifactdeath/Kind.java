package com.artifactdeath;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/** The two artifacts. */
enum Kind {
   TOTEM("totem", "Totem Of Life", NamedTextColor.GREEN, BossBar.Color.GREEN),
   TRIDENT("trident", "Neptune's Trident", NamedTextColor.GOLD, BossBar.Color.YELLOW);

   final String id;
   final String title;
   final NamedTextColor color;
   final BossBar.Color bar;

   Kind(String id, String title, NamedTextColor color, BossBar.Color bar) {
      this.id = id;
      this.title = title;
      this.color = color;
      this.bar = bar;
   }

   Component displayName() {
      return Component.text(this.title, this.color).decoration(TextDecoration.BOLD, true);
   }
}
