package ru.morhollow.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class CombatState {
   private final Map<UUID, Long> deadlines = new HashMap();
   private final long duration;

   public CombatState(int var1) {
      if (var1 >= 5 && var1 <= 300) {
         this.duration = TimeUnit.SECONDS.toNanos((long)var1);
      } else {
         throw new IllegalArgumentException("duration-seconds must be 5..300");
      }
   }

   public boolean mark(UUID var1, long var2) {
      boolean var4 = !this.active(var1, var2);
      this.deadlines.put(var1, var2 + this.duration);
      return var4;
   }

   public long remaining(UUID var1, long var2) {
      Long var4 = (Long)this.deadlines.get(var1);
      if (var4 == null) {
         return 0L;
      } else {
         long var5 = var4 - var2;
         if (var5 <= 0L) {
            this.deadlines.remove(var1);
            return 0L;
         } else {
            return var5;
         }
      }
   }

   public boolean active(UUID var1, long var2) {
      return this.remaining(var1, var2) > 0L;
   }

   public int seconds(UUID var1, long var2) {
      long var4 = this.remaining(var1, var2);
      return (int)((var4 + 999999999L) / 1000000000L);
   }

   public float progress(UUID var1, long var2) {
      return Math.min(1.0F, (float)((double)this.remaining(var1, var2) / (double)this.duration));
   }

   public boolean clear(UUID var1) {
      return this.deadlines.remove(var1) != null;
   }

   public void prune(long var1) {
      this.deadlines.values().removeIf((var2) -> var2 - var1 <= 0L);
   }

   public int size() {
      return this.deadlines.size();
   }

   public void clearAll() {
      this.deadlines.clear();
   }
}
