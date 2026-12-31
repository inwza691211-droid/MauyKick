package com.muaykick.client;

import java.util.UUID;

public final class FiguraBridge {
    public static void enable(UUID owner) {
        ClientScenes.FIGURA.add(owner);
    }

    /** null = ไม่ได้อยู่ในคัตซีน, name = null ใช้เช็กสถานะอย่างเดียว */
    public static Double value(UUID owner, String name) {
        float[] pose = ClientScenes.pose(owner);
        if (pose == null) pose = GlimpseClient.pose(owner);
        if (pose == null) return null;
        int i = name == null ? -1 : Poses.index(name);
        return i < 0 ? 0.0 : pose[i];
    }
}
