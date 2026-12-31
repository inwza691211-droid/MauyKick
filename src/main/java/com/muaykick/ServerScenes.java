package com.muaykick;

import com.muaykick.Timeline.Phase;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;

@Mod.EventBusSubscriber(modid = MuayKick.ID)
public final class ServerScenes {
    private static final String CLONE = "muaykick_clone";
    private static final String FROZEN = "muaykick_frozen";
    private static final List<Scene> ACTIVE = new ArrayList<>();
    private static boolean striking;

    private static final class Scene {
        ServerLevel level;
        LivingEntity attacker, victim;
        Phase phase = Phase.KICK;
        int age;
        int lastPress = -1;
        float progress = Timeline.START_PROGRESS;
        Vec3 anchor, dir;
        float yaw;
        boolean clone;
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("muaykick")
                .requires(c -> c.hasPermission(2))
                .executes(c -> attack(c.getSource().getPlayerOrException()))
                .then(Commands.literal("self").executes(c -> self(c.getSource().getPlayerOrException()))));
    }

    private static int attack(ServerPlayer p) {
        if (busy(p) || !p.onGround()) return fail(p, "ต้องยืนบนพื้น และไม่ได้อยู่ในคัตซีน");
        LivingEntity target = nearest(p, x -> true);
        if (target == null) return fail(p, "ไม่มีเป้าหมายในระยะ 5 บล็อก");
        start(p.serverLevel(), p, target, false);
        return 1;
    }

    private static int self(ServerPlayer p) {
        if (busy(p) || !p.onGround()) return fail(p, "ต้องยืนบนพื้น และไม่ได้อยู่ในคัตซีน");
        ServerLevel level = p.serverLevel();
        LivingEntity other = nearest(p, x -> x instanceof Player);
        if (other != null) {
            start(level, other, p, false);
        } else {
            // ไม่มีผู้เล่นอื่น: สร้างร่างเงา (ใช้สกินของเรา) มาเป็นคนเตะ
            Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(Timeline.DISTANCE));
            ArmorStand stand = new ArmorStand(level, at.x, at.y, at.z);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            stand.setInvulnerable(true);
            stand.addTag(CLONE);
            level.addFreshEntity(stand);
            start(level, stand, p, true);
        }
        return 1;
    }

    private static int fail(ServerPlayer p, String message) {
        p.sendSystemMessage(Component.literal(message));
        return 0;
    }

    /** หาเป้าหมายแค่ 1 ตัว: ผู้เล่นก่อน แล้วค่อยตัวที่ใกล้สุด */
    static LivingEntity nearest(ServerPlayer p, Predicate<LivingEntity> extra) {
        Comparator<LivingEntity> order = Comparator.comparingInt((LivingEntity x) -> x instanceof Player ? 0 : 1)
                .thenComparingDouble(x -> p.distanceToSqr(x));
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(Timeline.RANGE),
                        x -> x != p && x.isAlive() && !(x instanceof ArmorStand) && !x.isSpectator()
                                && x.onGround() && !busy(x) && p.distanceTo(x) <= Timeline.RANGE && extra.test(x))
                .stream().min(order).orElse(null);
    }

    static boolean busy(Entity e) {
        for (Scene s : ACTIVE) {
            if (s.attacker == e || s.victim == e) return true;
        }
        return Glimpse.busy(e);
    }

    private static void start(ServerLevel level, LivingEntity attacker, LivingEntity victim, boolean clone) {
        Scene s = new Scene();
        s.level = level;
        s.attacker = attacker;
        s.victim = victim;
        s.clone = clone;
        s.anchor = victim.position();
        Vec3 d = attacker.position().subtract(s.anchor).multiply(1, 0, 1);
        if (d.lengthSqr() < 1.0E-4) d = Vec3.directionFromRotation(0, victim.getYRot());
        s.dir = d.normalize();
        s.yaw = (float) Math.toDegrees(Math.atan2(-s.dir.x, s.dir.z));
        freeze(attacker);
        freeze(victim);
        ACTIVE.add(s);
        sound(s, 1.0F);
        sync(s, s.phase.ordinal());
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

    private static boolean step(Scene s) {
        if (s.attacker.isRemoved() || s.victim.isRemoved()
                || s.attacker.level() != s.level || s.victim.level() != s.level) return false;
        if (s.phase != Phase.FINISH && (!s.attacker.isAlive() || !s.victim.isAlive())) return false;

        s.age++;
        hold(s.attacker, s.anchor.add(s.dir.scale(Timeline.DISTANCE)), s.yaw + 180);
        hold(s.victim, s.anchor, s.yaw);

        switch (s.phase) {
            case KICK -> {
                if (s.age == Timeline.KICK_HIT) impact(s);
                if (s.age >= s.phase.ticks) next(s, Phase.KNEEL);
            }
            case KNEEL -> {
                if (s.age >= s.phase.ticks) next(s, Phase.PRESS);
            }
            case PRESS -> {
                s.progress = Math.max(0, s.progress - Timeline.DECAY);
                if (s.progress >= 0.999F) {
                    sound(s, 1.4F);
                    next(s, Phase.ESCAPE);
                } else if (s.age >= s.phase.ticks) {
                    next(s, Phase.FINISH);
                }
            }
            case ESCAPE -> {
                if (s.age >= s.phase.ticks) return false;
            }
            case FINISH -> {
                if (s.age == Timeline.FINISH_HIT) {
                    impact(s);
                    DamageSource src = s.attacker instanceof Player p
                            ? s.level.damageSources().playerAttack(p)
                            : s.level.damageSources().mobAttack(s.attacker);
                    striking = true;
                    s.victim.invulnerableTime = 0;
                    s.victim.hurt(src, Timeline.FINISH_DAMAGE);
                    striking = false;
                }
                if (s.age >= s.phase.ticks) return false;
            }
        }
        sync(s, s.phase.ordinal());
        return true;
    }

    private static void next(Scene s, Phase phase) {
        s.phase = phase;
        s.age = 0;
    }

    static void press(ServerPlayer p) {
        for (Scene s : ACTIVE) {
            // นับได้สูงสุด 1 ครั้งต่อ tick กันส่งแพ็กเก็ตรัว
            if (s.victim == p && s.phase == Phase.PRESS && s.lastPress != s.age) {
                s.lastPress = s.age;
                s.progress = Math.min(1, s.progress + Timeline.PRESS_GAIN);
            }
        }
    }

    static void hold(LivingEntity e, Vec3 pos, float yaw) {
        if (!e.isAlive()) return;
        if (e.position().distanceToSqr(pos) > 0.04) {
            if (e instanceof ServerPlayer p) p.connection.teleport(pos.x, pos.y, pos.z, yaw, 0);
            else e.moveTo(pos.x, pos.y, pos.z, yaw, 0);
        }
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0;
    }

    static void freeze(LivingEntity e) {
        if (e instanceof Mob m && !m.isNoAi()) {
            m.setNoAi(true);
            m.addTag(FROZEN);
        }
    }

    static void thaw(Entity e) {
        if (e instanceof Mob m && m.removeTag(FROZEN)) m.setNoAi(false);
    }

    private static void impact(Scene s) {
        Vec3 p = s.anchor.add(s.dir.scale(0.25)).add(0, 1.1, 0);
        s.level.sendParticles(ParticleTypes.EXPLOSION, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        s.level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 40, 0.25, 0.25, 0.25, 0.7);
        s.level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 20, 0.1, 0.1, 0.1, 0.2);
        sound(s, 0.7F);
    }

    private static void sound(Scene s, float pitch) {
        s.level.playSound(null, s.anchor.x, s.anchor.y + 1, s.anchor.z,
                SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.5F, pitch);
    }

    private static void sync(Scene s, int phase) {
        Net.Sync msg = new Net.Sync(s.attacker.getId(), s.victim.getId(), phase, s.age, s.progress,
                s.anchor.x, s.anchor.y, s.anchor.z, s.yaw);
        for (ServerPlayer p : s.level.players()) {
            if (p == s.attacker || p == s.victim || p.distanceToSqr(s.anchor) < 64 * 64) {
                Net.CH.send(PacketDistributor.PLAYER.with(() -> p), msg);
            }
        }
    }

    private static void end(Scene s) {
        sync(s, -1);
        thaw(s.attacker);
        thaw(s.victim);
        // ย้ายตัวจริงไปยังจุดที่ท่าจบ เพื่อไม่ให้ภาพกระตุกกลับ
        if (s.phase == Phase.FINISH) shift(s.victim, s.dir.scale(-1.2));
        if (s.phase == Phase.ESCAPE && !s.clone) shift(s.attacker, s.dir.scale(0.4));
        if (s.clone) s.attacker.discard();
    }

    private static void shift(LivingEntity e, Vec3 by) {
        if (!e.isAlive() || !e.level().noCollision(e, e.getBoundingBox().move(by))) return;
        Vec3 to = e.position().add(by);
        if (e instanceof ServerPlayer p) p.connection.teleport(to.x, to.y, to.z, p.getYRot(), p.getXRot());
        else e.moveTo(to.x, to.y, to.z, e.getYRot(), e.getXRot());
    }

    @SubscribeEvent
    public static void protect(LivingAttackEvent e) {
        if (!striking && !e.getEntity().level().isClientSide && busy(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        for (Iterator<Scene> it = ACTIVE.iterator(); it.hasNext(); ) {
            Scene s = it.next();
            if (s.attacker == e.getEntity() || s.victim == e.getEntity()) {
                end(s);
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) {
        ACTIVE.forEach(ServerScenes::end);
        ACTIVE.clear();
    }

    /** เก็บกวาดถ้าเกมปิดกลางคัตซีน */
    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !e.loadedFromDisk()) return;
        if (e.getEntity().getTags().contains(CLONE)) e.setCanceled(true);
        else thaw(e.getEntity());
    }
}
