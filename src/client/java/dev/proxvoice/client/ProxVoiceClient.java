package dev.proxvoice.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.proxvoice.Packets;
import dev.proxvoice.ProxVoice;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.sdl.SDLScancode;

public class ProxVoiceClient implements ClientModInitializer {
    private static final UUID SELF_TEST = new UUID(0, 0);
    private static volatile boolean testing;
    private int ticks;
    private String shownError;

    private static KeyMapping key(String name, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.proxvoice." + name,
                InputConstants.Type.KEYBOARD, code, KeyMapping.Category.MISC));
    }

    @Override
    public void onInitializeClient() {
        KeyMapping talk = key("talk", SDLScancode.SDL_SCANCODE_V);
        KeyMapping mode = key("mode", SDLScancode.SDL_SCANCODE_B);
        KeyMapping voice = key("effect", SDLScancode.SDL_SCANCODE_N);
        KeyMapping mute = key("mute", SDLScancode.SDL_SCANCODE_M);
        KeyMapping test = key("test", SDLScancode.SDL_SCANCODE_J);

        ClientPlayNetworking.registerGlobalReceiver(Packets.Voice.TYPE,
                (packet, context) -> Audio.receive(packet.speaker(), packet.audio()));

        Audio.start(data -> Minecraft.getInstance().execute(() -> {
            if (testing) Audio.receive(SELF_TEST, data);
            if (ClientPlayNetworking.canSend(Packets.Mic.TYPE)) ClientPlayNetworking.send(new Packets.Mic(data));
        }));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Audio.inWorld = client.player != null;
            if (client.player == null) {
                Audio.SPEAKERS.clear();
                return;
            }
            Audio.talkHeld = talk.isDown();
            while (mode.consumeClick()) {
                Audio.openMic = !Audio.openMic;
                say(client, Audio.openMic ? "Open mic" : "Push to talk");
            }
            while (voice.consumeClick()) {
                Audio.effect = (Audio.effect + 1) % Audio.EFFECTS.length;
                say(client, "Voice: " + Audio.EFFECTS[Audio.effect]);
            }
            while (mute.consumeClick()) {
                Audio.muted = !Audio.muted;
                say(client, Audio.muted ? "Mic muted" : "Mic on");
            }
            while (test.consumeClick()) {
                testing = !testing;
                say(client, testing ? "Hearing yourself (use headphones)" : "Test off");
            }
            if (Audio.error != null && !Audio.error.equals(shownError)) {
                shownError = Audio.error;
                client.player.sendSystemMessage(Component.literal(shownError));
            }
            if (ticks++ % 4 == 0) place(client);
        });
    }

    private static void say(Minecraft client, String text) {
        client.player.sendOverlayMessage(Component.literal(text));
    }

    /** Works out how each voice should sound from where you are standing. */
    private static void place(Minecraft client) {
        Player me = client.player;
        Audio.SPEAKERS.forEach((id, s) -> {
            Player them = id.equals(SELF_TEST) ? me : client.level.getPlayerByUUID(id);
            if (them == null) {
                s.gain = 0;
                return;
            }
            Vec3 ear = me.getEyePosition();
            Vec3 mouth = them.getEyePosition();
            Vec3 to = mouth.subtract(ear);
            double distance = to.length();
            float near = (float) Math.max(0, 1 - distance / ProxVoice.RANGE);
            boolean wall = them != me && client.level.clip(new ClipContext(ear, mouth,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me)).getType() != HitResult.Type.MISS;
            double yaw = Math.toRadians(me.getYRot());
            // positive = the speaker is on your right
            double side = distance < 0.5 ? 0 : (-Math.cos(yaw) * to.x - Math.sin(yaw) * to.z) / distance;
            s.pan = (float) (side * 0.7);
            s.gain = near * near * (wall ? 0.6f : 1);
            s.muffled = wall;
            BlockPos head = BlockPos.containing(mouth);
            boolean cave = !client.level.canSeeSky(head) && head.getY() < 55;
            s.echo = cave ? 0.45f : 0;
            if (them == me) s.gain = 0.8f;
        });
    }
}
