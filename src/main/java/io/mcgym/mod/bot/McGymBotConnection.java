package io.mcgym.mod.bot;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

/**
 * In-memory dummy Connection for Singleplayer-only MCGym Bot ServerPlayers.
 * Never opens a real socket and drops all outgoing clientbound packets silently.
 */
public final class McGymBotConnection extends Connection {
    private final EmbeddedChannel embeddedChannel;

    public McGymBotConnection() {
        super(PacketFlow.SERVERBOUND);
        this.embeddedChannel = new EmbeddedChannel(this);
    }

    @Override
    public boolean isConnected() {
        return true;
    }

    @Override
    public void send(Packet<?> packet) {
        // No-op: local bot does not need clientbound network packets
    }

    @Override
    public void send(Packet<?> packet, ChannelFutureListener listener) {
        // No-op
    }

    @Override
    public void send(Packet<?> packet, ChannelFutureListener listener, boolean flush) {
        // No-op
    }

    @Override
    public void tick() {
        // No-op
    }

    @Override
    public void setReadOnly() {
        // No-op
    }

    @Override
    public void handleDisconnection() {
        // No-op
    }

    @Override
    public void disconnect(Component reason) {
        // No-op
    }

    @Override
    public void disconnect(DisconnectionDetails details) {
        // No-op
    }

    @Override
    public String getLoggableAddress(boolean logIps) {
        return "mcgym-singleplayer-local";
    }

    public void closeEmbedded() {
        try {
            embeddedChannel.close();
        } catch (Exception ignored) {
        }
    }
}
