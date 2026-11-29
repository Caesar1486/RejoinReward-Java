package com.caesar1486.rejoinreward;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import com.caesar1486.rejoinreward.command.RejoinCommand;
import com.caesar1486.rejoinreward.core.ClaimDecision;
import com.caesar1486.rejoinreward.core.EconomyCommand;
import com.caesar1486.rejoinreward.core.ClaimRules;
import com.caesar1486.rejoinreward.core.ItemSpec;
import com.caesar1486.rejoinreward.core.RejoinConfig;
import com.caesar1486.rejoinreward.core.SeenRecord;
import com.caesar1486.rejoinreward.core.Tier;
import com.caesar1486.rejoinreward.core.TierRules;
import com.caesar1486.rejoinreward.listener.JoinListener;
import com.caesar1486.rejoinreward.store.SeenStore;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Nukkit-MOT 回归奖励：按离开天数分档发放方块与金币，按 XUID 记账。 */
public final class RejoinRewardPlugin extends PluginBase {

    private RejoinConfig config = new RejoinConfig();
    private List<String> warnings = new ArrayList<>();
    private SeenStore store;
    private RejoinCommand executor;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        store = new SeenStore(new File(getDataFolder(), "data/lastseen.yml"));
        store.load();
        loadConfig();

        getServer().getPluginManager().registerEvents(new JoinListener(this), this);
        executor = new RejoinCommand(this);
        getLogger().info("RejoinReward 已启用：" + config.tiers.size() + " 档，台账 " + store.size() + " 人"
                + (config.economyEnabled ? "，金币命令：" + config.payCommand : "，金币发放未启用"));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (executor == null) executor = new RejoinCommand(this);
        if (command.getName().equalsIgnoreCase("rejoin") || command.getName().equalsIgnoreCase("rejoinadm")) {
            return executor.handle(sender, command, label, args);
        }
        return false;
    }

    @Override
    public void onDisable() {
        getLogger().info("RejoinReward 已停用");
    }

    public void loadConfig() {
        reloadConfig();
        Config raw = getConfig();

        RejoinConfig input = new RejoinConfig();
        input.enabled = raw.getBoolean("enabled", true);
        input.autoClaim = raw.getBoolean("auto-claim", true);
        input.minDays = raw.getInt("min-days", 30);
        input.economyEnabled = raw.getBoolean("economy.enabled", false);
        input.payCommand = raw.getString("economy.pay-command", "");

        List<Map> tiers = raw.getMapList("tiers");
        for (Map<?, ?> tierMap : tiers) {
            Object minDays = tierMap.get("min-days");
            int days = minDays instanceof Number ? ((Number) minDays).intValue() : 30;
            Object title = tierMap.get("title");
            long coins = 0L;
            Object rawCoins = tierMap.get("coins");
            if (rawCoins instanceof Number) coins = Math.max(0L, ((Number) rawCoins).longValue());

            List<ItemSpec> items = new ArrayList<>();
            Object rawItems = tierMap.get("items");
            if (rawItems instanceof List) {
                for (Object rawItem : (List<?>) rawItems) {
                    if (!(rawItem instanceof Map)) continue;
                    Map<?, ?> itemMap = (Map<?, ?>) rawItem;
                    Object type = itemMap.get("type");
                    Object count = itemMap.get("count");
                    int amount = count instanceof Number ? ((Number) count).intValue() : 1;
                    items.add(new ItemSpec(type == null ? "" : String.valueOf(type), amount));
                }
            }
            input.tiers.add(new Tier(days, title == null ? "" : String.valueOf(title), items, coins));
        }

        TierRules.Normalized normalized = TierRules.normalize(input);
        config = normalized.config;
        warnings = normalized.warnings;
        for (String warning : warnings) getLogger().warning(warning);
    }

    public RejoinConfig config() {
        return config;
    }

    public List<String> warnings() {
        return warnings;
    }

    public SeenStore store() {
        return store;
    }

    public String xuidOf(Player player) {
        try {
            String xuid = player.getLoginChainData().getXUID();
            if (xuid != null && !xuid.isEmpty()) return xuid;
        } catch (Throwable ignored) {
            // 离线服务端可能没有登录链数据，退回 UUID
        }
        return player.getUniqueId().toString();
    }

    /** 进服：先判定，再把 lastSeen 推到当前，在线时间不计入离开天数。 */
    public void handleJoin(Player player) {
        String xuid = xuidOf(player);
        String name = player.getName();
        long now = System.currentTimeMillis() / 1000L;

        ClaimDecision decision = ClaimRules.decide(store.find(xuid), now, config);

        SeenRecord record = store.find(xuid);
        record = record == null ? new SeenRecord() : record.copy();
        record.name = name;
        record.lastSeen = now;
        store.upsert(xuid, record);

        if (!config.autoClaim || !decision.eligible) return;
        Outcome outcome = deliver(player, xuid, name, decision);
        if (outcome.ok) player.sendMessage("[回归奖励] " + outcome.message);
        else getLogger().info("自动发放未完成：" + name + " — " + outcome.message);
    }

    public void handleLeave(Player player) {
        String xuid = xuidOf(player);
        SeenRecord record = store.find(xuid);
        if (record == null) return;
        record = record.copy();
        record.lastSeen = System.currentTimeMillis() / 1000L;
        store.upsert(xuid, record);
    }

    public Outcome claim(Player player) {
        String xuid = xuidOf(player);
        String name = player.getName();
        long now = System.currentTimeMillis() / 1000L;
        ClaimDecision decision = ClaimRules.decide(store.find(xuid), now, config);
        if (!decision.eligible) return new Outcome(false, decision.reason);
        return deliver(player, xuid, name, decision);
    }

    private Tier tierOf(int days) {
        for (Tier candidate : config.tiers) {
            if (candidate.minDays == days) return candidate;
        }
        return null;
    }

    /**
     * 两阶段投递：先补挂起的金币，再发方块，最后发这一档的金币。
     * 任何一步失败都只把对应部分写进 pending*，已经到手的部分不回滚。
     */
    private Outcome deliver(Player player, String xuid, String name, ClaimDecision decision) {
        SeenRecord record = store.find(xuid);
        record = record == null ? new SeenRecord() : record.copy();
        record.name = name;

        StringBuilder text = new StringBuilder();

        if (record.pendingCoins > 0L) {
            long owed = record.pendingCoins;
            if (!payCoins(name, owed)) {
                return new Outcome(false, "金币补发失败（" + owed + "），已保留待领取；请检查 economy.pay-command");
            }
            record.pendingCoins = 0L;
            text.append("补发金币 ").append(owed).append("；");
        }

        int days = decision.pending ? record.pendingDays : decision.tierDays;
        Tier tier = days > 0 ? tierOf(days) : null;
        if (days > 0 && tier == null) {
            return new Outcome(false, "档位 " + days + " 天不在配置里");
        }

        int givenBlocks = 0;
        if (tier != null && !tier.items.isEmpty()) {
            List<Item> stacks = new ArrayList<>();
            for (ItemSpec spec : tier.items) {
                String namespaced = spec.type.indexOf(':') >= 0 ? spec.type : "minecraft:" + spec.type;
                Item proto = Item.NAMESPACED_ID_ITEM.containsKey(namespaced)
                        ? Item.NAMESPACED_ID_ITEM.get(namespaced).get() : null;
                if (proto == null) {
                    return new Outcome(false, "配置里有服务端不认识的方块：" + spec.type + "（本次未发放任何物品）");
                }
                Item stack = proto.clone();
                stack.setCount(TierRules.clamp(spec.count, 1, TierRules.MAX_COUNT_PER_STACK));
                stacks.add(stack);
            }

            int free = 0;
            for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
                if (player.getInventory().getItem(slot).isNull()) free++;
            }
            int needed = TierRules.requiredStacks(tier.items);
            if (free < needed) {
                record.pendingDays = tier.minDays;
                store.upsert(xuid, record);
                return new Outcome(false, "背包空间不足：需要 " + needed + " 格，当前空位 " + free
                        + " 格。清理背包后再输入 /rejoin claim（资格已挂起）");
            }

            for (Item stack : stacks) {
                Item[] leftover = player.getInventory().addItem(stack);
                if (leftover.length > 0) {
                    record.pendingDays = tier.minDays;
                    store.upsert(xuid, record);
                    return new Outcome(false, "背包写入失败，已发放 " + givenBlocks + " 组，剩余已挂起");
                }
                givenBlocks++;
            }
            record.pendingDays = 0;
            text.append(givenBlocks).append(" 组方块；");
        }

        if (tier != null && !decision.pending && tier.coins > 0L) {
            if (config.economyEnabled && payCoins(name, tier.coins)) {
                text.append("金币 ").append(tier.coins).append("；");
            } else {
                record.pendingCoins += tier.coins;
                text.append("金币 ").append(tier.coins).append(" 暂未发放，已挂起；");
            }
        }

        if (!decision.pending && tier != null) {
            record.lastClaimDays = tier.minDays;
            record.lastClaimAt = System.currentTimeMillis() / 1000L;
            record.returns++;
        }

        String message = text.length() == 0 ? "没有可发放的内容" : "已发放：" + trimTail(text);
        if (!store.upsert(xuid, record)) {
            return new Outcome(true, message + "，但台账写入失败，请检查 data/lastseen.yml");
        }
        return new Outcome(true, message);
    }

    private static String trimTail(StringBuilder text) {
        String value = text.toString();
        return value.endsWith("；") ? value.substring(0, value.length() - 1) : value;
    }

    /** 通过控制台执行经济插件的收款命令；命令不存在或抛异常都算失败。 */
    public boolean payCoins(String playerName, long amount) {
        if (!config.economyEnabled) return false;
        String command = EconomyCommand.render(config.payCommand, playerName, amount);
        if (command == null) return false;
        try {
            boolean ok = getServer().dispatchCommand(getServer().getConsoleSender(), command);
            if (!ok) getLogger().warning("金币命令执行失败：" + command);
            return ok;
        } catch (Throwable ex) {
            getLogger().warning("金币命令异常：" + command + " — " + ex.getMessage());
            return false;
        }
    }

    public static final class Outcome {
        public final boolean ok;
        public final String message;

        public Outcome(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }
    }
}
