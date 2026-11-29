package com.caesar1486.rejoinreward.store;

import cn.nukkit.utils.Config;
import com.caesar1486.rejoinreward.core.SeenRecord;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 台账：XUID -> 记录，落盘为 data/lastseen.yml。
 * 每行存成 "lastSeen|lastClaimDays|lastClaimAt|pendingDays|returns|name"，
 * 名字放最后，避免名字里出现分隔符把字段切错。
 */
public final class SeenStore {

    private final File file;
    private final Map<String, SeenRecord> records = new LinkedHashMap<>();
    private Config config;

    public SeenStore(File file) {
        this.file = file;
    }

    public void load() {
        records.clear();
        config = new Config(file, Config.YAML);
        Object raw = config.getAll();
        if (!(raw instanceof Map)) return;
        Object players = ((Map<?, ?>) raw).get("players");
        if (!(players instanceof Map)) return;
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) players).entrySet()) {
            String key = String.valueOf(entry.getKey());
            SeenRecord record = parse(String.valueOf(entry.getValue()));
            if (record != null) records.put(key, record);
        }
    }

    private static SeenRecord parse(String line) {
        if (line == null) return null;
        String[] parts = line.split("\\|", 6);
        if (parts.length < 6) return null;
        try {
            SeenRecord record = new SeenRecord();
            record.lastSeen = Long.parseLong(parts[0]);
            record.lastClaimDays = Integer.parseInt(parts[1]);
            record.lastClaimAt = Long.parseLong(parts[2]);
            record.pendingDays = Integer.parseInt(parts[3]);
            record.returns = Integer.parseInt(parts[4]);
            record.name = parts[5];
            return record;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String format(SeenRecord record) {
        return record.lastSeen + "|" + record.lastClaimDays + "|" + record.lastClaimAt + "|"
                + record.pendingDays + "|" + record.returns + "|" + record.name;
    }

    public SeenRecord find(String xuid) {
        return records.get(xuid);
    }

    public SeenRecord findByName(String name) {
        for (SeenRecord record : records.values()) {
            if (record.name != null && record.name.equals(name)) return record;
        }
        return null;
    }

    public boolean upsert(String xuid, SeenRecord record) {
        records.put(xuid, record);
        return save();
    }

    public boolean replaceByName(String name, SeenRecord record) {
        for (Map.Entry<String, SeenRecord> entry : records.entrySet()) {
            if (entry.getValue().name != null && entry.getValue().name.equals(name)) {
                entry.setValue(record);
                return save();
            }
        }
        return false;
    }

    public void clear() {
        records.clear();
        save();
    }

    public int size() {
        return records.size();
    }

    private boolean save() {
        LinkedHashMap<String, Object> players = new LinkedHashMap<>();
        for (Map.Entry<String, SeenRecord> entry : records.entrySet()) {
            players.put(entry.getKey(), format(entry.getValue()));
        }
        LinkedHashMap<String, Object> root = new LinkedHashMap<>();
        root.put("schema", 1);
        root.put("players", players);

        file.getParentFile().mkdirs();
        File tmp = new File(file.getAbsolutePath() + ".tmp");
        Config out = new Config(tmp, Config.YAML);
        out.setAll(root);
        if (!out.save()) return false;
        try {
            // 原子替换：断电时要么是旧文件，要么是新文件，不会留下半份 YAML。
            java.nio.file.Files.move(tmp.toPath(), file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException ex) {
            return false;
        }
    }
}
