package com.caesar1486.rejoinreward.core;

/** 领取判定：待领取补发 → 最低档门槛 → 同档位冷却。纯函数。 */
public final class ClaimRules {

    private ClaimRules() {}

    public static ClaimDecision decide(SeenRecord record, long now, RejoinConfig config) {
        if (!config.enabled) return ClaimDecision.no("回归奖励已关闭");

        if (record != null && record.pendingDays > 0) {
            return new ClaimDecision(true, record.pendingDays, true, "");
        }
        if (record == null || record.lastSeen <= 0L) {
            return ClaimDecision.no("首次进入服务器，没有上次在线记录");
        }

        long days = TierRules.daysSince(now, record.lastSeen);
        if (days < config.minDays) {
            return ClaimDecision.no("距离上次在线 " + days + " 天，未达最低档 " + config.minDays + " 天");
        }

        Tier tier = TierRules.tierFor(config.tiers, days);
        if (tier == null) return ClaimDecision.no("没有匹配的档位（检查配置里的 tiers）");

        if (record.lastClaimDays == tier.minDays && record.lastClaimAt > 0L
                && now - record.lastClaimAt < (long) tier.minDays * 86400L) {
            return ClaimDecision.no("「" + tier.title + "」已在 " + record.lastClaimDays + " 天档领取过，冷却未结束");
        }

        return new ClaimDecision(true, tier.minDays, false, "");
    }
}
