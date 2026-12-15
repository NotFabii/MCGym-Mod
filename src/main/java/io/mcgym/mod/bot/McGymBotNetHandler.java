package io.mcgym.mod.bot;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * Lightweight ServerGamePacketListenerImpl for Singleplayer MCGym Bots.
 * Intercepts vanilla ServerPlayer knockback & explosion packets (melee KB, Sprint-KB,
 * Wind Burst I/II, Wind Charges) so the server-side bot receives 100% authentic Minecraft knockback!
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
        interceptMotionPacket(packet);
    }

    @Override
    public void send(Packet<?> packet, ChannelFutureListener listener) {
        interceptMotionPacket(packet);
    }

    private void interceptMotionPacket(Packet<?> packet) {
        if (!(this.player instanceof McGymBotPlayer bot)) return;
        if (packet instanceof ClientboundSetEntityMotionPacket p && p.getId() == bot.getId()) {
            // Vanilla Player.causeExtraKnockback sends this packet and then reverts ServerPlayer.deltaMovement;
            // queueing it here restores exact vanilla melee / sprint / arrow knockback!
            bot.queueServerVelocity(p.getMovement());
        } else if (packet instanceof ClientboundExplodePacket p) {
            // Vanilla ServerExplosion sends Wind Burst I/II & Wind Charge impulse exclusively via this packet!
            p.playerKnockback().ifPresent(bot::queueExplosionImpulse);
        }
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
