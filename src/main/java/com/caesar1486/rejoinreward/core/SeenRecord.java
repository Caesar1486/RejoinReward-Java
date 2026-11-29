package com.caesar1486.rejoinreward.core;

/** 台账记录：上次在线、上次领取档位与时间、待领取的方块档位与金币、累计回归次数。 */
public final class SeenRecord {
    public String name = "";
    public long lastSeen = 0L;
    public int lastClaimDays = 0;
    public long lastClaimAt = 0L;
    /** 因背包满而挂起的方块档位（档位天数，0 表示没有）。 */
    public int pendingDays = 0;
    /** 因经济插件不可用而挂起的金币数额。 */
    public long pendingCoins = 0L;
    public int returns = 0;

    public SeenRecord copy() {
        SeenRecord out = new SeenRecord();
        out.name = name;
        out.lastSeen = lastSeen;
        out.lastClaimDays = lastClaimDays;
        out.lastClaimAt = lastClaimAt;
        out.pendingDays = pendingDays;
        out.pendingCoins = pendingCoins;
        out.returns = returns;
        return out;
    }

    public boolean hasPending() {
        return pendingDays > 0 || pendingCoins > 0L;
    }
}
