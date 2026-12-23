package com.artifactdeath;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class Commands implements CommandExecutor {
   private static final String[][] HELP = {
      {"/givetotemframe [player]", "Item frame that becomes the totem's home"},
      {"/givetridentframe [player]", "Item frame that becomes the trident's home"},
      {"/setwarppoint1, /setwarppoint2", "Normal portal pair"},
      {"/setartifactwarppointtotem1, ...totem2", "Totem portal pair (1 is shown on the boss bar)"},
      {"/setartifactwarppointtrident1, ...trident2", "Trident portal pair (1 is shown on the boss bar)"},
      {"/removewarppoint", "Removes portals within 3 blocks"},
      {"/settotembeacon", "Purple beacon with an 80 block protected area"},
      {"/settridentbeacon", "Yellow beacon with an 80 block protected area"},
      {"/artifactbeaconremove", "Removes beacons within 30 blocks and restores blocks"},
      {"/setartifactdisplaytotem", "Floating totem showing the holder"},
      {"/setartifactdisplaytrident", "Gold block and trident showing the holder (2 blocks ahead)"},
      {"/removeartifactdisplay", "Removes displays within 6 blocks"},
      {"/artifactcommands", "This list"},
   };

   private final ArtifactDeathPlugin plugin;

   Commands(ArtifactDeathPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String name = command.getName();
      if (name.equals("artifactcommands")) {
         sender.sendMessage(Component.text("Artifact commands", NamedTextColor.LIGHT_PURPLE));
         for (String[] row : HELP) {
            sender.sendMessage(Component.text(row[0], NamedTextColor.YELLOW)
                  .append(Component.text(" - " + row[1], NamedTextColor.GRAY)));
         }
         return true;
      }
      if (name.equals("givetotemframe") || name.equals("givetridentframe")) {
         Player to = args.length > 0 ? Bukkit.getPlayerExact(args[0]) : sender instanceof Player self ? self : null;
         if (to == null) {
            sender.sendMessage(Component.text("Player not found.", NamedTextColor.RED));
         } else {
            to.getInventory().addItem(this.plugin.homes().frameItem(name.equals("givetotemframe") ? Kind.TOTEM : Kind.TRIDENT));
         }
         return true;
      }
      if (!(sender instanceof Player p)) {
         sender.sendMessage("Only a player can use this command.");
         return true;
      }
      Portals portals = this.plugin.portals();
      switch (name) {
         case "setwarppoint1" -> portals.setFirst(p, null);
         case "setwarppoint2" -> portals.setSecond(p, null);
         case "setartifactwarppointtotem1" -> portals.setFirst(p, Kind.TOTEM);
         case "setartifactwarppointtotem2" -> portals.setSecond(p, Kind.TOTEM);
         case "setartifactwarppointtrident1" -> portals.setFirst(p, Kind.TRIDENT);
         case "setartifactwarppointtrident2" -> portals.setSecond(p, Kind.TRIDENT);
         case "removewarppoint" -> portals.removeNear(p);
         case "settotembeacon" -> this.plugin.beacons().spawn(p, Kind.TOTEM);
         case "settridentbeacon" -> this.plugin.beacons().spawn(p, Kind.TRIDENT);
         case "artifactbeaconremove" -> this.plugin.beacons().removeNear(p);
         case "setartifactdisplaytotem" -> this.plugin.displays().create(p, Kind.TOTEM);
         case "setartifactdisplaytrident" -> this.plugin.displays().create(p, Kind.TRIDENT);
         case "removeartifactdisplay" -> this.plugin.displays().removeNear(p);
         default -> {
            return false;
         }
      }
      return true;
   }
}
