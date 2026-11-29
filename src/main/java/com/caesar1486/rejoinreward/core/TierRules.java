package com.caesar1486.rejoinreward.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** 纯逻辑：归一配置、档位匹配、天数计算、容量估算。无任何服务端依赖，可直接单测。 */
public final class TierRules {

    public static final int MAX_COUNT_PER_STACK = 64;

    private TierRules() {}

    /** 归一结果：配置本身 + 归一过程中产生的告警。 */
    public static final class Normalized {
        public final RejoinConfig config;
        public final List<String> warnings;

        Normalized(RejoinConfig config, List<String> warnings) {
            this.config = config;
            this.warnings = warnings;
        }
    }

    public static boolean isValidItemId(String id) {
        if (id == null) return false;
        String value = id.trim();
        if (value.length() < 3 || value.length() > 64) return false;
        int colon = value.indexOf(':');
        if (colon <= 0 || colon + 1 >= value.length()) return false;
        for (char c : value.toCharArray()) {
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == ':' || c == '_' || c == '.' || c == '-';
            if (!ok) return false;
        }
        return true;
    }

    public static RejoinConfig defaults() {
        RejoinConfig config = new RejoinConfig();
        config.tiers.add(new Tier(30, "回归礼·归来", ItemSpec.list(
                new ItemSpec("minecraft:iron_block", 8),
                new ItemSpec("minecraft:redstone_block", 4),
                new ItemSpec("minecraft:quartz_block", 16))));
        config.tiers.add(new Tier(60, "回归礼·挂念", ItemSpec.list(
                new ItemSpec("minecraft:gold_block", 4),
                new ItemSpec("minecraft:iron_block", 16),
                new ItemSpec("minecraft:emerald_block", 2))));
        config.tiers.add(new Tier(90, "回归礼·久别", ItemSpec.list(
                new ItemSpec("minecraft:diamond_block", 2),
                new ItemSpec("minecraft:gold_block", 8),
                new ItemSpec("minecraft:lapis_block", 4))));
        config.tiers.add(new Tier(180, "回归礼·重逢", ItemSpec.list(
                new ItemSpec("minecraft:netherite_block", 1),
                new ItemSpec("minecraft:diamond_block", 4),
                new ItemSpec("minecraft:emerald_block", 6))));
        config.tiers.add(new Tier(365, "回归礼·故人", ItemSpec.list(
                new ItemSpec("minecraft:netherite_block", 2),
                new ItemSpec("minecraft:diamond_block", 8),
                new ItemSpec("minecraft:emerald_block", 12),
                new ItemSpec("minecraft:gold_block", 16))));
        return config;
    }

    public static Normalized normalize(RejoinConfig input) {
        List<String> warnings = new ArrayList<>();
        RejoinConfig out = new RejoinConfig();
        out.enabled = input.enabled;
        out.autoClaim = input.autoClaim;
        out.minDays = clamp(input.minDays, 1, 3650);

        // 经济插件：开关打开且模板里同时有 {player} 与 {amount} 才算可用；
        // 不可用时把各档 coins 归零并告警，避免运行时发了方块却把金币悄悄挂起。
        String pay = input.payCommand == null ? "" : input.payCommand.trim();
        boolean economyUsable = input.economyEnabled
                && pay.length() > 0 && pay.length() <= 200
                && pay.contains("{player}") && pay.contains("{amount}")
                && pay.indexOf('\n') < 0;
        out.economyEnabled = economyUsable;
        out.payCommand = economyUsable ? pay : "";
        if (input.economyEnabled && !economyUsable) {
            warnings.add("economy.pay-command 不可用（需要同时包含 {player} 与 {amount}，且不能换行），金币发放已关闭");
        }

        for (Tier raw : input.tiers) {
            int minDays = clamp(raw.minDays, 1, 3650);
            String title = raw.title == null ? "" : raw.title.trim();
            if (title.isEmpty()) title = "回归礼·" + minDays + " 天";

            List<ItemSpec> items = new ArrayList<>();
            for (ItemSpec rawItem : raw.items) {
                String id = rawItem.type == null ? "" : rawItem.type.trim().toLowerCase(Locale.ROOT);
                if (!isValidItemId(id)) {
                    warnings.add("忽略非法物品标识：" + (id.isEmpty() ? "<空>" : id));
                    continue;
                }
                int count = clamp(rawItem.count, 1, MAX_COUNT_PER_STACK);
                int existing = -1;
                for (int i = 0; i < items.size(); i++) {
                    if (items.get(i).type.equals(id)) {
                        existing = i;
                        break;
                    }
                }
                if (existing < 0) {
                    items.add(new ItemSpec(id, count));
                } else {
                    ItemSpec old = items.get(existing);
                    items.set(existing, new ItemSpec(id, clamp(old.count + count, 1, MAX_COUNT_PER_STACK)));
                }
            }
            if (items.isEmpty() && (raw.coins <= 0L || !economyUsable)) {
                warnings.add("档位 " + minDays + " 天没有任何奖励，已跳过");
                continue;
            }

            boolean duplicate = false;
            for (Tier done : out.tiers) {
                if (done.minDays == minDays) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate) {
                warnings.add("重复的档位 " + minDays + " 天，保留第一个");
                continue;
            }
            out.tiers.add(new Tier(minDays, title, items, economyUsable ? Math.max(0L, raw.coins) : 0L));
        }

        out.tiers.sort(Comparator.comparingInt(tier -> tier.minDays));

        if (out.tiers.isEmpty()) {
            warnings.add("tiers 为空，已回退内置五档（方块资源）");
            out.tiers.addAll(defaults().tiers);
        }

        if (out.tiers.get(0).minDays < out.minDays) {
            warnings.add("最低档位低于 minDays，已抬到 " + out.minDays);
            Tier first = out.tiers.get(0);
            out.tiers.set(0, new Tier(out.minDays, first.title, first.items, first.coins));
        }

        return new Normalized(out, warnings);
    }

    /** 满足 days ≥ minDays 的最高一档；不满足返回 null。 */
    public static Tier tierFor(List<Tier> tiers, long days) {
        Tier best = null;
        for (Tier tier : tiers) {
            if (days >= tier.minDays && (best == null || tier.minDays > best.minDays)) best = tier;
        }
        return best;
    }

    /** 距离上次在线的整天数；无记录或时间异常按 0。 */
    public static long daysSince(long now, long lastSeen) {
        if (lastSeen <= 0L) return 0L;
        long diff = now - lastSeen;
        if (diff <= 0L) return 0L;
        return diff / 86400L;
    }

    /** 需要的背包格数：按 64 一组向上取整累加。 */
    public static int requiredStacks(List<ItemSpec> items) {
        int total = 0;
        for (ItemSpec item : items) {
            if (item.count <= 0) continue;
            total += (item.count + MAX_COUNT_PER_STACK - 1) / MAX_COUNT_PER_STACK;
        }
        return total;
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
