package com.caesar1486.rejoinreward.core;

/** 经济命令模板渲染：纯函数，便于单测；返回 null 表示这次不该发。 */
public final class EconomyCommand {

    private EconomyCommand() {}

    public static boolean isValidPlayerName(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{1,16}");
    }

    /** 把 {player}/{amount} 填进模板；模板或玩家名不合法返回 null。 */
    public static String render(String template, String playerName, long amount) {
        if (template == null || template.isEmpty() || amount <= 0L) return null;
        if (!isValidPlayerName(playerName)) return null;
        return template.replace("{player}", playerName).replace("{amount}", Long.toString(amount));
    }
}
