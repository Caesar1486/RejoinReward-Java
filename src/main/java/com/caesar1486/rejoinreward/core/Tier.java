package com.caesar1486.rejoinreward.core;

/** 一个档位：离开天数 ≥ minDays 才可达，取满足条件的最高档。 */
public final class Tier {
    public final int minDays;
    public final String title;
    public final java.util.List<ItemSpec> items;
    /** 额外发放的金币数量；0 表示这一档只发方块。 */
    public final long coins;

    public Tier(int minDays, String title, java.util.List<ItemSpec> items) {
        this(minDays, title, items, 0L);
    }

    public Tier(int minDays, String title, java.util.List<ItemSpec> items, long coins) {
        this.minDays = minDays;
        this.title = title;
        this.items = items;
        this.coins = Math.max(0L, coins);
    }

    public Tier withItems(java.util.List<ItemSpec> newItems) {
        return new Tier(minDays, title, newItems, coins);
    }
}
