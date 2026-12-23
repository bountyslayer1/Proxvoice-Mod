package dev.proxvoice;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

public class ProxVoice implements ModInitializer {
    public static final double RANGE = 48;
    private final Map<UUID, Long> lastHeard = new HashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(Packets.Mic.TYPE, Packets.Mic.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Packets.Voice.TYPE, Packets.Voice.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(Packets.Mic.TYPE, (packet, context) -> {
            ServerPlayer speaker = context.player();
            if (speaker.isSpectator() || packet.audio().length != Adpcm.BYTES) return;
            ServerLevel level = (ServerLevel) speaker.level();
            Packets.Voice voice = new Packets.Voice(speaker.getUUID(), packet.audio());
            for (ServerPlayer other : level.players()) {
                if (other != speaker && other.distanceTo(speaker) <= RANGE && ServerPlayNetworking.canSend(other, Packets.Voice.TYPE)) {
                    ServerPlayNetworking.send(other, voice);
                }
            }
            alertMobs(level, speaker, Adpcm.loudness(Adpcm.decode(packet.audio())));
        });
    }

    /** Monsters walk to where they heard you. Louder voices carry further. */
    private void alertMobs(ServerLevel level, ServerPlayer speaker, double loudness) {
        if (loudness < 1200 || speaker.isCreative()) return;
        long now = level.getGameTime();
        if (now - lastHeard.getOrDefault(speaker.getUUID(), 0L) < 20) return;
        lastHeard.put(speaker.getUUID(), now);
        double radius = loudness > 6000 ? 28 : 14;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, speaker.getBoundingBox().inflate(radius), m -> m instanceof Enemy)) {
            if (mob.getTarget() == null) {
                mob.getNavigation().moveTo(speaker.getX(), speaker.getY(), speaker.getZ(), 1.0);
            }
        }
    }
}
