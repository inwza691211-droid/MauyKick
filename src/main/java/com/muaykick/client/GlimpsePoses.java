package com.muaykick.client;

import com.muaykick.Timeline;

/**
 * ท่าและมุมกล้องของฉาก glimpse ตามภาพบรีฟ 6 ช็อต
 * พิกัด (บล็อก): side = ซ้ายของคนสั่ง, forward = ทิศที่คนสั่งหันหน้า
 * spin = หันตัวไปทางซ้ายกี่องศาจากทิศ forward
 */
public final class GlimpsePoses {
    public record Actor(double side, double forward, float[] pose) {}

    /** turn = หันกล้องไปทางซ้ายจาก forward, pitch + = ก้มกล้อง */
    public record Shot(double side, double up, double forward, float turn, float pitch, float fov) {}

    // ช็อต 3: หันหลังให้กล้อง หันหัวตามไปทางซ้าย
    private static final String BACK = "spin=180 lArmRoll=6 rArmRoll=6 lElbow=10 rElbow=10";
    private static final Poses.Key[] WATCH = {
            Poses.k(0, BACK, "headYaw=12"), Poses.k(30, BACK, "headYaw=22"), Poses.k(80, BACK, "headYaw=44 twist=10")};
    // ช็อต 4: เริ่มหัน เห็นหัวด้านข้าง
    private static final Poses.Key[] TURN = {
            Poses.k(0, BACK, "headYaw=44 twist=10"), Poses.k(10, BACK, "spin=222 headYaw=50 twist=6"),
            Poses.k(25, BACK, "spin=250 headYaw=30 headPitch=4")};
    // ช็อต 5: หันขวับเข้ากล้อง กำหมัด
    private static final String FIST = "spin=330 headYaw=30 headPitch=7 lean=4 rArmPitch=25 rElbow=85 rArmRoll=12 "
            + "lArmPitch=-12 lElbow=28 lArmRoll=10";
    private static final Poses.Key[] SHOCK = {
            Poses.k(0, BACK, "spin=250 headYaw=30 headPitch=4"), Poses.k(4, FIST, "spin=338"),
            Poses.k(8, FIST), Poses.k(55, FIST)};
    // ช็อต 6: มองข้ามไหล่ไปอีกฝั่ง
    private static final Poses.Key LOOK = Poses.k(0, "spin=360 lArmRoll=8 rArmRoll=8 rArmPitch=14 rElbow=55 lElbow=15");
    // ตัวเสื้อขาวยืนนิ่ง ขากว้าง แขนกางเล็กน้อย
    private static final Poses.Key STAND = Poses.k(0, "spin=180 y=-0.3 lLegRoll=12 rLegRoll=12 lArmRoll=18 "
            + "rArmRoll=18 lElbow=12 rElbow=12");

    /** null = ไม่แสดงในช็อตนั้น */
    public static Actor actor(boolean walker, float t) {
        if (walker) {
            if (t < Timeline.G_WATCH) return new Actor(0, 16, STAND.v().clone());
            if (t < Timeline.G_TURN) {
                float f = (t - Timeline.G_WATCH) / (Timeline.G_TURN - Timeline.G_WATCH);
                return new Actor(-1.1 - 3.8 * f, -15, walk(t, 270));
            }
            if (t < Timeline.G_REVEAL) return null;   // หายไปตอนไม่ได้มอง
            return new Actor(revealSide(t), 13.3, walk(t, 90));
        }
        if (t < Timeline.G_WATCH) return null;   // ช็อต 1 ไม่เห็น, ช็อต 2 วาดเฉพาะขา
        if (t < Timeline.G_TURN) return new Actor(0, 0, Poses.sample(WATCH, t - Timeline.G_WATCH));
        if (t < Timeline.G_SHOCK) return new Actor(0, 0, Poses.sample(TURN, t - Timeline.G_TURN));
        if (t < Timeline.G_REVEAL) {
            float[] v = Poses.sample(SHOCK, t - Timeline.G_SHOCK);
            if (t > Timeline.G_SHOCK + 8) v[Poses.index("rElbow")] += (float) Math.sin(t * 2.6F) * 1.5F;
            return new Actor(0, 0, v);
        }
        float[] v = LOOK.v().clone();
        v[Poses.index("headYaw")] = (float) Math.toDegrees(Math.atan2(revealSide(t), 13.3)) - 14;
        return new Actor(0, 0, v);
    }

    private static double revealSide(float t) {
        return -2.5 + 3.7 * (t - Timeline.G_REVEAL) / (Timeline.G_END - Timeline.G_REVEAL);
    }

    /** เดินช้าๆ สบายๆ */
    private static float[] walk(float t, float spin) {
        float s = (float) Math.sin(t * 0.3F), c = (float) Math.cos(t * 0.3F);
        float[] v = new float[Poses.NAMES.length];
        v[Poses.index("spin")] = spin;
        v[Poses.index("y")] = Math.abs(c) * 0.5F - 0.5F;
        v[Poses.index("headPitch")] = 6;
        v[Poses.index("lLegPitch")] = s * 24;
        v[Poses.index("rLegPitch")] = -s * 24;
        v[Poses.index("lKnee")] = Math.max(0, c) * 30;
        v[Poses.index("rKnee")] = Math.max(0, -c) * 30;
        v[Poses.index("lArmPitch")] = -s * 16;
        v[Poses.index("rArmPitch")] = s * 16;
        v[Poses.index("lElbow")] = v[Poses.index("rElbow")] = 10;
        v[Poses.index("lArmRoll")] = v[Poses.index("rArmRoll")] = 5;
        return v;
    }

    public static Shot shot(float t) {
        if (t < Timeline.G_FEET) {          // 1: ไกล ต่ำติดพื้น ค่อยๆ ดันเข้า
            return new Shot(0, 0.45, 1.5 * t / Timeline.G_FEET, 0, 15, 60);
        }
        if (t < Timeline.G_WATCH) {         // 2: ระดับเท้า
            return new Shot(0, 0.76, -1.2, 0, 11.6F, 50);
        }
        if (t < Timeline.G_TURN) {          // 3: ข้ามไหล่
            return new Shot(-0.215, 1.66, 1.44, 180, 9, 50);
        }
        if (t < Timeline.G_SHOCK) {         // 4: ใกล้ขึ้น เห็นหัวด้านข้าง
            return new Shot(-0.02, 1.66, 1.48, 180, 9, 50);
        }
        if (t < Timeline.G_REVEAL) {        // 5: ดันเข้าเร็วตอนหันขวับ
            float a = t - Timeline.G_SHOCK;
            double push = a < 6 ? 1.48 - 0.16 * a / 6 : 1.32 - 0.06 * (a - 6) / 49;
            return new Shot(-0.07, 1.62, push, 180, 8, 50);
        }
        double f = (t - Timeline.G_REVEAL) / (Timeline.G_END - Timeline.G_REVEAL);
        return new Shot(-0.40, 1.7, -1.35 + 0.15 * f, 0, 10, 55);   // 6: ข้ามไหล่อีกฝั่ง
    }
}
