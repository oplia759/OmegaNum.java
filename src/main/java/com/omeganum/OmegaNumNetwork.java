package com.omeganum;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Network serialization for OmegaNum, for mods that need to sync large numbers
 * between server and client.
 */
public final class OmegaNumNetwork {

    private OmegaNumNetwork() {
    }

    public static void write(FriendlyByteBuf buf, OmegaNum n) {
        buf.writeVarInt(n.array.length);
        for (double v : n.array) {
            buf.writeDouble(v);
        }
        buf.writeVarInt(n.sign);
    }

    public static OmegaNum read(FriendlyByteBuf buf) {
        int len = buf.readVarInt();
        double[] arr = new double[len];
        for (int i = 0; i < len; i++) {
            arr[i] = buf.readDouble();
        }
        return OmegaNum.fromArray(arr, buf.readVarInt());
    }
}
