package ru.morhollow.combat;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class CombatMessages {
   private static final MiniMessage MINI = MiniMessage.builder().strict(true).tags(TagResolver.builder().resolver(StandardTags.color()).resolver(StandardTags.decorations()).resolver(StandardTags.gradient()).build()).build();
   private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
   private static final Pattern LEGACY = Pattern.compile("(?i)[&§][0-9a-fk-orx]");
   private static final Pattern UNRESOLVED = Pattern.compile("<[a-zA-Z/#][^>]*>");
   private static final Map<String, String> EXAMPLE = Map.of("seconds", "24", "time", "0:24", "uuid", "00000000-0000-0000-0000-000000000000", "pending", "нет");
   private static final Set<String> KEYS = Set.of("prefix", "start", "finish", "status-active", "status-inactive", "bossbar", "blocked-command", "blocked-teleport", "penalty", "no-permission", "usage", "not-found", "cleared-player", "cleared-admin", "clear-error", "admin-status");
   private final Map<String, String> templates;

   private static Map<String, String> sampleVars(String var0) {
      Map var10000;
      switch (var0) {
         case "bossbar":
         case "status-active":
         case "status-inactive":
         case "blocked-command":
         case "blocked-teleport":
            var10000 = timer(24);
            break;
         case "admin-status":
            var10000 = Map.of("uuid", (String)EXAMPLE.get("uuid"), "seconds", (String)EXAMPLE.get("seconds"), "pending", (String)EXAMPLE.get("pending"));
            break;
         default:
            var10000 = Map.of();
      }

      return var10000;
   }

   public CombatMessages(Map<String, String> var1, Map<String, String> var2, Consumer<String> var3) {
      HashMap var4 = new HashMap();
      if (!var1.keySet().containsAll(KEYS)) {
         throw new IllegalArgumentException("Bundled messages.yml is incomplete");
      } else {
         KEYS.forEach((var4x) -> {
            String var5 = (String)var1.get(var4x);
            validate(var4x, var5);
            String var6 = (String)var2.get(var4x);
            if (var6 != null) {
               try {
                  validate(var4x, var6);
                  var4.put(var4x, var6);
                  return;
               } catch (RuntimeException var8) {
                  var3.accept("Invalid MiniMessage in messages.yml: " + var4x + "; using default");
               }
            }

            var4.put(var4x, var5);
         });
         this.templates = Map.copyOf(var4);
      }
   }

   private static void validate(String var0, String var1) {
      if (var1 != null && !var1.isBlank() && !LEGACY.matcher(var1).find()) {
         String var2 = plain(parse(var1, sampleVars(var0)));
         if (var2.isBlank() || UNRESOLVED.matcher(var2).find()) {
            throw new IllegalArgumentException("Unknown tag or empty text");
         }
      } else {
         throw new IllegalArgumentException("Empty or legacy format");
      }
   }

   private static Component parse(String var0, Map<String, String> var1) {
      TagResolver.Builder var2 = TagResolver.builder();
      var1.forEach((var1x, var2x) -> var2.resolver(Placeholder.unparsed(var1x, var2x)));
      return MINI.deserialize(var0, var2.build());
   }

   public Component render(String var1, Map<String, String> var2) {
      return parse((String)Objects.requireNonNull((String)this.templates.get(var1), var1), var2);
   }

   public Component chat(String var1, Map<String, String> var2) {
      return this.render("prefix", Map.of()).append(this.render(var1, var2));
   }

   public static String plain(Component var0) {
      return PLAIN.serialize(var0);
   }

   public static Map<String, String> timer(int var0) {
      int var1 = Math.max(0, var0);
      return Map.of("seconds", Integer.toString(var1), "time", String.format(Locale.ROOT, "%d:%02d", var1 / 60, var1 % 60));
   }
}
