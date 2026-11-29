package com.caesar1486.rejoinreward.core;

import java.util.ArrayList;
import java.util.List;

/** 全局配置：开关、最低档、自动发放、档位表。 */
public final class RejoinConfig {
    public boolean enabled = true;
    public boolean autoClaim = true;
    public int minDays = 30;
    public final List<Tier> tiers = new ArrayList<>();
}
