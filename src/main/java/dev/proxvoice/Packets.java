package dev.proxvoice;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class Packets {
    public record Mic(byte[] audio) implements CustomPacketPayload {
        public static final Type<Mic> TYPE = new Type<>(Identifier.fromNamespaceAndPath("proxvoice", "mic"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Mic> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeByteArray(p.audio()),
                buf -> new Mic(buf.readByteArray(Adpcm.BYTES)));
        @Override public Type<Mic> type() { return TYPE; }
    }

    public record Voice(UUID speaker, byte[] audio) implements CustomPacketPayload {
        public static final Type<Voice> TYPE = new Type<>(Identifier.fromNamespaceAndPath("proxvoice", "voice"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Voice> CODEC = StreamCodec.of(
                (buf, p) -> { buf.writeUUID(p.speaker()); buf.writeByteArray(p.audio()); },
                buf -> new Voice(buf.readUUID(), buf.readByteArray(Adpcm.BYTES)));
        @Override public Type<Voice> type() { return TYPE; }
    }
}
