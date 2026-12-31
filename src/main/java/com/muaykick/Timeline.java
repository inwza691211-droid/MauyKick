package com.muaykick;

/** ค่าปรับแต่งทั้งหมด (20 ticks = 1 วินาที) */
public final class Timeline {
    public enum Phase {
        KICK(34), KNEEL(44), PRESS(100), ESCAPE(44), FINISH(36);

        public final int ticks;

        Phase(int ticks) { this.ticks = ticks; }
    }

    public static final int KICK_HIT = 16;
    public static final int FINISH_HIT = 12;
    public static final float FINISH_DAMAGE = 12.0F;   // 12 = 6 หัวใจ
    public static final double DISTANCE = 1.1;
    public static final double RANGE = 5.0;
    public static final float START_PROGRESS = 0.5F;
    public static final float PRESS_GAIN = 0.05F;      // กด 1 ครั้ง
    public static final float DECAY = 0.004F;          // แรงคู่ต่อสู้ต่อ tick

    // ฉาก glimpse (มองตามไม่ทัน): tick ที่เริ่มแต่ละช็อต
    public static final int G_FEET = 50, G_WATCH = 100, G_TURN = 180, G_SHOCK = 205, G_REVEAL = 260, G_END = 350;

    private Timeline() {}
}
