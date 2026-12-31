package com.muaykick.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * โมเดลคนที่พับข้อศอก/เข่า/เอวได้ แต่ละท่อนใช้จุดยอดตรงข้อต่อ "ชุดเดียวกัน"
 * ข้อต่อจึงไม่มีทางขาดออกจากกัน
 */
public final class JointModel {
    private final VertexConsumer out;
    private final Matrix4f world;
    private final Matrix3f normals;
    private final int light, overlay, r, g, b;

    private JointModel(PoseStack ps, VertexConsumer out, int light, int overlay, int r, int g, int b) {
        this.out = out;
        this.world = ps.last().pose();
        this.normals = ps.last().normal();
        this.light = light;
        this.overlay = overlay;
        this.r = r;
        this.g = g;
        this.b = b;
    }

    /** p = ค่าท่าตามลำดับใน Poses.NAMES, legacy = เท็กซ์เจอร์ซอมบี้ */
    public static void render(PoseStack ps, VertexConsumer vc, float[] p, float yaw, boolean slim,
                              boolean legacy, int light, int overlay, int r, int g, int b) {
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        float scale = 0.9375F / 16F;
        ps.scale(scale, scale, scale);
        new JointModel(ps, vc, light, overlay, r, g, b).draw(p, slim, legacy);
        ps.popPose();
    }

    /**
     * ช็อตระดับเท้า: วาดเฉพาะขา ยืดให้ยาวพ้นขอบจอและแยกกว้าง (มุมกล้องแบบหนัง) จะได้เห็นคนไกลลอดระหว่างขา
     * yaw = ทิศที่ปลายเท้าชี้, age = tick ในช็อตนี้
     */
    public static void renderCloseLegs(PoseStack ps, VertexConsumer vc, float yaw, float age, int light) {
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        float scale = 0.9375F / 16F;
        ps.scale(scale, scale, scale);
        JointModel m = new JointModel(ps, vc, light, OverlayTexture.NO_OVERLAY, 255, 255, 255);
        float lift = Math.max(0, 1 - age / 9F);   // ก้าวเท้าหน้าลงพื้น
        m.closeLeg(-1, 6.8F, 8 + 12 * lift, lift * 1.6F);
        m.closeLeg(1, -8.2F, -8, 0);
        ps.popPose();
    }

    private void closeLeg(float x, float z, float pitch, float lift) {
        Matrix4f leg = new Matrix4f().translate(0, lift, 0).scale(1, 1.65F, 1)
                .translate(x, 12, z).rotateX(-rad(pitch));
        limb(leg, 0, 0, 4, 0, 16, 0);
        Vector3f foot = leg.transformPosition(new Vector3f(0, -12, 0));
        Matrix4f shoe = new Matrix4f().translate(foot.x, foot.y, foot.z + 1.5F);
        strip(new Vector3f[][]{ring(shoe, 2.2F, 4.4F, 7.4F), ring(shoe, -0.1F, 4.4F, 7.4F)}, 0, 26, 4, 2, 4);
    }

    private static float rad(float deg) {
        return (float) Math.toRadians(deg);
    }

    private static float get(float[] p, String name) {
        return rad(p[Poses.index(name)]);
    }

    private void draw(float[] p, boolean slim, boolean legacy) {
        Matrix4f hips = new Matrix4f()
                .translate(p[0], p[1], p[2])
                .rotateY(get(p, "spin"))
                .translate(0, 12, 0)
                .rotateX(get(p, "rootPitch"));
        Matrix4f torso = new Matrix4f(hips).rotateY(get(p, "twist")).rotateX(get(p, "lean"));
        Matrix4f chest = new Matrix4f(torso).translate(0, 6, 0).rotateX(get(p, "chest")).translate(0, -6, 0);

        int armW = slim ? 3 : 4;
        float shoulder = 4 + armW / 2F;
        Matrix4f lArm = new Matrix4f(chest).translate(shoulder, 10, 0)
                .rotateZ(get(p, "lArmRoll")).rotateX(-get(p, "lArmPitch"));
        Matrix4f rArm = new Matrix4f(chest).translate(-shoulder, 10, 0)
                .rotateZ(-get(p, "rArmRoll")).rotateX(-get(p, "rArmPitch"));
        limb(rArm, 2, -get(p, "rElbow"), armW, 40, 16, 0);
        limb(lArm, 2, -get(p, "lElbow"), armW, legacy ? 40 : 32, legacy ? 16 : 48, 0);
        if (!legacy) {
            limb(rArm, 2, -get(p, "rElbow"), armW, 40, 32, 0.25F);
            limb(lArm, 2, -get(p, "lElbow"), armW, 48, 48, 0.25F);
        }

        Matrix4f waist = new Matrix4f(torso).translate(0, 6, 0).rotateX(get(p, "chest") / 2);
        Matrix4f upper = new Matrix4f(chest).translate(0, 6, 0);
        for (int layer = 0; layer < (legacy ? 1 : 2); layer++) {
            float inf = layer * 0.25F;
            strip(new Vector3f[][]{
                    ring(upper, 6 + inf, 8 + 2 * inf, 4 + 2 * inf),
                    ring(waist, 0, 8 + 2 * inf, 4 + 2 * inf),
                    ring(torso, -inf, 8 + 2 * inf, 4 + 2 * inf)}, 16, layer == 0 ? 16 : 32, 8, 12, 4);
        }

        Matrix4f neck = new Matrix4f(chest).translate(0, 12, 0)
                .rotateY(get(p, "headYaw")).rotateX(get(p, "headPitch"));
        strip(new Vector3f[][]{ring(neck, 8, 8, 8), ring(neck, 0, 8, 8)}, 0, 0, 8, 8, 8);
        if (!legacy) {
            strip(new Vector3f[][]{ring(neck, 8.5F, 9, 9), ring(neck, -0.5F, 9, 9)}, 32, 0, 8, 8, 8);
        }

        Matrix4f rLeg = new Matrix4f(hips).translate(-2, 0, 0)
                .rotateZ(-get(p, "rLegRoll")).rotateX(-get(p, "rLegPitch"));
        Matrix4f lLeg = new Matrix4f(hips).translate(2, 0, 0)
                .rotateZ(get(p, "lLegRoll")).rotateX(-get(p, "lLegPitch"));
        limb(rLeg, 0, get(p, "rKnee"), 4, 0, 16, 0);
        limb(lLeg, 0, get(p, "lKnee"), 4, legacy ? 0 : 16, legacy ? 16 : 48, 0);
        if (!legacy) {
            limb(rLeg, 0, get(p, "rKnee"), 4, 0, 32, 0.25F);
            limb(lLeg, 0, get(p, "lKnee"), 4, 0, 48, 0.25F);
        }
    }

    /** แขน/ขายาว 12 พับตรงกลาง วงกลางใช้ครึ่งมุมและขยายให้ข้อไม่ลีบ */
    private void limb(Matrix4f base, float top, float bend, int w, int u, int v, float inf) {
        Matrix4f mid = new Matrix4f(base).translate(0, top - 6, 0).rotateX(bend / 2);
        Matrix4f low = new Matrix4f(base).translate(0, top - 6, 0).rotateX(bend);
        float miter = 1F / Math.max((float) Math.cos(bend / 2), 0.6F);
        float width = w + 2 * inf, depth = 4 + 2 * inf;
        strip(new Vector3f[][]{
                ring(base, top + inf, width, depth),
                ring(mid, 0, width, depth * miter),
                ring(low, -6 - inf, width, depth)}, u, v, w, 12, 4);
    }

    /** ลำดับจุด: หน้าขวา, หน้าซ้าย, หลังซ้าย, หลังขวา */
    private static Vector3f[] ring(Matrix4f m, float y, float w, float d) {
        float x = w / 2, z = d / 2;
        return new Vector3f[]{
                m.transformPosition(new Vector3f(-x, y, z)), m.transformPosition(new Vector3f(x, y, z)),
                m.transformPosition(new Vector3f(x, y, -z)), m.transformPosition(new Vector3f(-x, y, -z))};
    }

    private void strip(Vector3f[][] rings, int u, int v, int w, int h, int d) {
        int[] faceU = {u + d, u + d + w, u + 2 * d + w, u};
        int[] faceW = {w, d, w, d};
        for (int i = 0; i < rings.length - 1; i++) {
            float v0 = v + d + h * i / (rings.length - 1F);
            float v1 = v + d + h * (i + 1) / (rings.length - 1F);
            for (int f = 0; f < 4; f++) {
                int n = (f + 1) % 4;
                quad(rings[i][f], rings[i][n], rings[i + 1][n], rings[i + 1][f],
                        faceU[f], v0, faceU[f] + faceW[f], v1);
            }
        }
        Vector3f[] t = rings[0], e = rings[rings.length - 1];
        quad(t[3], t[2], t[1], t[0], u + d, v, u + d + w, v + d);
        quad(e[0], e[1], e[2], e[3], u + d + w, v + d, u + d + 2 * w, v);
    }

    private void quad(Vector3f a, Vector3f b2, Vector3f c, Vector3f d, float u0, float v0, float u1, float v1) {
        Vector3f n = new Vector3f(d).sub(a).cross(new Vector3f(b2).sub(a)).normalize();
        vertex(a, u0, v0, n);
        vertex(b2, u1, v0, n);
        vertex(c, u1, v1, n);
        vertex(d, u0, v1, n);
    }

    private void vertex(Vector3f p, float u, float v, Vector3f n) {
        out.vertex(world, p.x, p.y, p.z).color(r, g, b, 255).uv(u / 64F, v / 64F)
                .overlayCoords(overlay).uv2(light).normal(normals, n.x, n.y, n.z).endVertex();
    }
}
