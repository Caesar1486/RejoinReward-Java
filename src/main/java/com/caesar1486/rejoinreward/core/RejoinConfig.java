package com.caesar1486.rejoinreward.core;

import java.util.ArrayList;
import java.util.List;

/** 全局配置：开关、最低档、自动发放、经济插件命令、档位表。 */
public final class RejoinConfig {
    public boolean enabled = true;
    public boolean autoClaim = true;
    public int minDays = 30;

    /** 是否启用金币发放。关闭时带 coins 的档位只发方块。 */
    public boolean economyEnabled = false;

    /**
     * 经济插件收款命令模板，{player} 与 {amount} 会被替换。
     * 默认适配 Nukkit EconomyAPI：givemoney {player} {amount}
     */
    public String payCommand = "";

    public final List<Tier> tiers = new ArrayList<>();
}
