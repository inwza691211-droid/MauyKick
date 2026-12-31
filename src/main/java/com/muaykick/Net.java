package com.muaykick;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class Net {
    private static final String V = "2";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MuayKick.ID, "main"), () -> V, V::equals, V::equals);

    public static void init() {
        CH.registerMessage(0, Sync.class, Sync::write, Sync::read, Sync::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(1, Press.class, (m, b) -> {}, b -> new Press(), Press::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(2, GlimpseSync.class, GlimpseSync::write, GlimpseSync::read, GlimpseSync::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    /** age = -1 คือจบฉาก, walker = -1 คือไม่มีตัวจริง (ใช้สกินเสื้อขาว) */
    public record GlimpseSync(int watcher, int walker, int age, double x, double y, double z, float yaw) {
        void write(FriendlyByteBuf b) {
            b.writeInt(watcher);
            b.writeInt(walker);
            b.writeInt(age);
            b.writeDouble(x);
            b.writeDouble(y);
            b.writeDouble(z);
            b.writeFloat(yaw);
        }

        static GlimpseSync read(FriendlyByteBuf b) {
            return new GlimpseSync(b.readInt(), b.readInt(), b.readInt(),
                    b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.muaykick.client.GlimpseClient.accept(this)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** phase = -1 คือจบคัตซีน */
    public record Sync(int attacker, int victim, int phase, int age, float progress,
                       double x, double y, double z, float yaw) {
        void write(FriendlyByteBuf b) {
            b.writeInt(attacker);
            b.writeInt(victim);
            b.writeInt(phase);
            b.writeInt(age);
            b.writeFloat(progress);
            b.writeDouble(x);
            b.writeDouble(y);
            b.writeDouble(z);
            b.writeFloat(yaw);
        }

        static Sync read(FriendlyByteBuf b) {
            return new Sync(b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readFloat(),
                    b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.muaykick.client.ClientScenes.accept(this)));
            ctx.get().setPacketHandled(true);
        }
    }

    public record Press() {
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            ctx.get().enqueueWork(() -> {
                if (p != null) ServerScenes.press(p);
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
