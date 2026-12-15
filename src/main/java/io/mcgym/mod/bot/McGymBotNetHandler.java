package io.mcgym.mod.bot;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * Lightweight ServerGamePacketListenerImpl for Singleplayer MCGym Bots.
 * Prevents keep-alive kicks and discards outgoing packets with zero overhead.
 */
public final class McGymBotNetHandler extends ServerGamePacketListenerImpl {
    public McGymBotNetHandler(
        MinecraftServer server,
        McGymBotConnection connection,
        ServerPlayer player,
        CommonListenerCookie cookie
    ) {
        super(server, connection, player, cookie);
    }

    @Override
    public void tick() {
        // Prevent keep-alive disconnect and client-timeout checks
    }

    @Override
    protected void keepConnectionAlive() {
        // No-op
    }

    @Override
    public void send(Packet<?> packet) {
        // No-op
    }

    @Override
    public void send(Packet<?> packet, ChannelFutureListener listener) {
        // No-op
    }

    @Override
    public void disconnect(Component reason) {
        // Managed by BotManager.despawnAll()
    }

    @Override
    public void disconnect(DisconnectionDetails details) {
        // Managed by BotManager.despawnAll()
    }
}
