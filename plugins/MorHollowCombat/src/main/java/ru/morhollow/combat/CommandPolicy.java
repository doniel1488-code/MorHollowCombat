package ru.morhollow.combat;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class CommandPolicy {
   private final Set<String> allowed;

   public CommandPolicy(Collection<String> var1) {
      HashSet var2 = new HashSet();

      for(String var4 : var1) {
         String var5 = var4.strip().toLowerCase(Locale.ROOT);
         if (var5.startsWith("/")) {
            var5 = var5.substring(1);
         }

         if (!var5.matches("[a-z0-9_\\-]+(?::[a-z0-9_\\-]+)?")) {
            throw new IllegalArgumentException("Invalid allowed-command: " + var4);
         }

         var2.add(var5);
      }

      var2.add("combat");
      var2.add("morhollowcombat:combat");
      this.allowed = Set.copyOf(var2);
   }

   public boolean allowed(String var1) {
      if (var1 != null && var1.startsWith("/")) {
         int var2;
         for(var2 = 1; var2 < var1.length() && !Character.isWhitespace(var1.charAt(var2)); ++var2) {
         }

         return this.allowed.contains(var1.substring(1, var2).toLowerCase(Locale.ROOT));
      } else {
         return false;
      }
   }
}
