package io.mcgym.mod;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ironclad Singleplayer-only enforcement gate.
 * Guarantees MCGym bots can NEVER be spawned on multiplayer or dedicated servers,
 * and NEVER take over any human player.
 */
public final class SingleplayerGuard {
    private SingleplayerGuard() {}

    /**
     * Server-side check: ONLY allows an integrated singleplayer server (never dedicated, never published LAN guests).
     */
    public static boolean isAllowed(MinecraftServer server) {
        return server != null && !server.isDedicatedServer() && server.isSingleplayer();
    }

    /**
     * Server-side player check: requester must be the singleplayer host on an integrated singleplayer server.
     */
    public static boolean isAllowed(ServerPlayer requester) {
        if (requester == null) return false;
        MinecraftServer server = requester.level().getServer();
        if (!isAllowed(server)) return false;
        return server.isSingleplayerOwner(requester.nameAndId());
    }
}
