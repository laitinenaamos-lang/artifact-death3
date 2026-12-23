package com.artifactdeath;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.World;
import org.bukkit.World.Environment;

final class Weather {
   private final Map<World, Weather.Saved> saved = new HashMap<>();

   void acquire(World w, int ticks) {
      if (w.getEnvironment() == Environment.NORMAL) {
         Weather.Saved s = this.saved.get(w);
         if (s == null) {
            s = new Weather.Saved();
            s.storm = w.hasStorm();
            s.thunder = w.isThundering();
            s.stormTicks = w.getWeatherDuration();
            s.thunderTicks = w.getThunderDuration();
            this.saved.put(w, s);
         }

         s.users++;
         w.setStorm(true);
         w.setThundering(true);
         w.setWeatherDuration(ticks);
         w.setThunderDuration(ticks);
      }
   }

   void release(World w) {
      Weather.Saved s = this.saved.get(w);
      if (s != null) {
         if (--s.users <= 0) {
            this.saved.remove(w);
            w.setStorm(s.storm);
            w.setThundering(s.thunder);
            w.setWeatherDuration(s.stormTicks);
            w.setThunderDuration(s.thunderTicks);
         }
      }
   }

   private static final class Saved {
      boolean storm;
      boolean thunder;
      int stormTicks;
      int thunderTicks;
      int users;
   }
}
