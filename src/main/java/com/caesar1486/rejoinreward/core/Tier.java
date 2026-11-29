package com.caesar1486.rejoinreward.core;

import java.util.List;

/** 一个档位：离开天数 ≥ minDays 才可达，取满足条件的最高档。 */
public final class Tier {
    public final int minDays;
    public final String title;
    public final List<ItemSpec> items;

    public Tier(int minDays, String title, List<ItemSpec> items) {
        this.minDays = minDays;
        this.title = title;
        this.items = items;
    }
}
