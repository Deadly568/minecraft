package dev.swapshare.command;

import dev.swapshare.SwapSharePlugin;
import dev.swapshare.manager.*;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.*;
import java.util.stream.Collectors;

public final class SwapCommands implements CommandExecutor, TabCompleter {
    private final SwapSharePlugin plugin; private final GameManager game; private final SharedState shared; private final SwapManager swaps; private final MiniMessage mm=MiniMessage.miniMessage();
    public SwapCommands(SwapSharePlugin p,GameManager g,SharedState s,SwapManager sw){plugin=p;game=g;shared=s;swaps=sw;}
    private void msg(CommandSender s,String key){s.sendMessage(mm.deserialize(plugin.getConfig().getString("messages.prefix","<gold>[SwapShare]</gold> ")+plugin.getConfig().getString("messages."+key,"<red>Missing message: "+key)));}
    private void msg(CommandSender s,String key,String player){s.sendMessage(mm.deserialize(plugin.getConfig().getString("messages.prefix","<gold>[SwapShare]</gold> ")+plugin.getConfig().getString("messages."+key).replace("{player}",player)));}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        String c=command.getName().toLowerCase(Locale.ROOT);
        if(c.equals("list")){if(!sender.hasPermission("swapshare.list")){msg(sender,"no-permission");return true;}sender.sendMessage(mm.deserialize("<gold>Participants ("+game.participants().size()+"):</gold>"));for(UUID id:game.participants()){Player p=Bukkit.getPlayer(id);sender.sendMessage(mm.deserialize((p==null?"<gray>● ":"<green>● ")+(p==null?id.toString():p.getName())));}return true;}
        if(!sender.hasPermission("swapshare.admin")){msg(sender,"no-permission");return true;}
        switch(c){
            case "start"->{if(game.running()){msg(sender,"already-running");return true;}Player source=sender instanceof Player p?p:null;game.start(source);sender.sendMessage(mm.deserialize(plugin.getConfig().getString("messages.prefix")+plugin.getConfig().getString("messages.started").replace("{count}",String.valueOf(game.participants().size()))));}
            case "stop"->{if(!game.running()){msg(sender,"not-running");return true;}game.stop();msg(sender,"stopped");}
            case "pause"->{if(!game.running()){msg(sender,"not-running");return true;}game.pause();msg(sender,"paused");}
            case "resume"->{if(!game.running()){msg(sender,"not-running");return true;}game.resume();msg(sender,"resumed");}
            case "add"->{if(args.length<1){sender.sendMessage("Usage: /add <player>");return true;}Player p=Bukkit.getPlayerExact(args[0]);if(p==null){msg(sender,"not-found");return true;}game.add(p);msg(sender,"added",p.getName());}
            case "remove"->{if(args.length<1){sender.sendMessage("Usage: /remove <player>");return true;}Player p=Bukkit.getPlayerExact(args[0]);if(p==null){msg(sender,"not-found");return true;}game.remove(p);msg(sender,"removed",p.getName());}
            case "reload"->{game.loadParticipants();msg(sender,"reloaded");}
            case "forceload"->{game.reloadConfigAndTasks();msg(sender,"config-reloaded");}
            case "swapnow"->{swaps.swap();}
            case "swapshare"->{msg(sender,"help");}
            default->{msg(sender,"help");}
        }return true;
    }
    @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){if(args.length==1&&List.of("add","remove").contains(command.getName().toLowerCase(Locale.ROOT)))return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n->n.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))).collect(Collectors.toList());return List.of();}
}
