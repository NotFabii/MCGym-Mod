package io.mcgym.mod.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * C2S & S2C CustomPacketPayloads for singleplayer integrated-server bot control & HUD sync.
 */
public final class McGymPayloads {
    private McGymPayloads() {}

    public static final String MOD_ID = "mcgym_bots";

    public record SpawnBotPayload(
        String kitId,
        String modelFile,
        String botName,
        boolean mirror,
        boolean deterministic,
        boolean autoEquipPlayer,
        boolean autoRespawn,
        boolean showcaseFastShield,
        boolean passiveDummy,
        int spawnDistance
    ) implements CustomPacketPayload {
        public static final Type<SpawnBotPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "spawn_bot"));

        public static final StreamCodec<FriendlyByteBuf, SpawnBotPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.kitId);
                buf.writeUtf(p.modelFile);
                buf.writeUtf(p.botName);
                buf.writeBoolean(p.mirror);
                buf.writeBoolean(p.deterministic);
                buf.writeBoolean(p.autoEquipPlayer);
                buf.writeBoolean(p.autoRespawn);
                buf.writeBoolean(p.showcaseFastShield);
                buf.writeBoolean(p.passiveDummy);
                buf.writeVarInt(p.spawnDistance);
            },
            buf -> new SpawnBotPayload(
                buf.readUtf(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt()
            )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SimpleActionPayload(int action) implements CustomPacketPayload {
        public static final int ACTION_DESPAWN_ALL = 0;
        public static final int ACTION_TOGGLE_PAUSE = 1;
        public static final int ACTION_RELOAD_MODELS = 2;

        public static final Type<SimpleActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "simple_action"));

        public static final StreamCodec<FriendlyByteBuf, SimpleActionPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SimpleActionPayload::action, SimpleActionPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record EquipKitPayload(String kitId, boolean saveLayout, boolean resetLayout) implements CustomPacketPayload {
        public static final Type<EquipKitPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "equip_kit"));

        public static final StreamCodec<FriendlyByteBuf, EquipKitPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.kitId);
                buf.writeBoolean(p.saveLayout);
                buf.writeBoolean(p.resetLayout);
            },
            buf -> new EquipKitPayload(buf.readUtf(), buf.readBoolean(), buf.readBoolean())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record BotHudStatePayload(
        int activeCount,
        boolean paused,
        String kitId,
        String botName,
        String modelLabel,
        float botHp,
        float botAbsorption,
        String botState
    ) implements CustomPacketPayload {
        public static final Type<BotHudStatePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "hud_state"));

        public static final StreamCodec<FriendlyByteBuf, BotHudStatePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.activeCount);
                buf.writeBoolean(p.paused);
                buf.writeUtf(p.kitId);
                buf.writeUtf(p.botName);
                buf.writeUtf(p.modelLabel);
                buf.writeFloat(p.botHp);
                buf.writeFloat(p.botAbsorption);
                buf.writeUtf(p.botState);
            },
            buf -> new BotHudStatePayload(
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readUtf()
            )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
