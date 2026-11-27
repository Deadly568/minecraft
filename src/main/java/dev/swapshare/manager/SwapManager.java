package dev.swapshare.manager;

import dev.swapshare.SwapSharePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import java.util.*;

/** Snapshot-first Sattolo cycle swaps; teleports are asynchronous and never block the tick thread. */
public final class SwapManager {
    private final SwapSharePlugin plugin; private final GameManager game; private final Deque<Map<UUID,UUID>> history=new ArrayDeque<>(); private final Random random=new Random();
    public SwapManager(SwapSharePlugin p,GameManager g){plugin=p;game=g;}
    public void resetHistory(){history.clear();}
    public void swap(){if(game.swapping())return;List<Player> players=new ArrayList<>();for(UUID id:game.participants()){Player p=Bukkit.getPlayer(id);if(p!=null&&p.isOnline())players.add(p);}if(players.size()<2){plugin.getLogger().warning("Swap skipped: fewer than two participants online.");return;}
        game.setSwapping(true);if(plugin.getConfig().getBoolean("debug",false))plugin.getLogger().info("Starting swap round for "+players.size()+" participants.");Map<UUID,Location> snapshots=new LinkedHashMap<>();for(Player p:players){if(p.getVehicle()!=null)p.leaveVehicle();p.eject();snapshots.put(p.getUniqueId(),p.getLocation().clone());}
        List<UUID> ids=new ArrayList<>(snapshots.keySet());Map<UUID,UUID> mapping=choose(ids);List<java.util.concurrent.CompletableFuture<Boolean>> futures=new ArrayList<>();
        for(Player p:players){UUID target=mapping.get(p.getUniqueId());Location destination=snapshots.get(target);p.setFallDistance(0);p.setVelocity(new Vector(0,0,0));futures.add(p.teleportAsync(destination));}
        java.util.concurrent.CompletableFuture.allOf(futures.toArray(java.util.concurrent.CompletableFuture[]::new)).whenComplete((v,error)->{if(!plugin.isEnabled())return;Bukkit.getScheduler().runTask(plugin,()->{
            for(Player p:players)if(p.isOnline()){p.setFallDistance(0);p.setVelocity(new Vector(0,0,0));p.playSound(p.getLocation(),Sound.valueOf(plugin.getConfig().getString("sounds.swapped","ENTITY_ENDERMAN_TELEPORT")),1,1);p.showTitle(net.kyori.adventure.title.Title.title(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(plugin.getConfig().getString("titles.swapped","<green>SWAP!</green>")),net.kyori.adventure.text.Component.empty()));p.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(plugin.getConfig().getString("messages.prefix")+plugin.getConfig().getString("messages.swap-complete","<green>Everyone has been swapped!")));}
            history.addFirst(mapping);while(history.size()>Math.max(0,plugin.getConfig().getInt("swap-history-size",2)))history.removeLast();game.markSwap();game.setSwapping(false);
            if(error!=null)plugin.getLogger().warning("One or more swap teleports failed: "+error.getMessage());
        });});
    }
    private Map<UUID,UUID> choose(List<UUID> ids){if(ids.size()==2){Map<UUID,UUID> m=new LinkedHashMap<>();m.put(ids.get(0),ids.get(1));m.put(ids.get(1),ids.get(0));return m;}
        Map<UUID,UUID> best=null;int bestScore=Integer.MAX_VALUE;
        for(int attempt=0;attempt<50;attempt++){List<UUID> shuffled=new ArrayList<>(ids); // Sattolo: each position swaps only with a lower index.
            for(int i=shuffled.size()-1;i>0;i--){int j=random.nextInt(i);Collections.swap(shuffled,i,j);}
            Map<UUID,UUID> candidate=new LinkedHashMap<>();for(int i=0;i<ids.size();i++)candidate.put(ids.get(i),shuffled.get(i));
            int score=repeatScore(candidate);if(score<bestScore){best=candidate;bestScore=score;}if(score==0)return candidate;
        }return best==null?Map.of():best;
    }
    private int repeatScore(Map<UUID,UUID> candidate){int score=0;for(Map<UUID,UUID> old:history)for(var e:candidate.entrySet())if(Objects.equals(old.get(e.getKey()),e.getValue()))score++;return score;}
}
