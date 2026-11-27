package dev.swapshare.manager;

import dev.swapshare.SwapSharePlugin;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;
import java.util.*;

/** Stable per-player sidebars: line entries and scores never change during refreshes. */
public final class ScoreboardManager {
    private final SwapSharePlugin plugin; private final Map<UUID,Scoreboard> boards=new HashMap<>(); private final MiniMessage mm=MiniMessage.miniMessage();
    public ScoreboardManager(SwapSharePlugin plugin){this.plugin=plugin;}
    public void show(Player p){if(p==null)return;Scoreboard b=Bukkit.getScoreboardManager().getNewScoreboard();Objective o=b.registerNewObjective("swapshare",Criteria.DUMMY,mm.deserialize(plugin.getConfig().getString("scoreboard.title","<gold><bold>SWAP SHARE</bold></gold>")));o.setDisplaySlot(DisplaySlot.SIDEBAR);
        List<String> lines=plugin.getConfig().getStringList("scoreboard.lines");for(int i=0;i<lines.size();i++){String entry="§"+Integer.toHexString(i)+"§r";Team t=b.registerNewTeam("line"+i);t.addEntry(entry);o.getScore(entry).setScore(lines.size()-i);}boards.put(p.getUniqueId(),b);p.setScoreboard(b);update(p);}
    public void update(Player p){Scoreboard b=boards.get(p.getUniqueId());if(b==null)return;List<String> lines=plugin.getConfig().getStringList("scoreboard.lines");for(int i=0;i<lines.size();i++){Team t=b.getTeam("line"+i);if(t==null)continue;String line=lines.get(i).replace("{status}",plugin.game().status()).replace("{next}",plugin.game().nextSwapText()).replace("{health}",String.format(Locale.US,"%.1f",plugin.shared().health()/2)).replace("{online}",String.valueOf(plugin.game().onlineCount())).replace("{total}",String.valueOf(plugin.game().participants().size())).replace("{swaps}",String.valueOf(plugin.game().swapsDone())).replace("{elapsed}",plugin.game().elapsedText());t.prefix(mm.deserialize(line));}}
    public void updateAll(){for(UUID id:new ArrayList<>(boards.keySet())){Player p=Bukkit.getPlayer(id);if(p!=null)update(p);}}
    public void remove(UUID id){boards.remove(id);Player p=Bukkit.getPlayer(id);if(p!=null)p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());}
    public void removeAll(){for(UUID id:new ArrayList<>(boards.keySet()))remove(id);}
}
