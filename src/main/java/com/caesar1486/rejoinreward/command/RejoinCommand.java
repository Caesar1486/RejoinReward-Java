package com.caesar1486.rejoinreward.command;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import com.caesar1486.rejoinreward.RejoinRewardPlugin;

/** /rejoin 玩家指令与 /rejoinadm 管理指令。 */
public final class RejoinCommand {

    private final RejoinRewardPlugin plugin;

    public RejoinCommand(RejoinRewardPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean handle(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("rejoinadm")) return admin(sender, args);
        if (!(sender instanceof Player)) {
            sender.sendMessage("该命令只能由玩家执行");
            return true;
        }
        Player player = (Player) sender;

        if (args.length == 0 || args[0].equalsIgnoreCase("claim")) {
            RejoinRewardPlugin.Outcome outcome = plugin.claim(player);
            player.sendMessage(outcome.ok ? "[回归奖励] " + outcome.message : "[回归奖励] " + outcome.message);
            return true;
        }
        if (args[0].equalsIgnoreCase("info")) {
            player.sendMessage("回归奖励：" + (plugin.config().enabled ? "启用" : "关闭")
                    + "，自动发放：" + (plugin.config().autoClaim ? "开" : "关"));
            player.sendMessage("最低档：" + plugin.config().minDays + " 天，共 " + plugin.config().tiers.size() + " 档");
            player.sendMessage("台账人数：" + plugin.store().size());
            return true;
        }
        sendHelp(player);
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("/rejoin           领取本次回归奖励");
        sender.sendMessage("/rejoin info      查看档位与台账概况");
        sender.sendMessage("/rejoin help      显示本帮助");
        sender.sendMessage("管理：/rejoinadm status|reload|reset <玩家>|resetall");
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("rejoin.admin")) {
            sender.sendMessage("你没有权限执行该命令");
            return true;
        }
        String sub = args.length == 0 ? "status" : args[0].toLowerCase();
        switch (sub) {
            case "status": {
                sender.sendMessage("enabled=" + plugin.config().enabled
                        + " autoClaim=" + plugin.config().autoClaim
                        + " minDays=" + plugin.config().minDays
                        + " tiers=" + plugin.config().tiers.size()
                        + " records=" + plugin.store().size()
                        + " economy=" + (plugin.config().economyEnabled ? plugin.config().payCommand : "off")
                        + " warnings=" + plugin.warnings().size());
                return true;
            }
            case "reload": {
                plugin.loadConfig();
                sender.sendMessage("配置已重新加载");
                return true;
            }
            case "reset": {
                if (args.length < 2) {
                    sender.sendMessage("用法：/rejoinadm reset <玩家>");
                    return true;
                }
                var record = plugin.store().findByName(args[1]);
                if (record == null) {
                    sender.sendMessage("台账里没有 " + args[1]);
                    return true;
                }
                var copy = record.copy();
                copy.lastClaimDays = 0;
                copy.lastClaimAt = 0L;
                copy.pendingDays = 0;
                plugin.store().replaceByName(args[1], copy);
                sender.sendMessage("已重置 " + args[1] + " 的领取标记");
                return true;
            }
            case "resetall": {
                plugin.store().clear();
                sender.sendMessage("已清空全部回归记录");
                return true;
            }
            default:
                sendHelp(sender);
                return true;
        }
    }
}
