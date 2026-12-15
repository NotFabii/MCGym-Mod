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
    public boolean hasClientLoaded() {
        // ServerPlayer.isInvulnerableTo() returns true for 60 ticks (3s) until clientLoaded is true!
        return true;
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
            // Vanilla Player.causeExtraKnockback sends this while bot.hurtMarked == true and then reverts
            // ServerPlayer.deltaMovement to oldVel; ServerEntity.sendChanges() later sets hurtMarked = false
            // and broadcasts oldVel. Filtering on bot.hurtMarked ensures we capture real KB and never overwrite
            // it with ServerEntity's stale reverted-velocity echo!
            if (bot.hurtMarked) {
                bot.queueServerVelocity(p.getMovement());
            }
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
