package com.muaykick.client;

import com.muaykick.Timeline.Phase;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/**
 * ท่าทางและมุมกล้อง แก้ตัวเลขได้เลย
 * องศา: pitch + = เหวี่ยงไปหน้า, roll + = กางออก, elbow/knee = องศาที่พับ,
 * lean + = โน้มหน้า, headPitch + = ก้มหน้า, x/y/z = เลื่อนทั้งตัว (พิกเซลโมเดล, z + = ไปหน้า)
 */
public final class Poses {
    public static final String[] NAMES = {"x", "y", "z", "spin", "rootPitch", "lean", "twist", "chest",
            "headPitch", "headYaw", "lArmPitch", "lArmRoll", "lElbow", "rArmPitch", "rArmRoll", "rElbow",
            "lLegPitch", "lLegRoll", "lKnee", "rLegPitch", "rLegRoll", "rKnee"};

    public static int index(String name) {
        return Arrays.asList(NAMES).indexOf(name);
    }

    record Key(float t, float[] v) {}

    static Key k(float t, String... specs) {
        float[] v = new float[NAMES.length];
        for (String spec : specs) {
            for (String part : spec.trim().split("\\s+")) {
                String[] kv = part.split("=");
                v[index(kv[0])] = Float.parseFloat(kv[1]);
            }
        }
        return new Key(t, v);
    }

    private static final String STANCE = "y=-0.5 lean=8 headPitch=8 lArmPitch=55 lArmRoll=12 lElbow=95 "
            + "rArmPitch=45 rArmRoll=10 rElbow=110 lLegPitch=12 lKnee=14 rLegPitch=-10 rKnee=10 lLegRoll=4 rLegRoll=4";
    private static final String KNEEL = "y=-5.5 lean=18 headPitch=35 lArmPitch=35 lElbow=50 lArmRoll=8 "
            + "rArmPitch=5 rElbow=10 rArmRoll=12 lLegPitch=90 lKnee=90 rKnee=90";
    private static final String RELAX = "lean=2 headPitch=18 lArmPitch=-5 lArmRoll=8 lElbow=15 rArmPitch=8 "
            + "rArmRoll=8 rElbow=20 lLegPitch=6 rLegPitch=-6";
    // ท่าเหยียบแบบในภาพ: ยกขาซ้ายกดใส่ ก้มหน้ามอง แขนกางไปข้างหลังเล็กน้อย
    private static final String STOMP = "z=4 lean=14 headPitch=28 headYaw=-8 lLegPitch=100 lKnee=30 rLegPitch=-8 "
            + "rKnee=6 lArmPitch=-18 lArmRoll=16 lElbow=18 rArmPitch=-22 rArmRoll=16 rElbow=14";
    private static final String GUARD = "y=-5.5 lean=-14 headPitch=-30 lArmPitch=28 lArmRoll=-8 lElbow=62 "
            + "rArmPitch=22 rArmRoll=-8 rElbow=70 lLegPitch=90 lKnee=90 rKnee=90";
    private static final String HIGH = "z=4 spin=360 headPitch=30 rLegRoll=6 lLegPitch=-6 lKnee=8 "
            + "lArmPitch=30 lArmRoll=70 lElbow=30 rArmPitch=-45 rArmRoll=35 rElbow=20";

    private static final Key[][] ATTACKER = {
            { // KICK: หมุนตัวเตะเอนหลัง
                    k(0, STANCE),
                    k(7, STANCE, "y=-1 spin=90 lean=15 twist=30 lKnee=25 rKnee=25"),
                    k(12, STANCE, "spin=240 lean=-12 rLegPitch=70 rKnee=115 lArmRoll=40 lElbow=60 rArmPitch=-10 rArmRoll=40"),
                    k(16, HIGH, "lean=-38 chest=-8 rLegPitch=108"),
                    k(23, HIGH, "lean=-34 rLegPitch=100 rKnee=12"),
                    k(34, STANCE, "spin=360")},
            { // KNEEL: กวักมือ "เข้ามา" 1 ครั้ง
                    k(0, STANCE),
                    k(12, RELAX),
                    k(19, RELAX, "rArmPitch=85 rArmRoll=0 rElbow=5"),
                    k(25, RELAX, "rArmPitch=85 rArmRoll=0 rElbow=100"),
                    k(31, RELAX, "rArmPitch=85 rArmRoll=0 rElbow=15"),
                    k(44, RELAX)},
            { // PRESS
                    k(0, RELAX),
                    k(6, STOMP, "z=2 lean=-5 lLegPitch=110 lKnee=105"),
                    k(12, STOMP),
                    k(100, STOMP)},
            { // ESCAPE: โดนดันกลับ กระโดดถอย แล้วกวักมือ
                    k(0, STOMP),
                    k(7, "z=-2 y=1 lean=-20 lLegPitch=60 lKnee=50 lArmRoll=60 rArmRoll=60"),
                    k(14, "z=-7 y=-1.5 lean=15 lKnee=30 rKnee=30 lLegPitch=20 rLegPitch=-20 lArmRoll=30 rArmRoll=30"),
                    k(22, STANCE, "z=-7"),
                    k(27, RELAX, "z=-7 rArmPitch=88 rArmRoll=0 rElbow=5"),
                    k(33, RELAX, "z=-7 rArmPitch=88 rArmRoll=0 rElbow=105"),
                    k(39, RELAX, "z=-7 rArmPitch=88 rArmRoll=0 rElbow=15"),
                    k(44, STANCE, "z=-7")},
            { // FINISH: ชักเข่าแล้วถีบแรง
                    k(0, STOMP),
                    k(6, STANCE),
                    k(9, "lean=-10 rLegPitch=95 rKnee=135 lKnee=15 lArmPitch=50 lElbow=90 rArmPitch=30 rElbow=90"),
                    k(12, "z=6 lean=-35 chest=-8 headPitch=30 rLegPitch=105 lArmRoll=60 lArmPitch=30 rArmPitch=-50 rArmRoll=30"),
                    k(22, "z=6 lean=-32 chest=-8 headPitch=30 rLegPitch=102 lArmRoll=60 lArmPitch=30 rArmPitch=-50 rArmRoll=30"),
                    k(36, STANCE)}
    };

    private static final Key[][] VICTIM = {
            {k(0, "lArmPitch=45 lElbow=90 rArmPitch=40 rElbow=100 lKnee=8 rKnee=8"),
                    k(15, "headPitch=10 lArmPitch=70 lElbow=110 rArmPitch=70 rElbow=110 lKnee=15 rKnee=15"),
                    k(18, "z=-2 lean=-28 chest=-10 headPitch=-25 lArmPitch=20 lArmRoll=50 lElbow=30 rArmPitch=15 "
                            + "rArmRoll=55 rElbow=30 lLegPitch=20 lKnee=10 rLegPitch=-15 rKnee=20"),
                    k(34, KNEEL)},
            {k(0, KNEEL), k(16, KNEEL), k(42, KNEEL, "headPitch=-28 lean=8")},
            {k(0, KNEEL, "headPitch=-28 lean=8"), k(8, GUARD), k(100, GUARD)},
            {k(0, GUARD),
                    k(6, "y=-3 lean=20 headPitch=-10 lArmPitch=140 lElbow=5 rArmPitch=140 rElbow=5 lLegPitch=50 "
                            + "lKnee=60 rLegPitch=10 rKnee=40"),
                    k(16, STANCE), k(44, STANCE)},
            {k(0, GUARD),
                    k(11, "y=-4 lean=5 headPitch=-15 lArmPitch=60 lElbow=110 rArmPitch=60 rElbow=110 lLegPitch=70 "
                            + "lKnee=80 rKnee=70"),
                    k(16, "y=-2 z=-10 rootPitch=-45 lean=-15 headPitch=25 lArmRoll=60 rArmRoll=60 lArmPitch=40 "
                            + "rArmPitch=40 lLegPitch=45 rLegPitch=25 lKnee=20 rKnee=30"),
                    k(22, "y=-10 z=-20 rootPitch=-90 headPitch=15 lArmRoll=70 rArmRoll=70 lLegPitch=8 lKnee=20"),
                    k(36, "y=-10 z=-20 rootPitch=-90 headPitch=15 lArmRoll=70 rArmRoll=70 lLegPitch=8 lKnee=20")}
    };

    public static float[] pose(Phase phase, boolean attacker, float t, float progress) {
        Key[] keys = (attacker ? ATTACKER : VICTIM)[phase.ordinal()];
        float[] v = sample(keys, t);
        if (phase == Phase.PRESS && t > 12) {
            float push = progress - 0.5F;
            float shake = (float) Math.sin(t * 2.3F) * 1.5F;
            if (attacker) {
                v[index("lLegPitch")] += push * 22 + shake;
                v[index("lean")] -= push * 22;
                v[index("z")] -= push * 4;
            } else {
                v[index("lean")] += push * 36 + shake;
            }
        }
        return v;
    }

    static float[] sample(Key[] keys, float t) {
        if (t <= keys[0].t()) return keys[0].v().clone();
        for (int i = 1; i < keys.length; i++) {
            if (t > keys[i].t()) continue;
            Key a = keys[i - 1], b = keys[i];
            float f = (t - a.t()) / (b.t() - a.t());
            f = f * f * (3 - 2 * f);
            float[] out = new float[NAMES.length];
            for (int j = 0; j < out.length; j++) out[j] = a.v()[j] + (b.v()[j] - a.v()[j]) * f;
            return out;
        }
        return keys[keys.length - 1].v().clone();
    }

    /** พิกัดกล้อง: x = ซ้ายของคนโดน, y = สูง, z = ไปทางคนเตะ (หน่วยบล็อก) */
    public record Shot(Vec3 pos, Vec3 look, float fov, float roll) {}

    public static Shot shot(Phase phase, float t) {
        return switch (phase) {
            case KICK -> t < 8 ? shot(v(2.6, 1.1, 0.3), v(2.2, 0.9, 0.8), t / 8, v(0, 1.0, 0.55), 60, 0)
                    : t < 15 ? shot(v(0.9, 0.45, -1.5), v(0.5, 0.35, -1.1), (t - 8) / 7, v(0, 1.1, 1.1), 75, -8)
                    : shot(v(-1.9, 0.55, 0.15), v(-2.3, 0.7, 0.0), (t - 15) / 19, v(0, 1.0, 0.5), 55, 10);
            case KNEEL -> t < 17 ? shot(v(0.75, 1.35, -1.7), v(0.6, 1.25, -1.35), t / 17, v(0, 1.1, 1.1), 65, 0)
                    : t < 32 ? shot(v(-0.75, 0.8, 0.1), v(-0.65, 0.85, 0.15), (t - 17) / 15, v(0, 1.25, 1.1), 62, -6)
                    : shot(v(-0.65, 1.0, 0.85), v(-0.5, 1.0, 0.75), (t - 32) / 12, v(0, 1.15, 0.0), 50, 0);
            // มุมต่ำมองเสยขึ้นแบบในภาพ
            case PRESS -> shot(v(0.2, 0.33, -0.5), v(0.2, 0.37, -0.4), t / 100, v(-0.15, 1.15, 1.0), 80, 6);
            case ESCAPE -> t < 18 ? shot(v(2.3, 0.7, 0.4), v(2.5, 1.0, 0.2), t / 18, v(0, 0.95, 0.6), 65, -5)
                    : shot(v(0.75, 1.4, -1.7), v(0.55, 1.35, -1.3), (t - 18) / 26, v(0, 1.2, 1.5), 60, 0);
            case FINISH -> t < 11 ? shot(v(-1.2, 0.35, 0.15), v(-1.0, 0.35, 0.2), t / 11, v(0, 1.1, 0.9), 75, 12)
                    : shot(v(-3.1, 1.0, -0.4), v(-3.4, 1.2, -0.7), (t - 11) / 25, v(0, 0.7, -0.2), 65, -6);
        };
    }

    public static float shake(Phase phase, float t) {
        if (phase == Phase.KICK && t >= 16 && t < 22) return 2.5F * (1 - (t - 16) / 6);
        if (phase == Phase.FINISH && t >= 12 && t < 22) return 5.0F * (1 - (t - 12) / 10);
        return phase == Phase.PRESS ? 0.35F : 0;
    }

    private static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    private static Shot shot(Vec3 from, Vec3 to, float f, Vec3 look, float fov, float roll) {
        return new Shot(from.add(to.subtract(from).scale(Math.min(1, Math.max(0, f)))), look, fov, roll);
    }
}
