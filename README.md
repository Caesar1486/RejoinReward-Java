# RejoinReward · 回归奖励（Nukkit-MOT）

与 LeviLamina 版同一套判定语义：按离开天数分档，发放方块资源，按 XUID 记账。

## 特点

- 默认 30 / 60 / 90 / 180 / 365 天五档，档位与物品可配
- 方块资源：铁块、红石块、石英块、金块、绿宝石块、钻石块、下界合金块
- 金币奖励：每档可单独配 `coins`，与方块混发；默认对接 EconomyAPI 的 `givemoney`
- XUID 台账（离线服回退 UUID），改名不影响记录
- 背包满时挂起为待领取，`/rejoin claim` 或下次登录补发
- 台账写入 tmp → 原子替换，断电不留半份 YAML
- 无周期任务，只在登录/退出各写一次

## 金币（可选）

`config.yml`：

```yaml
economy:
  enabled: true
  pay-command: "givemoney {player} {amount}"

tiers:
  - min-days: 30
    title: 回归礼·归来
    coins: 500
    items:
      - type: minecraft:iron_block
        count: 8
```

- `coins: 0` 或省略：只发方块；`items: []` + `coins > 0`：纯金币档
- 玩家名先按 `[A-Za-z0-9_]{1,16}` 校验，再替换进命令，杜绝命令注入
- 命令不存在、经济插件没装、玩家名不合法：金币记入台账 `pendingCoins`，下次登录或 `/rejoin claim` 补发
- 模板缺 `{player}` / `{amount}`：加载时告警并关闭金币

## 命令

| 命令 | 权限 | 说明 |
|---|---|---|
| `/rejoin` | rejoin.use | 领取回归奖励 |
| `/rejoin info` | rejoin.use | 查看档位与台账 |
| `/rejoinadm status/reload/reset/resetall` | rejoin.admin | 管理 |

## 构建

```bash
NUKKIT_JAR=/path/to/nukkit-mot-1.26.60-R1.jar ./build.sh
# 产物 build/libs/RejoinReward-1.0.0.jar
```

依赖 JDK 17；Nukkit 依赖为 provided，不打进 jar。

## 许可

MIT。
