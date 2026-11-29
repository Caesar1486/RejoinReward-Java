package com.caesar1486.rejoinreward.core;

import java.util.ArrayList;
import java.util.List;

/** 一条奖励条目：命名空间物品标识 + 数量。 */
public final class ItemSpec {
    public final String type;
    public final int count;

    public ItemSpec(String type, int count) {
        this.type = type;
        this.count = count;
    }

    public static List<ItemSpec> list(ItemSpec... specs) {
        List<ItemSpec> out = new ArrayList<>();
        for (ItemSpec spec : specs) out.add(spec);
        return out;
    }
}
