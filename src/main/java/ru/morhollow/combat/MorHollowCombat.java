package ru.morhollow.combat;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitTask;

public final class MorHollowCombat extends JavaPlugin implements Listener {
   private CombatState state;
   private CommandPolicy commands;
   private PenaltyStore penalties;
   private LogoutPolicy logout;
   private Set<String> excludedWorlds;
   private Set<PlayerTeleportEvent.TeleportCause> allowedTeleports;
   private boolean bossbar;
   private CombatMessages messages;
   private final Set<UUID> announced = new HashSet();
   private final Map<UUID, BossBar> bars = new HashMap();
   private final Map<UUID, Long> lastWarning = new HashMap();
   private BukkitTask ticker;
   private static final String BYPASS = "morhollow.combat.bypass";
   private static final String ADMIN = "morhollow.combat.admin";

   public void onEnable() {
      this.saveDefaultConfig();

      try {
         this.state = new CombatState(this.getConfig().getInt("duration-seconds", 30));
         this.commands = new CommandPolicy(this.getConfig().getStringList("allowed-commands"));
         this.logout = MorHollowCombat.LogoutPolicy.valueOf(((String)Objects.requireNonNull(this.getConfig().getString("logout-policy", "RESUME"))).toUpperCase(Locale.ROOT));
         if (this.logout == MorHollowCombat.LogoutPolicy.REJOIN_DEATH && !this.getConfig().getBoolean("verified-before-paper-join", false)) {
            throw new IllegalArgumentException("REJOIN_DEATH requires verified-before-paper-join: true after authentication testing");
         }

         this.excludedWorlds = Set.copyOf(this.getConfig().getStringList("excluded-worlds"));
         List var10002 = this.getConfig().getStringList("allowed-teleports");
         Logger var10003 = this.getLogger();
         Objects.requireNonNull(var10003);
         this.allowedTeleports = TeleportPolicy.<PlayerTeleportEvent.TeleportCause>parse(PlayerTeleportEvent.TeleportCause.class, var10002, var10003::warning);
         this.bossbar = this.getConfig().getBoolean("bossbar", true);
         this.messages = this.loadMessages();
         this.penalties = new PenaltyStore(this.getDataFolder().toPath().resolve("penalties"));
      } catch (IOException | NullPointerException | IllegalArgumentException var2) {
         this.getLogger().log(Level.SEVERE, "Invalid settings or unavailable penalty storage; Combat disabled", var2);
         Bukkit.getPluginManager().disablePlugin(this);
         return;
      }

      Bukkit.getPluginManager().registerEvents(this, this);
      this.ticker = Bukkit.getScheduler().runTaskTimer(this, this::tick, 10L, 10L);
      Logger var10000 = this.getLogger();
      String var10001 = String.valueOf(this.logout);
      var10000.info("Combat enabled; logout=" + var10001 + "; excluded-worlds=" + String.valueOf(this.excludedWorlds));
      if (this.logout == MorHollowCombat.LogoutPolicy.RESUME) {
         this.getLogger().warning("Logout keeps remaining tag only. Death penalty is disabled until secure authentication is verified.");
      }

   }

   public void onDisable() {
      if (this.ticker != null) {
         this.ticker.cancel();
      }

      for(Player var2 : Bukkit.getOnlinePlayers()) {
         this.hide(var2);
      }

      this.bars.clear();
      this.lastWarning.clear();
      this.announced.clear();
      if (this.state != null) {
         this.state.clearAll();
      }

   }

   private CombatMessages loadMessages() throws IOException {
      File var1 = this.getDataFolder().toPath().resolve("messages.yml").toFile();
      if (!var1.exists()) {
         this.saveResource("messages.yml", false);
      }

      InputStream var2 = (InputStream)Objects.requireNonNull(this.getResource("messages.yml"));

      CombatMessages var18;
      try {
         InputStreamReader var3 = new InputStreamReader(var2, StandardCharsets.UTF_8);

         try {
            YamlConfiguration var4 = new YamlConfiguration();

            try {
               var4.load(var3);
            } catch (InvalidConfigurationException var12) {
               throw new IOException("Invalid bundled messages.yml", var12);
            }

            Map<String, String> var5 = new HashMap<>();
            Map<String, String> var6 = new HashMap<>();

            for(String var8 : var4.getKeys(false)) {
               var5.put(var8, var4.getString(var8));
            }

            YamlConfiguration var16 = new YamlConfiguration();

            try {
               var16.load(var1);

               for(String var9 : var5.keySet()) {
                  if (var16.isString(var9)) {
                     var6.put(var9, var16.getString(var9));
                  }
               }
            } catch (IOException | InvalidConfigurationException var13) {
               this.getLogger().warning("Cannot read messages.yml; bundled defaults will be used: " + ((Exception)var13).getMessage());
            }

            Logger var10004 = this.getLogger();
            Objects.requireNonNull(var10004);
            var18 = new CombatMessages(var5, var6, var10004::warning);
         } catch (Throwable var14) {
            try {
               var3.close();
            } catch (Throwable var11) {
               var14.addSuppressed(var11);
            }

            throw var14;
         }

         var3.close();
      } catch (Throwable var15) {
         if (var2 != null) {
            try {
               var2.close();
            } catch (Throwable var10) {
               var15.addSuppressed(var10);
            }
         }

         throw var15;
      }

      if (var2 != null) {
         var2.close();
      }

      return var18;
   }

   private void message(CommandSender var1, String var2) {
      this.message(var1, var2, Map.of());
   }

   private void message(CommandSender var1, String var2, Map<String, String> var3) {
      Component var4 = this.messages.chat(var2, var3);
      if (var1 instanceof Player var5) {
         var5.sendMessage(var4);
      } else {
         var1.sendMessage(Component.text(CombatMessages.plain(var4)));
      }

   }

   private void warn(Player var1, String var2) {
      long var3 = System.nanoTime();
      UUID var5 = var1.getUniqueId();
      Long var6 = (Long)this.lastWarning.get(var5);
      if (var6 == null || var3 - var6 >= 1000000000L) {
         this.lastWarning.put(var5, var3);
         var1.sendActionBar(this.messages.render(var2, CombatMessages.timer(this.state.seconds(var5, var3))));
      }

   }

   private boolean eligible(Player var1) {
      GameMode var2 = var1.getGameMode();
      return !var1.hasPermission("morhollow.combat.bypass") && !this.excludedWorlds.contains(var1.getWorld().getName()) && (var2 == GameMode.SURVIVAL || var2 == GameMode.ADVENTURE);
   }

   private boolean tagged(Player var1) {
      return !var1.hasPermission("morhollow.combat.bypass") && this.state.active(var1.getUniqueId(), System.nanoTime());
   }

   private Player playerSource(Entity var1, int var2) {
      if (var1 != null && var2 < 4) {
         if (var1 instanceof Player) {
            Player var8 = (Player)var1;
            return var8;
         } else {
            if (var1 instanceof Projectile) {
               Projectile var3 = (Projectile)var1;
               ProjectileSource var5 = var3.getShooter();
               if (var5 instanceof Entity) {
                  Entity var4 = (Entity)var5;
                  return this.playerSource(var4, var2 + 1);
               }
            }

            if (var1 instanceof TNTPrimed) {
               TNTPrimed var7 = (TNTPrimed)var1;
               return this.playerSource(var7.getSource(), var2 + 1);
            } else {
               if (var1 instanceof Tameable) {
                  Tameable var6 = (Tameable)var1;
                  if (var6.getOwnerUniqueId() != null) {
                     return Bukkit.getPlayer(var6.getOwnerUniqueId());
                  }
               }

               return null;
            }
         }
      } else {
         return null;
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent var1) {
      Entity var3 = var1.getEntity();
      if (var3 instanceof Player var2) {
         if (var1.getFinalDamage() > (double)0.0F && this.eligible(var2)) {
            Player var6 = this.playerSource(var1.getDamageSource().getCausingEntity(), 0);
            if (var6 == null) {
               var6 = this.playerSource(var1.getDamageSource().getDirectEntity(), 0);
            }

            if (var6 == null && var1 instanceof EntityDamageByEntityEvent) {
               EntityDamageByEntityEvent var4 = (EntityDamageByEntityEvent)var1;
               var6 = this.playerSource(var4.getDamager(), 0);
            }

            if (var6 != null && !var6.getUniqueId().equals(var2.getUniqueId()) && this.eligible(var6)) {
               long var7 = System.nanoTime();
               this.tag(var2, var7);
               if (var6.isOnline() && !var6.isDead()) {
                  this.tag(var6, var7);
               }

               return;
            }

            return;
         }
      }

   }

   private void tag(Player var1, long var2) {
      if (this.state.mark(var1.getUniqueId(), var2)) {
         this.message(var1, "start");
      }

      this.announced.add(var1.getUniqueId());
      this.updateBar(var1, var2);
   }

   private void updateBar(Player var1, long var2) {
      if (this.bossbar) {
         UUID var4 = var1.getUniqueId();
         int var5 = this.state.seconds(var4, var2);
         if (var5 == 0) {
            this.hide(var1);
         } else {
            Component var6 = this.messages.render("bossbar", CombatMessages.timer(var5));
            float var7 = this.state.progress(var4, var2);
            BossBar var8 = (BossBar)this.bars.get(var4);
            if (var8 == null) {
               var8 = BossBar.bossBar(var6, var7, Color.RED, Overlay.PROGRESS);
               this.bars.put(var4, var8);
               var1.showBossBar(var8);
            } else {
               if (!var8.name().equals(var6)) {
                  var8.name(var6);
               }

               var8.progress(var7);
            }

         }
      }
   }

   private void hide(Player var1) {
      BossBar var2 = (BossBar)this.bars.remove(var1.getUniqueId());
      if (var2 != null) {
         var1.hideBossBar(var2);
      }

   }

   private void tick() {
      long var1 = System.nanoTime();

      for(Player var4 : Bukkit.getOnlinePlayers()) {
         UUID var5 = var4.getUniqueId();
         if (!var4.hasPermission("morhollow.combat.bypass") && !var4.isDead()) {
            if (this.state.active(var5, var1)) {
               this.updateBar(var4, var1);
            } else {
               if (this.announced.remove(var5)) {
                  this.message(var4, "finish");
               }

               this.hide(var4);
               this.lastWarning.remove(var5);
            }
         } else {
            this.state.clear(var5);
            this.hide(var4);
            this.lastWarning.remove(var5);
            this.announced.remove(var5);
         }
      }

      this.state.prune(var1);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onCommand(PlayerCommandPreprocessEvent var1) {
      if (this.tagged(var1.getPlayer()) && !this.commands.allowed(var1.getMessage())) {
         var1.setCancelled(true);
         this.warn(var1.getPlayer(), "blocked-command");
      }

   }

   private void preventTeleport(PlayerTeleportEvent var1) {
      if (this.tagged(var1.getPlayer()) && !this.allowedTeleports.contains(var1.getCause())) {
         var1.setCancelled(true);
         this.warn(var1.getPlayer(), "blocked-teleport");
      }

   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onTeleport(PlayerTeleportEvent var1) {
      this.preventTeleport(var1);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onPortal(PlayerPortalEvent var1) {
      this.preventTeleport(var1);
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onDeath(PlayerDeathEvent var1) {
      Player var2 = var1.getEntity();
      UUID var3 = var2.getUniqueId();
      this.state.clear(var3);
      this.hide(var2);
      this.lastWarning.remove(var3);
      this.announced.remove(var3);
      if (this.logout == MorHollowCombat.LogoutPolicy.REJOIN_DEATH && this.penalties.pending(var3)) {
         this.clearPenalty(var3);
      }

   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onQuit(PlayerQuitEvent var1) {
      Player var2 = var1.getPlayer();
      UUID var3 = var2.getUniqueId();
      this.hide(var2);
      this.lastWarning.remove(var3);
      this.announced.remove(var3);
      if (!Bukkit.isStopping() && !var2.isDead() && !var2.hasPermission("morhollow.combat.bypass")) {
         if (this.state.active(var3, System.nanoTime())) {
            if (this.logout == MorHollowCombat.LogoutPolicy.REJOIN_DEATH) {
               try {
                  this.penalties.mark(var3);
                  this.state.clear(var3);
                  Logger var10000 = this.getLogger();
                  String var10001 = String.valueOf(var3);
                  var10000.info("Combat logout recorded for " + var10001 + " (" + String.valueOf(var1.getReason()) + ")");
               } catch (IOException var5) {
                  this.getLogger().log(Level.SEVERE, "Unable to persist logout penalty for " + String.valueOf(var3) + "; keeping ordinary timer", var5);
               }
            }

         }
      } else {
         this.state.clear(var3);
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onJoin(PlayerJoinEvent var1) {
      Player var2 = var1.getPlayer();
      UUID var3 = var2.getUniqueId();
      if (this.logout == MorHollowCombat.LogoutPolicy.REJOIN_DEATH && this.penalties.pending(var3)) {
         Bukkit.getScheduler().runTask(this, () -> this.punishRejoin(var2));
      } else if (this.tagged(var2)) {
         this.announced.add(var3);
         this.updateBar(var2, System.nanoTime());
      }

   }

   private boolean clearPenalty(UUID var1) {
      try {
         return this.penalties.claim(var1);
      } catch (IOException var3) {
         this.getLogger().log(Level.SEVERE, "Cannot clear penalty for " + String.valueOf(var1), var3);
         return false;
      }
   }

   private void punishRejoin(Player var1) {
      if (var1.isOnline() && !Bukkit.isStopping()) {
         UUID var2 = var1.getUniqueId();
         if (!var1.hasPermission("morhollow.combat.bypass") && !var1.isDead()) {
            if (this.clearPenalty(var2)) {
               this.state.clear(var2);
               this.hide(var1);
               this.lastWarning.remove(var2);
               this.announced.remove(var2);
               this.message(var1, "penalty");

               try {
                  var1.setHealth((double)0.0F);
               } catch (RuntimeException var4) {
                  this.getLogger().log(Level.SEVERE, "Rejoin penalty could not be applied for " + String.valueOf(var2), var4);
                  return;
               }

               if (!var1.isDead() && var1.getHealth() > (double)0.0F) {
                  this.getLogger().warning("Rejoin death was prevented by another plugin for " + String.valueOf(var2) + "; no repeated kill attempted.");
               }

            }
         } else {
            this.clearPenalty(var2);
         }
      }
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      if (var4.length == 0) {
         if (var1 instanceof Player) {
            Player var10 = (Player)var1;
            int var11 = this.state.seconds(var10.getUniqueId(), System.nanoTime());
            this.message(var10, var11 > 0 ? "status-active" : "status-inactive", CombatMessages.timer(var11));
         } else {
            this.message(var1, "usage");
         }

         return true;
      } else if (!var1.hasPermission("morhollow.combat.admin")) {
         this.message(var1, "no-permission");
         return true;
      } else if (var4.length == 2 && (var4[0].equalsIgnoreCase("status") || var4[0].equalsIgnoreCase("clear"))) {
         Player var5 = Bukkit.getPlayerExact(var4[1]);
         UUID var6;
         if (var5 != null) {
            var6 = var5.getUniqueId();
         } else {
            try {
               var6 = UUID.fromString(var4[1]);
            } catch (IllegalArgumentException var9) {
               this.message(var1, "not-found");
               return true;
            }

            var5 = Bukkit.getPlayer(var6);
         }

         if (var4[0].equalsIgnoreCase("clear")) {
            this.state.clear(var6);
            this.announced.remove(var6);
            boolean var7 = this.penalties.pending(var6);
            boolean var8 = !var7 || this.clearPenalty(var6);
            if (var5 != null) {
               this.hide(var5);
               this.lastWarning.remove(var6);
               this.message(var5, "cleared-player");
            }

            Logger var10000 = this.getLogger();
            String var10001 = var1.getName();
            var10000.info("Combat clear by " + var10001 + " for " + String.valueOf(var6) + "; penalty-cleared=" + var8);
            this.message(var1, var8 ? "cleared-admin" : "clear-error");
         } else {
            this.message(var1, "admin-status", Map.of("uuid", var6.toString(), "seconds", Integer.toString(this.state.seconds(var6, System.nanoTime())), "pending", this.penalties.pending(var6) ? "да" : "нет"));
         }

         return true;
      } else {
         this.message(var1, "usage");
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      if (!var1.hasPermission("morhollow.combat.admin")) {
         return List.of();
      } else if (var4.length == 1) {
         return List.of("status", "clear").stream().filter((var1x) -> var1x.startsWith(var4[0].toLowerCase(Locale.ROOT))).toList();
      } else {
         return var4.length == 2 ? Bukkit.getOnlinePlayers().stream().map(Player::getName).filter((var1x) -> var1x.toLowerCase(Locale.ROOT).startsWith(var4[1].toLowerCase(Locale.ROOT))).sorted().toList() : List.of();
      }
   }

   private static enum LogoutPolicy {
      RESUME,
      REJOIN_DEATH;

      // $FF: synthetic method
      private static LogoutPolicy[] $values() {
         return new LogoutPolicy[]{RESUME, REJOIN_DEATH};
      }
   }
}
