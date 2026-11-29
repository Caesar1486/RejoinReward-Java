package com.caesar1486.rejoinreward.core;

/** 一次登录时的领取判定结果，与 C++ 版 decide() 一一对应。 */
public final class ClaimDecision {
    public final boolean eligible;
    public final int tierDays;
    public final boolean pending;
    public final String reason;

    public ClaimDecision(boolean eligible, int tierDays, boolean pending, String reason) {
        this.eligible = eligible;
        this.tierDays = tierDays;
        this.pending = pending;
        this.reason = reason;
    }

    public static ClaimDecision no(String reason) {
        return new ClaimDecision(false, 0, false, reason);
    }
}
