package com.omeganum;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * NBT serialization for OmegaNum, so mods can store arbitrary-size numbers in
 * item/saved-data/block-entity tags.
 *
 * <p>The tag keeps the exact {@code array}/{@code sign} representation and also
 * a human-readable string for tooling.</p>
 */
public final class OmegaNumNbt {

    public static final String ARRAY = "array";
    public static final String SIGN = "sign";
    public static final String STRING = "string";

    private OmegaNumNbt() {
    }

    public static CompoundTag toNbt(OmegaNum n) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (double v : n.array) {
            list.add(DoubleTag.valueOf(v));
        }
        tag.put(ARRAY, list);
        tag.putInt(SIGN, n.sign);
        tag.putString(STRING, n.toString());
        return tag;
    }

    public static OmegaNum fromNbt(CompoundTag tag) {
        if (tag.contains(ARRAY, Tag.TAG_LIST)) {
            ListTag list = tag.getList(ARRAY, Tag.TAG_DOUBLE);
            double[] arr = new double[list.size()];
            for (int i = 0; i < arr.length; i++) {
                arr[i] = list.getDouble(i);
            }
            return OmegaNum.fromArray(arr, tag.getInt(SIGN));
        }
        return new OmegaNum(tag.getString(STRING));
    }
}
