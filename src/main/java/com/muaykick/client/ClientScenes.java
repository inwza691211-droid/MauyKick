package com.muaykick.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.muaykick.MuayKick;
import com.muaykick.Net;
import com.muaykick.Timeline;
import com.muaykick.Timeline.Phase;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = MuayKick.ID, value = Dist.CLIENT)
public final class ClientScenes {
    private static final class Scene {
        int attacker, victim, age, silent;
        Phase phase;
        float progress, yaw;
        Vec3 anchor;

        Vec3 world(Vec3 local) {
            double r = Math.toRadians(yaw);
            Vec3 forward = new Vec3(-Math.sin(r), 0, Math.cos(r));
            Vec3 left = new Vec3(Math.cos(r), 0, Math.sin(r));
            return anchor.add(left.scale(local.x)).add(0, local.y, 0).add(forward.scale(local.z));
        }
    }

    private static final Map<Integer, Scene> SCENES = new HashMap<>();
    /** ผู้เล่นที่ Figura avatar ขอขยับท่าเอง */
    public static final Set<UUID> FIGURA = new HashSet<>();
    private static final Set<Integer> PUSHED = new HashSet<>();
    private static Marker camera;
    private static CameraType previousView;
    private static int flash;

    public static void accept(Net.Sync m) {
        if (m.phase() < 0) {
            SCENES.remove(m.victim());
            return;
        }
        Scene s = SCENES.computeIfAbsent(m.victim(), x -> new Scene());
        Phase phase = Phase.values()[m.phase()];
        if (s.phase != phase || Math.abs(s.age - m.age()) > 1) s.age = m.age();
        s.phase = phase;
        s.attacker = m.attacker();
        s.victim = m.victim();
        s.progress = m.progress();
        s.anchor = new Vec3(m.x(), m.y(), m.z());
        s.yaw = m.yaw();
        s.silent = 0;
    }

    private static Scene mine() {
        Player p = Minecraft.getInstance().player;
        if (p == null) return null;
        for (Scene s : SCENES.values()) {
            if (s.attacker == p.getId() || s.victim == p.getId()) return s;
        }
        return null;
    }

    static float[] pose(UUID owner) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Player p = mc.level.getPlayerByUUID(owner);
        if (p == null) return null;
        for (Scene s : SCENES.values()) {
            boolean attacker = s.attacker == p.getId();
            if (attacker || s.victim == p.getId()) {
                return Poses.pose(s.phase, attacker, s.age + mc.getFrameTime(), s.progress);
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || Minecraft.getInstance().isPaused()) return;
        SCENES.values().removeIf(s -> ++s.silent > 40);
        for (Scene s : SCENES.values()) {
            if (s.age < s.phase.ticks) s.age++;
        }
        if (flash > 0) flash--;
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        for (Scene s : SCENES.values()) {
            face(mc.level.getEntity(s.attacker), s.yaw + 180);
            face(mc.level.getEntity(s.victim), s.yaw);
        }
        Scene s = mine();
        if (s == null || mc.player.isDeadOrDying()) {
            restore();
            return;
        }
        if (camera == null) {
            previousView = mc.options.getCameraType();
            camera = new Marker(EntityType.MARKER, mc.level);
        } else if (camera.level() != mc.level) {
            camera = new Marker(EntityType.MARKER, mc.level);
        }
        mc.options.setCameraType(CameraType.FIRST_PERSON);

        Poses.Shot shot = Poses.shot(s.phase, s.age + e.renderTickTime);
        Vec3 look = s.world(shot.look());
        Vec3 pos = s.world(shot.pos());
        // กันกล้องทะลุกำแพง
        BlockHitResult hit = mc.level.clip(new ClipContext(look, pos, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() != HitResult.Type.MISS) {
            pos = hit.getLocation().add(look.subtract(hit.getLocation()).normalize().scale(0.15));
        }
        Vec3 d = look.subtract(pos);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        camera.setPos(pos.x, pos.y, pos.z);
        camera.xo = camera.xOld = pos.x;
        camera.yo = camera.yOld = pos.y;
        camera.zo = camera.zOld = pos.z;
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        camera.yRotO = yaw;
        camera.xRotO = pitch;
        if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
        // ท้องฟ้ากลางคืนมีดาวแบบในภาพ (เฉพาะจอเรา, เซิร์ฟเวอร์ซิงก์เวลาคืนให้เอง) ลบบรรทัดนี้ได้ถ้าไม่ชอบ
        mc.level.setDayTime(18000);
    }

    private static void face(Entity e, float yaw) {
        if (!(e instanceof LivingEntity l)) return;
        l.yBodyRot = l.yBodyRotO = l.yHeadRot = l.yHeadRotO = yaw;
        l.yRotO = yaw;
        l.setYRot(yaw);
        l.xRotO = 0;
        l.setXRot(0);
    }

    private static void restore() {
        if (camera == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.setCameraEntity(mc.player);
        mc.options.setCameraType(previousView);
        camera = null;
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        Scene s = mine();
        if (camera == null || s == null) return;
        float t = (float) (s.age + e.getPartialTick());
        e.setRoll(Poses.shot(s.phase, t).roll());
        float shake = Poses.shake(s.phase, t);
        e.setYaw(e.getYaw() + (float) Math.sin(t * 9.1F) * shake);
        e.setPitch(e.getPitch() + (float) Math.cos(t * 7.7F) * shake);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        Scene s = mine();
        if (camera != null && s != null) e.setFOV(Poses.shot(s.phase, s.age).fov());
    }

    @SubscribeEvent
    public static void hideOverlay(RenderGuiOverlayEvent.Pre e) {
        if (camera != null && !e.getOverlay().id().equals(VanillaGuiOverlay.CHAT_PANEL.id())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void hideHand(RenderHandEvent e) {
        if (camera != null) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderPre(RenderLivingEvent.Pre<?, ?> e) {
        LivingEntity ent = e.getEntity();
        for (Scene s : SCENES.values()) {
            boolean attacker = ent.getId() == s.attacker;
            if (!attacker && ent.getId() != s.victim) continue;

            float pt = e.getPartialTick();
            float[] pose = Poses.pose(s.phase, attacker, s.age + pt, s.progress);
            float yaw = attacker ? s.yaw + 180 : s.yaw;
            Vec3 move = s.world(new Vec3(0, 0, attacker ? Timeline.DISTANCE : 0)).subtract(ent.getPosition(pt));
            boolean humanoid = ent instanceof AbstractClientPlayer || ent instanceof ArmorStand
                    || ent.getType() == EntityType.ZOMBIE || ent.getType() == EntityType.HUSK;
            // ช็อตมุมเสย: กล้องอยู่ตรงคนโดน จึงไม่วาดตัวคนโดน (มุมมองบุคคลที่หนึ่ง)
            boolean pov = camera != null && s == mine() && !attacker && s.phase == Phase.PRESS;

            PoseStack ps = e.getPoseStack();
            ps.pushPose();
            ps.translate(move.x, move.y, move.z);
            if (pov) {
                ps.popPose();
                e.setCanceled(true);
            } else if (humanoid && !FIGURA.contains(ent.getUUID())) {
                draw(e, ent, s, pose, yaw);
                ps.popPose();
                e.setCanceled(true);
            } else {
                // Figura / ม็อบทั่วไป: ขยับทั้งตัว แล้วปล่อยให้วาดตามปกติ
                float unit = 0.9375F / 16F;
                ps.mulPose(Axis.YP.rotationDegrees(-yaw));
                ps.translate(pose[0] * unit, pose[1] * unit * (humanoid ? 1 : 0.3F), pose[2] * unit);
                ps.mulPose(Axis.YP.rotationDegrees(pose[Poses.index("spin")]));
                ps.translate(0, 12 * unit, 0);
                ps.mulPose(Axis.XP.rotationDegrees(pose[Poses.index("rootPitch")]));
                ps.translate(0, -12 * unit, 0);
                ps.mulPose(Axis.YP.rotationDegrees(yaw));
                PUSHED.add(ent.getId());
            }
            return;
        }
    }

    @SubscribeEvent
    public static void renderPost(RenderLivingEvent.Post<?, ?> e) {
        if (PUSHED.remove(e.getEntity().getId())) e.getPoseStack().popPose();
    }

    private static void draw(RenderLivingEvent.Pre<?, ?> e, LivingEntity ent, Scene s, float[] pose,
                             float yaw) {
        boolean legacy = false, slim = false, clone = ent instanceof ArmorStand;
        Entity skinOwner = clone ? Minecraft.getInstance().level.getEntity(s.victim) : ent;
        ResourceLocation texture;
        if (skinOwner instanceof AbstractClientPlayer p) {
            texture = p.getSkinTextureLocation();
            slim = "slim".equals(p.getModelName());
        } else if (ent.getType() == EntityType.ZOMBIE || ent.getType() == EntityType.HUSK) {
            texture = new ResourceLocation("textures/entity/zombie/"
                    + (ent.getType() == EntityType.HUSK ? "husk" : "zombie") + ".png");
            legacy = true;
        } else {
            texture = DefaultPlayerSkin.getDefaultSkin(ent.getUUID());
        }
        // ร่างเงาย้อมสีม่วงให้แยกออกจากตัวเรา
        JointModel.render(e.getPoseStack(), e.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(texture)),
                pose, yaw, slim, legacy, LightTexture.FULL_BRIGHT,
                LivingEntityRenderer.getOverlayCoords(ent, 0), clone ? 190 : 255, clone ? 150 : 255, clone ? 210 : 255);
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent e) {
        if (mine() == null) return;
        Input in = e.getInput();
        in.leftImpulse = 0;
        in.forwardImpulse = 0;
        in.up = in.down = in.left = in.right = false;
        in.jumping = false;
        in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void noAttack(InputEvent.InteractionKeyMappingTriggered e) {
        if (mine() != null) {
            e.setSwingHand(false);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void key(InputEvent.Key e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || e.getKey() != GLFW.GLFW_KEY_SPACE
                || e.getAction() != GLFW.GLFW_PRESS) return;
        Scene s = mine();
        if (s != null && s.phase == Phase.PRESS && s.victim == mc.player.getId()) {
            Net.CH.sendToServer(new Net.Press());
            flash = 2;
        }
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        Scene s = mine();
        if (s == null || s.phase != Phase.PRESS || mc.player == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int cx = g.guiWidth() / 2;
        int y = (int) (g.guiHeight() * 0.57F);
        int width = Math.min(200, g.guiWidth() / 2);
        int left = cx - width / 2;
        int split = left + Math.round(width * s.progress);

        if (s.victim == mc.player.getId()) {
            g.drawCenteredString(mc.font, "Mash SPACE to push back!", cx, y, 0xFFFFD75A);
            g.fill(cx - 36, y + 12, cx + 36, y + 30, 0xFFD4AF37);
            g.fill(cx - 34, y + 14, cx + 34, y + 28, flash > 0 ? 0xFF9A7420 : 0xFF4A3208);
            g.drawCenteredString(mc.font, "SPACE", cx, y + 17, 0xFFFFFFFF);
        }
        g.fill(left, y + 35, split, y + 39, 0xFF4FB4FF);
        g.fill(split, y + 35, left + width, y + 39, 0xFFFF5555);
        g.fill(split - 1, y + 32, split + 1, y + 42, 0xFFFFFFFF);
        float seconds = Math.max(0, (s.phase.ticks - s.age - e.getPartialTick()) / 20F);
        g.drawCenteredString(mc.font, String.format(Locale.ROOT, "%.1f", seconds), cx, y + 45, 0xFFFFFFFF);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        SCENES.clear();
        PUSHED.clear();
        FIGURA.clear();
        if (camera != null) Minecraft.getInstance().options.setCameraType(previousView);
        camera = null;
    }
}
