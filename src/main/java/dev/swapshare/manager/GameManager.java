package dev.swapshare.manager;

import dev.swapshare.SwapSharePlugin;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import java.io.File;
import java.io.IOException;
import java.util.*;

public final class GameManager {
    private final SwapSharePlugin plugin; private final SharedState shared; private final ScoreboardManager boards;
    private final Set<UUID> participants=new LinkedHashSet<>(); private final File file;
    private boolean running,paused,swapping; private int secondsLeft,elapsed,swapsDone; private BukkitTask clock,maintenance,boardTask; private SwapManager swaps; private final Map<UUID,PersonalState> personal=new HashMap<>(); private final NamespacedKey participantKey;
    public GameManager(SwapSharePlugin p,SharedState s,ScoreboardManager b){plugin=p;shared=s;boards=b;file=new File(p.getDataFolder(),"participants.yml");participantKey=new NamespacedKey(p,"participant");}
    public void setSwapManager(SwapManager s){swaps=s;}
    public Set<UUID> participants(){return Collections.unmodifiableSet(participants);} public boolean isParticipant(UUID id){return participants.contains(id);} public boolean running(){return running;} public boolean paused(){return paused;} public boolean swapping(){return swapping;}
    public int swapsDone(){return swapsDone;} public int onlineCount(){int n=0;for(UUID id:participants)if(Bukkit.getPlayer(id)!=null)n++;return n;}
    public String status(){return !running?"STOPPED":paused?"PAUSED":"RUNNING";}
    public String nextSwapText(){return String.format(Locale.US,"%02d:%02d",secondsLeft/60,secondsLeft%60);}
    public String elapsedText(){return String.format(Locale.US,"%02d:%02d",elapsed/60,elapsed%60);}
    public void loadParticipants(){participants.clear();if(file.exists()){YamlConfiguration y=YamlConfiguration.loadConfiguration(file);for(String s:y.getStringList("participants"))try{participants.add(UUID.fromString(s));}catch(IllegalArgumentException ignored){}}for(Player p:Bukkit.getOnlinePlayers())if(participants.contains(p.getUniqueId()))p.getPersistentDataContainer().set(participantKey,PersistentDataType.BYTE,(byte)1);}
    public void saveParticipants(){if(!plugin.getDataFolder().exists())plugin.getDataFolder().mkdirs();YamlConfiguration y=new YamlConfiguration();y.set("participants",participants.stream().map(UUID::toString).toList());try{y.save(file);}catch(IOException e){plugin.getLogger().severe("Could not save participants: "+e.getMessage());}}
    public void start(Player source){for(Player p:Bukkit.getOnlinePlayers()){personal.put(p.getUniqueId(),new PersonalState(p));participants.add(p.getUniqueId());p.getPersistentDataContainer().set(participantKey,PersistentDataType.BYTE,(byte)1);}if(source!=null)shared.seed(source);else if(!Bukkit.getOnlinePlayers().isEmpty())shared.seed(Bukkit.getOnlinePlayers().iterator().next());running=true;paused=false;swapsDone=0;if(swaps!=null)swaps.resetHistory();secondsLeft=plugin.getConfig().getInt("swap-interval-seconds",480);elapsed=0;for(UUID id:participants){Player p=Bukkit.getPlayer(id);if(p!=null){shared.syncTo(p);boards.show(p);}}saveParticipants();restartClock();}
    public void stop(){running=false;paused=false;cancelClock();boards.removeAll();saveParticipants();}
    public void pause(){if(running)paused=true;}
    public void resume(){if(running)paused=false;}
    public void add(Player p){personal.putIfAbsent(p.getUniqueId(),new PersonalState(p));participants.add(p.getUniqueId());p.getPersistentDataContainer().set(participantKey,PersistentDataType.BYTE,(byte)1);if(running){shared.syncTo(p);p.setHealth(Math.min(shared.health(),shared.maxHealth(p)));boards.show(p);}saveParticipants();}
    public void remove(Player p){participants.remove(p.getUniqueId());p.getPersistentDataContainer().remove(participantKey);boards.remove(p.getUniqueId());PersonalState state=personal.remove(p.getUniqueId());if(state!=null)state.restore(p);saveParticipants();}
    public void onJoin(Player p){if(!isParticipant(p.getUniqueId()))return;p.getPersistentDataContainer().set(participantKey,PersistentDataType.BYTE,(byte)1);if(running){shared.syncTo(p);boards.show(p);p.setHealth(Math.min(shared.health(),shared.maxHealth(p)));}}
    public void startMaintenance(){if(maintenance!=null)maintenance.cancel();if(boardTask!=null)boardTask.cancel();int interval=Math.max(1,plugin.getConfig().getInt("reconcile-interval-ticks",20));maintenance=Bukkit.getScheduler().runTaskTimer(plugin,()->{if(running)shared.reconcile();},interval,interval);boardTask=Bukkit.getScheduler().runTaskTimer(plugin,()->{if(running)boards.updateAll();},20,20);}
    public void restartClock(){cancelClock();clock=Bukkit.getScheduler().runTaskTimer(plugin,()->tick(),20,20);}
    private void tick(){if(!running||paused)return;int online=onlineCount();if(plugin.getConfig().getBoolean("pause-when-alone",true)&&online<2){boards.updateAll();return;}elapsed++;secondsLeft--;
        List<Integer>warnings=plugin.getConfig().getIntegerList("countdown-warning-seconds");if(warnings.contains(secondsLeft))for(UUID id:participants){Player p=Bukkit.getPlayer(id);if(p!=null){String title=plugin.getConfig().getString("titles.countdown","<gold>Swap in {seconds}s</gold>").replace("{seconds}",String.valueOf(secondsLeft));p.showTitle(net.kyori.adventure.title.Title.title(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(title),net.kyori.adventure.text.Component.empty()));p.playSound(p.getLocation(),org.bukkit.Sound.valueOf(plugin.getConfig().getString("sounds.countdown","BLOCK_NOTE_BLOCK_PLING")),1,1);}}
        if(secondsLeft<=0){if(swaps!=null)swaps.swap();secondsLeft=plugin.getConfig().getInt("swap-interval-seconds",480);}boards.updateAll();}
    public void markSwap(){swapsDone++;}
    public void setSwapping(boolean v){swapping=v;}
    public void reloadConfigAndTasks(){plugin.reloadConfig();restartClock();for(UUID id:participants){Player p=Bukkit.getPlayer(id);if(p!=null&&running)boards.show(p);}startMaintenance();}
    private void cancelClock(){if(clock!=null){clock.cancel();clock=null;}}
    private static final class PersonalState {
        final org.bukkit.inventory.ItemStack[] main, armor; final org.bukkit.inventory.ItemStack offhand; final double health; final int food,level; final float exp,saturation;
        PersonalState(Player p){main=cloneItems(p.getInventory().getStorageContents());armor=cloneItems(p.getInventory().getArmorContents());offhand=p.getInventory().getItemInOffHand()==null?null:p.getInventory().getItemInOffHand().clone();health=p.getHealth();food=p.getFoodLevel();level=p.getLevel();exp=p.getExp();saturation=p.getSaturation();}
        static org.bukkit.inventory.ItemStack[] cloneItems(org.bukkit.inventory.ItemStack[] a){org.bukkit.inventory.ItemStack[] b=new org.bukkit.inventory.ItemStack[a.length];for(int i=0;i<a.length;i++)b[i]=a[i]==null?null:a[i].clone();return b;}
        void restore(Player p){if(p.isDead())return;p.getInventory().setStorageContents(main);p.getInventory().setArmorContents(armor);p.getInventory().setItemInOffHand(offhand);var a=p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);p.setHealth(Math.min(health,a==null?20.0:a.getValue()));p.setFoodLevel(food);p.setSaturation(saturation);p.setLevel(level);p.setExp(exp);}
    }
    public void shutdown(){cancelClock();if(maintenance!=null)maintenance.cancel();if(boardTask!=null)boardTask.cancel();boards.removeAll();saveParticipants();}
}
