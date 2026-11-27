package dev.swapshare.listener;

import dev.swapshare.SwapSharePlugin;
import dev.swapshare.manager.GameManager;
import dev.swapshare.manager.SharedState;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import java.util.UUID;

public final class GameListener implements Listener {
    private final SwapSharePlugin plugin; private final GameManager game; private final SharedState shared; private boolean deathGuard;
    public GameListener(SwapSharePlugin p,GameManager g,SharedState s){plugin=p;game=g;shared=s;}
    private boolean active(Player p){return p!=null&&game.running()&&game.isParticipant(p.getUniqueId())&&!shared.isSyncing();}
    private void changed(Player p){if(active(p))shared.scheduleFrom(p);}
    @EventHandler public void join(PlayerJoinEvent e){Bukkit.getScheduler().runTask(plugin,()->game.onJoin(e.getPlayer()));}
    @EventHandler public void quit(PlayerQuitEvent e){/* UUID intentionally retained for reconnect. */}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void click(InventoryClickEvent e){if(e.getWhoClicked() instanceof Player p)changed(p);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void drag(InventoryDragEvent e){if(e.getWhoClicked() instanceof Player p)changed(p);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void creative(InventoryCreativeEvent e){changed(e.getWhoClicked());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void drop(PlayerDropItemEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void pickup(EntityPickupItemEvent e){if(e.getEntity() instanceof Player p)changed(p);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void place(BlockPlaceEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void consume(PlayerItemConsumeEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void breakItem(PlayerItemBreakEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void damageItem(PlayerItemDamageEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void swapHand(PlayerSwapHandItemsEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void interact(PlayerInteractEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void craft(CraftItemEvent e){if(e.getWhoClicked() instanceof Player p)changed(p);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void furnace(FurnaceExtractEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void bucketEmpty(PlayerBucketEmptyEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void bucketFill(PlayerBucketFillEvent e){changed(e.getPlayer());}

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void damage(EntityDamageEvent e){
        if(!(e.getEntity() instanceof Player p)||!active(p)||p.getGameMode()==GameMode.CREATIVE||p.getGameMode()==GameMode.SPECTATOR)return;
        Bukkit.getScheduler().runTask(plugin,()->{if(!p.isOnline()||deathGuard)return;double hp=Math.max(0,p.getHealth());if(hp>0||plugin.getConfig().getBoolean("shared-death",true))shared.setHealth(hp,p.getUniqueId());if(hp>0){for(UUID id:game.participants()){Player other=Bukkit.getPlayer(id);if(other!=null&&other!=p&&other.getGameMode()!=GameMode.CREATIVE&&other.getGameMode()!=GameMode.SPECTATOR){other.sendHurtAnimation(0);other.playSound(other.getLocation(),Sound.valueOf(plugin.getConfig().getString("sounds.hurt","ENTITY_PLAYER_HURT")),1,1);}}}else if(plugin.getConfig().getBoolean("shared-death",true))killAll(p);});
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void resurrect(EntityResurrectEvent e){if(e.getEntity() instanceof Player p)changed(p);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void food(org.bukkit.event.entity.FoodLevelChangeEvent e){if(e.getEntity() instanceof Player p)changed(p);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void xp(PlayerExpChangeEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void level(PlayerLevelChangeEvent e){changed(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void regain(EntityRegainHealthEvent e){if(!(e.getEntity() instanceof Player p)||!active(p))return;Bukkit.getScheduler().runTask(plugin,()->{if(p.isOnline()&&!p.isDead()){shared.setHealth(p.getHealth(),p.getUniqueId());}});}
    @EventHandler(priority=EventPriority.MONITOR) public void death(PlayerDeathEvent e){Player p=e.getEntity();if(active(p)&&plugin.getConfig().getBoolean("shared-death",true)&&!deathGuard)Bukkit.getScheduler().runTask(plugin,()->killAll(p));}
    private void killAll(Player cause){if(deathGuard)return;deathGuard=true;try{for(UUID id:game.participants()){Player p=Bukkit.getPlayer(id);if(p!=null&&p.isOnline()&&p.getGameMode()!=GameMode.CREATIVE&&p.getGameMode()!=GameMode.SPECTATOR&&p.getHealth()>0)p.setHealth(0);}}finally{Bukkit.getScheduler().runTask(plugin,()->deathGuard=false);}}
    @EventHandler public void respawn(PlayerRespawnEvent e){if(!game.isParticipant(e.getPlayer().getUniqueId()))return;Bukkit.getScheduler().runTask(plugin,()->{if(!e.getPlayer().isOnline())return;if(game.running()){shared.syncTo(e.getPlayer());if(plugin.getConfig().getBoolean("shared-death",true))shared.setFullHealth();else e.getPlayer().setHealth(Math.min(shared.health(),shared.maxHealth(e.getPlayer())));}});}
    @EventHandler public void changedWorld(PlayerChangedWorldEvent e){if(game.running()&&game.isParticipant(e.getPlayer().getUniqueId()))Bukkit.getScheduler().runTask(plugin,()->shared.syncTo(e.getPlayer()));}
}
