package com.muaykick;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** ฉาก "มองตามไม่ทัน" ฝั่งเซิร์ฟเวอร์ ตัวละครในจอวาดฝั่ง client ตัวจริงแค่ยืนค้าง */
@Mod.EventBusSubscriber(modid = MuayKick.ID)
public final class Glimpse {
    private static final class Scene {
        ServerLevel level;
        LivingEntity watcher, walker;   // walker เป็น null ได้
        Vec3 watcherPos, walkerPos;
        float yaw;
        int age;
    }

    private static final List<Scene> ACTIVE = new ArrayList<>();

    static boolean busy(Entity e) {
        for (Scene s : ACTIVE) {
            if (s.watcher == e || s.walker == e) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("muaykick")
                .requires(c -> c.hasPermission(2))
                .then(Commands.literal("glimpse")
                        .executes(c -> other(c.getSource().getPlayerOrException()))
                        .then(Commands.literal("self").executes(c -> self(c.getSource().getPlayerOrException())))));
    }

    /** เราเป็นตัวเสื้อขาว เป้าหมายโดนหลอก */
    private static int other(ServerPlayer p) {
        LivingEntity target = ServerScenes.nearest(p, x -> true);
        if (ServerScenes.busy(p) || !p.onGround() || target == null) return fail(p);
        start(p.serverLevel(), target, p, p.getYRot());
        return 1;
    }

    /** เราเป็นตัวเสื้อดำ */
    private static int self(ServerPlayer p) {
        if (ServerScenes.busy(p) || !p.onGround()) return fail(p);
        start(p.serverLevel(), p, ServerScenes.nearest(p, x -> x instanceof Player), p.getYRot());
        return 1;
    }

    private static int fail(ServerPlayer p) {
        p.sendSystemMessage(Component.literal("ต้องยืนบนพื้น ไม่ได้อยู่ในคัตซีน และมีเป้าหมายในระยะ 5 บล็อก"));
        return 0;
    }

    private static void start(ServerLevel level, LivingEntity watcher, LivingEntity walker, float yaw) {
        Scene s = new Scene();
        s.level = level;
        s.watcher = watcher;
        s.walker = walker;
        s.watcherPos = watcher.position();
        s.yaw = yaw;
        ServerScenes.freeze(watcher);
        if (walker != null) {
            s.walkerPos = walker.position();
            ServerScenes.freeze(walker);
        }
        ACTIVE.add(s);
        sync(s, 0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        for (Iterator<Scene> it = ACTIVE.iterator(); it.hasNext(); ) {
            Scene s = it.next();
            if (!step(s)) {
                end(s);
                it.remove();
            }
        }
    }

    private static boolean gone(Scene s, LivingEntity e) {
        return e.isRemoved() || !e.isAlive() || e.level() != s.level;
    }

    private static boolean step(Scene s) {
        if (gone(s, s.watcher) || (s.walker != null && gone(s, s.walker))) return false;
        if (++s.age >= Timeline.G_END) return false;
        ServerScenes.hold(s.watcher, s.watcherPos, s.watcher.getYRot());
        if (s.walker != null) ServerScenes.hold(s.walker, s.walkerPos, s.walker.getYRot());

        int t = s.age;
        if (t == Timeline.G_FEET + 8) sound(s, SoundEvents.STONE_STEP, 1.5F, 0.6F);
        boolean walking = (t >= Timeline.G_WATCH && t < Timeline.G_TURN) || t >= Timeline.G_REVEAL;
        if (walking && t % 11 == 0) sound(s, SoundEvents.STONE_STEP, 0.6F, 0.8F);
        if (t == Timeline.G_SHOCK + 2 || t == Timeline.G_SHOCK + 26) sound(s, SoundEvents.WARDEN_HEARTBEAT, 2.0F, 1.0F);
        sync(s, t);
        return true;
    }

    private static void sound(Scene s, SoundEvent sound, float volume, float pitch) {
        s.level.playSound(null, s.watcherPos.x, s.watcherPos.y + 1, s.watcherPos.z, sound, SoundSource.PLAYERS,
                volume, pitch);
    }

    private static void sync(Scene s, int age) {
        Net.GlimpseSync msg = new Net.GlimpseSync(s.watcher.getId(), s.walker == null ? -1 : s.walker.getId(), age,
                s.watcherPos.x, s.watcherPos.y, s.watcherPos.z, s.yaw);
        for (ServerPlayer p : s.level.players()) {
            if (p == s.watcher || p == s.walker || p.distanceToSqr(s.watcherPos) < 64 * 64) {
                Net.CH.send(PacketDistributor.PLAYER.with(() -> p), msg);
            }
        }
    }

    private static void end(Scene s) {
        sync(s, -1);
        ServerScenes.thaw(s.watcher);
        if (s.walker != null) ServerScenes.thaw(s.walker);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        for (Iterator<Scene> it = ACTIVE.iterator(); it.hasNext(); ) {
            Scene s = it.next();
            if (s.watcher == e.getEntity() || s.walker == e.getEntity()) {
                end(s);
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) {
        ACTIVE.forEach(Glimpse::end);
        ACTIVE.clear();
    }
}
