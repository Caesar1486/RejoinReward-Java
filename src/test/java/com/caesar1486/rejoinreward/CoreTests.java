package com.caesar1486.rejoinreward;

import com.caesar1486.rejoinreward.core.ClaimDecision;
import com.caesar1486.rejoinreward.core.ClaimRules;
import com.caesar1486.rejoinreward.core.ItemSpec;
import com.caesar1486.rejoinreward.core.RejoinConfig;
import com.caesar1486.rejoinreward.core.SeenRecord;
import com.caesar1486.rejoinreward.core.Tier;
import com.caesar1486.rejoinreward.core.TierRules;

/** 纯逻辑单测：不依赖服务端，直接 java 运行。 */
public final class CoreTests {

    private static int checks = 0;
    private static int failures = 0;

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }

    private static final long DAY = 86400L;

    private static RejoinConfig base() {
        RejoinConfig config = new RejoinConfig();
        config.minDays = 30;
        config.tiers.add(new Tier(30, "归来", ItemSpec.list(new ItemSpec("minecraft:iron_block", 8))));
        config.tiers.add(new Tier(90, "久别", ItemSpec.list(new ItemSpec("minecraft:diamond_block", 2))));
        return config;
    }

    public static void main(String[] args) {
        long now = 300 * DAY;
        RejoinConfig config = base();

        check(TierRules.daysSince(100 * DAY, 70 * DAY) == 30, "70 天前 -> 30");
        check(TierRules.daysSince(70 * DAY, 0) == 0, "无记录 -> 0");
        check(TierRules.tierFor(config.tiers, 29) == null, "29 天无档位");
        check(TierRules.tierFor(config.tiers, 365).minDays == 90, "365 天命中最高档");

        TierRules.Normalized normalized = TierRules.normalize(new RejoinConfig());
        check(normalized.config.tiers.size() == 5, "空表回退五档");
        boolean hasBlock = false;
        for (ItemSpec item : normalized.config.tiers.get(0).items) {
            if (item.type.contains("_block")) hasBlock = true;
            check(item.count >= 1 && item.count <= 64, "方块数量钳制");
            check(TierRules.isValidItemId(item.type), "内置标识合法");
        }
        check(hasBlock, "默认奖励是方块资源");

        RejoinConfig bad = new RejoinConfig();
        bad.minDays = 30;
        bad.tiers.add(new Tier(10, "", ItemSpec.list(
                new ItemSpec("IRON BLOCK", 1),
                new ItemSpec("minecraft:iron_block", 1),
                new ItemSpec("minecraft:iron_block", 2))));
        TierRules.Normalized fixed = TierRules.normalize(bad);
        check(fixed.config.tiers.get(0).minDays == 30, "首档被抬到 minDays");
        check(fixed.config.tiers.get(0).items.size() == 1, "非法标识丢弃、重复合并");
        check(fixed.config.tiers.get(0).items.get(0).count == 3, "重复物品数量合并");
        check(!fixed.warnings.isEmpty(), "归一留下告警");

        check(TierRules.requiredStacks(ItemSpec.list(
                new ItemSpec("minecraft:iron_block", 64),
                new ItemSpec("minecraft:gold_block", 65)) ) == 3, "65 个方块算 2 格");

        check(!ClaimRules.decide(null, now, config).eligible, "无记录不可领");
        SeenRecord absent = new SeenRecord();
        absent.lastSeen = now - 40 * DAY;
        ClaimDecision d = ClaimRules.decide(absent, now, config);
        check(d.eligible && d.tierDays == 30 && !d.pending, "40 天可领 30 档");

        SeenRecord claimed = new SeenRecord();
        claimed.lastSeen = now - 40 * DAY;
        claimed.lastClaimDays = 30;
        claimed.lastClaimAt = now - 10 * DAY;
        check(!ClaimRules.decide(claimed, now, config).eligible, "同档冷却生效");

        SeenRecord cooled = new SeenRecord();
        cooled.lastSeen = now - 200 * DAY;
        cooled.lastClaimDays = 30;
        cooled.lastClaimAt = now - 60 * DAY;
        ClaimDecision d2 = ClaimRules.decide(cooled, now, config);
        check(d2.eligible && d2.tierDays == 90, "冷却结束后命中更高档");

        SeenRecord pending = new SeenRecord();
        pending.pendingDays = 90;
        pending.lastSeen = now - DAY;
        ClaimDecision d3 = ClaimRules.decide(pending, now, config);
        check(d3.eligible && d3.pending && d3.tierDays == 90, "待领取优先补发");

        RejoinConfig disabled = base();
        disabled.enabled = false;
        check(!ClaimRules.decide(absent, now, disabled).eligible, "总开关关闭不可领");

        SeenRecord coinPending = new SeenRecord();
        coinPending.pendingCoins = 500L;
        ClaimDecision d4 = ClaimRules.decide(coinPending, now, config);
        check(d4.eligible && d4.pending && d4.tierDays == 0, "只有金币挂起也能补领");

        RejoinConfig coinInput = new RejoinConfig();
        coinInput.economyEnabled = true;
        coinInput.payCommand = "givemoney {player} {amount}";
        coinInput.tiers.add(new Tier(30, "纯金币", java.util.Collections.emptyList(), 300L));
        RejoinConfig coinOut = TierRules.normalize(coinInput).config;
        check(coinOut.economyEnabled && coinOut.tiers.size() == 1, "纯金币档位不被丢弃");
        check(coinOut.tiers.get(0).coins == 300L, "金币数量保留");

        RejoinConfig noPlaceholder = new RejoinConfig();
        noPlaceholder.economyEnabled = true;
        noPlaceholder.payCommand = "givemoney 某人 100";
        noPlaceholder.tiers.add(new Tier(30, "坏命令", java.util.Collections.emptyList(), 300L));
        TierRules.Normalized noPay = TierRules.normalize(noPlaceholder);
        check(!noPay.config.economyEnabled && !noPay.warnings.isEmpty(), "缺占位符的命令被拒绝");
        check(noPay.config.tiers.size() == 5 && noPay.config.tiers.get(0).coins == 0L, "全空配置回退默认方块档且不带金币");

        check("givemoney Steve 500".equals(
                com.caesar1486.rejoinreward.core.EconomyCommand.render("givemoney {player} {amount}", "Steve", 500L)),
                "命令模板占位符替换");
        check(com.caesar1486.rejoinreward.core.EconomyCommand.render("givemoney {player} {amount}", "Steve;op", 500L) == null,
                "带分号的玩家名被拒绝");
        check(com.caesar1486.rejoinreward.core.EconomyCommand.render("givemoney {player} 100", "Steve", 500L).contains("100"),
                "模板没有 amount 占位符时不会替换成金币数");

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
