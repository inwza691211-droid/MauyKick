package com.muaykick.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.muaykick.MuayKick;
import com.muaykick.Net;
import com.muaykick.Timeline;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = MuayKick.ID, value = Dist.CLIENT)
public final class GlimpseClient {
    private static final class Scene {
        int watcher, walker, age, silent;
        Vec3 origin;
        float yaw;

        Vec3 world(double side, double up, double forward) {
            double r = Math.toRadians(yaw);
            return origin.add(Math.cos(r) * side - Math.sin(r) * forward, up,
                    Math.sin(r) * side + Math.cos(r) * forward);
        }
    }

    private static final Map<Integer, Scene> SCENES = new HashMap<>();
    private static final ResourceLocation WHITE = texture("white"), BLACK = texture("black"), RED = texture("red");
    private static Marker camera;
    private static CameraType previousView;
    private static boolean passthrough;

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(MuayKick.ID, "textures/" + name + ".png");
    }

    public static void accept(Net.GlimpseSync m) {
        if (m.age() < 0) {
            SCENES.remove(m.watcher());
            return;
        }
        Scene s = SCENES.computeIfAbsent(m.watcher(), x -> new Scene());
        if (s.origin == null || Math.abs(s.age - m.age()) > 1) s.age = m.age();
        s.watcher = m.watcher();
        s.walker = m.walker();
        s.origin = new Vec3(m.x(), m.y(), m.z());
        s.yaw = m.yaw();
        s.silent = 0;
    }

    private static boolean involved(Entity e) {
        for (Scene s : SCENES.values()) {
            if (e.getId() == s.watcher || e.getId() == s.walker) return true;
        }
        return false;
    }

    private static Scene mine() {
        Player p = Minecraft.getInstance().player;
        if (p == null) return null;
        for (Scene s : SCENES.values()) {
            if (s.watcher == p.getId() || s.walker == p.getId()) return s;
        }
        return null;
    }

    /** สำหรับสคริปต์ Figura */
    static float[] pose(UUID owner) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Player p = mc.level.getPlayerByUUID(owner);
        if (p == null) return null;
        for (Scene s : SCENES.values()) {
            if (s.watcher != p.getId() && s.walker != p.getId()) continue;
            GlimpsePoses.Actor a = GlimpsePoses.actor(s.walker == p.getId(), s.age + mc.getFrameTime());
            return a == null ? new float[Poses.NAMES.length] : a.pose();
        }
        return null;
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || Minecraft.getInstance().isPaused()) return;
        SCENES.values().removeIf(s -> ++s.silent > 40);
        for (Scene s : SCENES.values()) {
            if (s.age < Timeline.G_END) s.age++;
        }
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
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

        GlimpsePoses.Shot shot = GlimpsePoses.shot(s.age + e.renderTickTime);
        Vec3 pos = s.world(shot.side(), shot.up(), shot.forward());
        float yaw = s.yaw - shot.turn();
        camera.setPos(pos.x, pos.y, pos.z);
        camera.xo = camera.xOld = pos.x;
        camera.yo = camera.yOld = pos.y;
        camera.zo = camera.zOld = pos.z;
        camera.setYRot(yaw);
        camera.setXRot(shot.pitch());
        camera.yRotO = yaw;
        camera.xRotO = shot.pitch();
        if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
        mc.level.setDayTime(18000);
    }

    private static void restore() {
        if (camera == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.setCameraEntity(mc.player);
        mc.options.setCameraType(previousView);
        camera = null;
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || SCENES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        PoseStack ps = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float partial = e.getPartialTick();
        for (Scene s : SCENES.values()) {
            float t = s.age + partial;
            drawActor(s, false, t, ps, cam, buffers, partial);
            drawActor(s, true, t, ps, cam, buffers, partial);
            if (t >= Timeline.G_FEET && t < Timeline.G_WATCH) {
                drawLegs(s, t - Timeline.G_FEET, ps, cam, buffers);
                drawBlade(s, ps, cam, buffers.getBuffer(RenderType.entityCutoutNoCull(RED)));
            }
        }
        buffers.endBatch();
    }

    private static void drawActor(Scene s, boolean walker, float t, PoseStack ps, Vec3 cam,
                                  MultiBufferSource buffers, float partial) {
        GlimpsePoses.Actor a = GlimpsePoses.actor(walker, t);
        if (a == null) return;
        Minecraft mc = Minecraft.getInstance();
        int id = walker ? s.walker : s.watcher;
        Entity entity = id < 0 ? null : mc.level.getEntity(id);
        Vec3 pos = s.world(a.side(), 0, a.forward()).subtract(cam);
        int light = LightTexture.pack(8, 12);

        if (entity instanceof AbstractClientPlayer player && ClientScenes.FIGURA.contains(player.getUUID())) {
            drawFigura(player, a.pose(), s.yaw, pos, ps, buffers, light, partial);
            return;
        }
        ResourceLocation skin = walker ? WHITE : BLACK;
        boolean slim = false;
        if (entity instanceof AbstractClientPlayer player) {
            skin = player.getSkinTextureLocation();
            slim = "slim".equals(player.getModelName());
        }
        ps.pushPose();
        ps.translate(pos.x, pos.y, pos.z);
        JointModel.render(ps, buffers.getBuffer(RenderType.entityCutoutNoCull(skin)), a.pose(), s.yaw, slim, false,
                light, OverlayTexture.NO_OVERLAY, 255, 255, 255);
        ps.popPose();
    }

    /** ขาของตัวเสื้อดำในช็อตระดับเท้า ปลายเท้าชี้ไปซ้ายจอ */
    private static void drawLegs(Scene s, float age, PoseStack ps, Vec3 cam, MultiBufferSource buffers) {
        Entity entity = Minecraft.getInstance().level.getEntity(s.watcher);
        ResourceLocation skin = entity instanceof AbstractClientPlayer p ? p.getSkinTextureLocation() : BLACK;
        Vec3 pos = s.world(0, 0, 0).subtract(cam);
        ps.pushPose();
        ps.translate(pos.x, pos.y, pos.z);
        JointModel.renderCloseLegs(ps, buffers.getBuffer(RenderType.entityCutoutNoCull(skin)), s.yaw - 90, age,
                LightTexture.pack(8, 12));
        ps.popPose();
    }

    /** ให้ avatar Figura วาดตัวเองตรงตำแหน่งในฉาก (ท่าแขนขามาจากสคริปต์) */
    private static void drawFigura(LivingEntity l, float[] pose, float sceneYaw, Vec3 pos, PoseStack ps,
                                   MultiBufferSource buffers, int light, float partial) {
        float facing = sceneYaw - pose[Poses.index("spin")];
        float body = l.yBodyRot, bodyO = l.yBodyRotO, head = l.yHeadRot, headO = l.yHeadRotO;
        float yaw = l.getYRot(), yawO = l.yRotO, pitch = l.getXRot(), pitchO = l.xRotO;
        l.yBodyRot = l.yBodyRotO = l.yHeadRot = l.yHeadRotO = l.yRotO = facing;
        l.setYRot(facing);
        l.setXRot(0);
        l.xRotO = 0;
        passthrough = true;
        Minecraft.getInstance().getEntityRenderDispatcher().render(l, pos.x, pos.y + pose[1] * 0.9375 / 16, pos.z,
                facing, partial, ps, buffers, light);
        passthrough = false;
        l.yBodyRot = body;
        l.yBodyRotO = bodyO;
        l.yHeadRot = head;
        l.yHeadRotO = headO;
        l.setYRot(yaw);
        l.yRotO = yawO;
        l.setXRot(pitch);
        l.xRotO = pitchO;
    }

    /** ของสีแดงปลายแหลมในช็อตระดับเท้า */
    private static void drawBlade(Scene s, PoseStack ps, Vec3 cam, VertexConsumer out) {
        Vec3 a = s.world(0.02, 1.15, 0.1).subtract(cam), b = s.world(0.14, 1.15, 0.1).subtract(cam);
        Vec3 tip = s.world(0.31, 0.24, 0.25).subtract(cam);
        for (Vec3 p : new Vec3[]{a, b, tip, tip}) {
            out.vertex(ps.last().pose(), (float) p.x, (float) p.y, (float) p.z).color(255, 255, 255, 255)
                    .uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.pack(10, 12))
                    .normal(ps.last().normal(), 0, 1, 0).endVertex();
        }
    }

    @SubscribeEvent
    public static void hideReal(RenderLivingEvent.Pre<?, ?> e) {
        if (!passthrough && involved(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void hideName(RenderNameTagEvent e) {
        if (involved(e.getEntity())) e.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        Scene s = mine();
        if (camera == null || s == null) return;
        float a = (float) (s.age + e.getPartialTick()) - Timeline.G_SHOCK;
        if (a >= 0 && a < 8) e.setYaw(e.getYaw() + (float) Math.sin(a * 5F) * 1.2F * (1 - a / 8));
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        Scene s = mine();
        if (camera != null && s != null) e.setFOV(GlimpsePoses.shot(s.age).fov());
    }

    @SubscribeEvent
    public static void hideOverlay(RenderGuiOverlayEvent.Pre e) {
        if (camera != null && !e.getOverlay().id().equals(VanillaGuiOverlay.CHAT_PANEL.id())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void hideHand(RenderHandEvent e) {
        if (camera != null) e.setCanceled(true);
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
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        SCENES.clear();
        if (camera != null) Minecraft.getInstance().options.setCameraType(previousView);
        camera = null;
    }
}
