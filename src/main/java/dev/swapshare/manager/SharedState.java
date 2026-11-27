package dev.swapshare.manager;

import dev.swapshare.SwapSharePlugin;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.util.*;

/** Canonical inventory snapshot with one-tick, debounced fan-out. */
public final class SharedState {
    private final SwapSharePlugin plugin;
    private ItemStack[] contents = new ItemStack[41];
    private float exp, saturation=5f; private int level, food=20;
    private double health=20; private boolean initialized, syncing, scheduled; private Player pendingActor;
    public SharedState(SwapSharePlugin plugin){this.plugin=plugin;}
    public boolean isSyncing(){return syncing;}
    public void seed(Player p){if(p!=null){capture(p);syncAll(p.getUniqueId());setHealth(health,p.getUniqueId());}}
    public void capture(Player p){
        ItemStack[] main=p.getInventory().getStorageContents(), armor=p.getInventory().getArmorContents();
        contents=new ItemStack[main.length+armor.length+1];
        for(int i=0;i<main.length;i++)contents[i]=copy(main[i]);
        for(int i=0;i<armor.length;i++)contents[main.length+i]=copy(armor[i]);
        contents[contents.length-1]=copy(p.getInventory().getItemInOffHand());
        if(plugin.getConfig().getBoolean("share-xp")){exp=p.getExp();level=p.getLevel();}
        if(plugin.getConfig().getBoolean("share-food",true)){food=p.getFoodLevel();saturation=p.getSaturation();}
        health=Math.min(p.getHealth(),maxHealth(p));initialized=true;
    }
    public void scheduleFrom(Player actor){
        if(syncing||actor==null||!actor.isOnline())return; pendingActor=actor; if(scheduled)return; scheduled=true;
        plugin.getServer().getScheduler().runTask(plugin,()->{scheduled=false;Player source=pendingActor;pendingActor=null;if(!syncing&&source!=null&&source.isOnline()){capture(source);syncAll(source.getUniqueId());}});
    }
    public void syncTo(Player p){if(p==null||!p.isOnline()||!initialized)return; syncing=true;
        try{
            int main=p.getInventory().getStorageContents().length; ItemStack[] m=new ItemStack[main];
            for(int i=0;i<main&&i<contents.length;i++)m[i]=copy(contents[i]); p.getInventory().setStorageContents(m);
            int start=main; ItemStack[] armor=new ItemStack[4];
            for(int i=0;i<4;i++)if(start+i<contents.length-1)armor[i]=copy(contents[start+i]);
            p.getInventory().setArmorContents(armor);p.getInventory().setItemInOffHand(copy(contents[contents.length-1]));
            if(plugin.getConfig().getBoolean("share-xp")){p.setExp(exp);p.setLevel(level);}
            if(plugin.getConfig().getBoolean("share-food",true)){p.setFoodLevel(food);p.setSaturation(saturation);}
        }finally{syncing=false;}
    }
    private ItemStack copy(ItemStack i){return i==null?null:i.clone();}
    public void syncAll(UUID except){if(!initialized)return;for(UUID id:plugin.game().participants()){Player p=plugin.getServer().getPlayer(id);if(p!=null&&!id.equals(except))syncTo(p);}}
    public void reconcile(){if(initialized)for(UUID id:plugin.game().participants()){Player p=plugin.getServer().getPlayer(id);if(p!=null&&!p.isDead()){syncTo(p);if(p.getGameMode()!=GameMode.CREATIVE&&p.getGameMode()!=GameMode.SPECTATOR&&health>0)p.setHealth(Math.min(health,maxHealth(p)));}}}
    public double maxHealth(Player p){var a=p.getAttribute(Attribute.MAX_HEALTH);return a==null?20:a.getValue();}
    public double health(){return health;}
    public void setHealth(double h,UUID except){health=Math.max(0,h);for(UUID id:plugin.game().participants()){if(except!=null&&id.equals(except))continue;Player p=plugin.getServer().getPlayer(id);if(p!=null&&!p.isDead()&&p.getGameMode()!=GameMode.CREATIVE&&p.getGameMode()!=GameMode.SPECTATOR)p.setHealth(Math.min(health,maxHealth(p)));}}
    public void setFullHealth(){health=20;for(UUID id:plugin.game().participants()){Player p=plugin.getServer().getPlayer(id);if(p!=null&&!p.isDead())p.setHealth(Math.min(20,maxHealth(p)));}}
}
