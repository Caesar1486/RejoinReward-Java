package com.caesar1486.rejoinreward.listener;

import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import com.caesar1486.rejoinreward.RejoinRewardPlugin;

/** 登录与退出：登录时判定并（可选）自动发放，退出时回写离开时间。 */
public final class JoinListener implements Listener {

    private final RejoinRewardPlugin plugin;

    public JoinListener(RejoinRewardPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.handleJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.handleLeave(event.getPlayer());
    }
}
