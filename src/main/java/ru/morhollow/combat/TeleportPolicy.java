package ru.morhollow.combat;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

final class TeleportPolicy {
   private TeleportPolicy() {
   }

   static <E extends Enum<E>> Set<E> parse(Class<E> var0, List<String> var1, Consumer<String> var2) {
      EnumSet var3 = EnumSet.noneOf(var0);

      for(String var5 : var1) {
         String var6 = var5 == null ? "" : var5.trim().toUpperCase(Locale.ROOT);

         try {
            var3.add(Enum.valueOf(var0, var6));
         } catch (IllegalArgumentException var8) {
            var2.accept("Unsupported allowed-teleports entry '" + var6 + "' on this server; ignoring (teleport remains blocked)." + (var6.equals("CHORUS_FRUIT") ? " CONSUMABLE_EFFECT is a broader cause and is not enabled automatically." : ""));
         }
      }

      return Set.copyOf(var3);
   }
}
