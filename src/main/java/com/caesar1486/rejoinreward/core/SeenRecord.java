package com.caesar1486.rejoinreward.core;

/** 台账记录：上次在线、上次领取档位与时间、待领取档位、累计回归次数。 */
public final class SeenRecord {
    public String name = "";
    public long lastSeen = 0L;
    public int lastClaimDays = 0;
    public long lastClaimAt = 0L;
    public int pendingDays = 0;
    public int returns = 0;

    public SeenRecord copy() {
        SeenRecord out = new SeenRecord();
        out.name = name;
        out.lastSeen = lastSeen;
        out.lastClaimDays = lastClaimDays;
        out.lastClaimAt = lastClaimAt;
        out.pendingDays = pendingDays;
        out.returns = returns;
        return out;
    }
}
