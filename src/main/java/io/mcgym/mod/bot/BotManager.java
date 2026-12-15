package io.mcgym.mod.bot;

import com.mojang.authlib.GameProfile;
import io.mcgym.mod.McGymMod;
import io.mcgym.mod.SingleplayerGuard;
import io.mcgym.mod.net.McGymPayloads;
import io.mcgym.mod.policy.McGymKit;
import io.mcgym.mod.policy.McGymPolicy;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Integrated-server manager for Singleplayer-only MCGym PvP bots.
 */
public final class BotManager {
    private static final List<McGymBotPlayer> ACTIVE_BOTS = new ArrayList<>();
    private static boolean globalPaused = false;
    private static boolean autoRespawn = true;
    private static int respawnDelayTicks = 0;
    private static Runnable pendingRespawn = null;
    private static int hudSyncCounter = 0;

    private BotManager() {}

    public static void spawnSingle(
        ServerPlayer host,
        McGymKit kit,
        String preferredModel,
        String botName,
        float temperature,
        boolean autoEquipPlayer,
        boolean autoRespawnEnabled,
        boolean showcaseFastShield,
        boolean passiveDummy,
        int spawnDistance
    ) {
        if (!SingleplayerGuard.isAllowed(host)) {
            host.sendSystemMessage(Component.literal("[MCGym] Blocked: Bots can only be spawned in Singleplayer!").withStyle(ChatFormatting.RED));
            return;
        }
        MinecraftServer server = host.level().getServer();
        despawnAll(server);
        autoRespawn = autoRespawnEnabled;
        pendingRespawn = null;
        respawnDelayTicks = 0;

        McGymPolicy policy = passiveDummy ? null : McGymMod.MODELS.loadForKit(kit, preferredModel);
        if (!passiveDummy && policy == null) {
            host.sendSystemMessage(Component.literal(
                "[MCGym] No .mcgym model found for " + kit.displayName + "! Place .mcgym files in config/mcgym/models/."
            ).withStyle(ChatFormatting.RED));
            return;
        }

        if (autoEquipPlayer) {
            KitLoadout.equip(host, kit, false, true);
        }

        Vec3 look = host.getLookAngle();
        double horizLen = Math.hypot(look.x, look.z);
        double dirX = horizLen > 1e-4 ? look.x / horizLen : 0.0;
        double dirZ = horizLen > 1e-4 ? look.z / horizLen : 1.0;
        double spawnDist = Math.max(6.0, Math.min(60.0, spawnDistance));
        double sx = host.getX() + dirX * spawnDist;
        double sz = host.getZ() + dirZ * spawnDist;
        double sy = findSafeGroundY((ServerLevel) host.level(), sx, host.getY(), sz);
        Vec3 spawnPos = new Vec3(sx, sy, sz);
        Vec3 arenaOrigin = passiveDummy ? spawnPos : host.position().add(spawnPos).scale(0.5);

        String cleanName = sanitizeName(botName, "MCGym_Bot");
        String label = passiveDummy ? "Static Shield Dummy" : policy.header.path().getFileName().toString();

        McGymBotPlayer bot = createAndPlaceBot(
            server, (ServerLevel) host.level(), cleanName, spawnPos, host.position(),
            kit, policy, label, temperature, passiveDummy, showcaseFastShield, arenaOrigin,
            () -> host
        );
        KitLoadout.equip(bot, kit, passiveDummy, false);
        ACTIVE_BOTS.add(bot);
        globalPaused = false;

        pendingRespawn = () -> spawnSingle(
            host, kit, preferredModel, botName, temperature, autoEquipPlayer,
            autoRespawnEnabled, showcaseFastShield, passiveDummy, spawnDistance
        );

        host.sendSystemMessage(Component.literal(
            "[MCGym] Spawned " + cleanName + " (" + kit.displayName + " • " + (int) spawnDist + "m away)"
        ).withStyle(ChatFormatting.AQUA));
        syncHud(server, host);
    }

    public static void spawnMirror(
        ServerPlayer host,
        McGymKit kit,
        String preferredModel,
        float temperature,
        boolean autoRespawnEnabled,
        boolean showcaseFastShield
    ) {
        if (!SingleplayerGuard.isAllowed(host)) {
            host.sendSystemMessage(Component.literal("[MCGym] Blocked: Bots can only be spawned in Singleplayer!").withStyle(ChatFormatting.RED));
            return;
        }
        MinecraftServer server = host.level().getServer();
        despawnAll(server);
        autoRespawn = autoRespawnEnabled;
        pendingRespawn = null;
        respawnDelayTicks = 0;

        McGymPolicy policy = McGymMod.MODELS.loadForKit(kit, preferredModel);
        if (policy == null) {
            host.sendSystemMessage(Component.literal(
                "[MCGym] No .mcgym model found for " + kit.displayName + "!"
            ).withStyle(ChatFormatting.RED));
            return;
        }
        // Load a second independent policy instance for Bot 2 (separate scratch buffers!)
        McGymPolicy policy2;
        try {
            policy2 = McGymPolicy.load(policy.header.path());
        } catch (Exception e) {
            policy2 = policy;
        }

        Vec3 look = host.getLookAngle();
        double h = Math.hypot(look.x, look.z);
        double fx = h > 1e-4 ? look.x / h : 0.0;
        double fz = h > 1e-4 ? look.z / h : 1.0;
        double rx = -fz, rz = fx;

        ServerLevel level = (ServerLevel) host.level();
        double halfSep = (kit == McGymKit.MACE || kit == McGymKit.STUN_SHOWCASE) ? 6.0 : 4.0;
        double cx = host.getX() + fx * 10.0;
        double cz = host.getZ() + fz * 10.0;
        double ax = cx + rx * halfSep, az = cz + rz * halfSep;
        double bx = cx - rx * halfSep, bz = cz - rz * halfSep;
        double ay = findSafeGroundY(level, ax, host.getY(), az);
        double by = findSafeGroundY(level, bx, host.getY(), bz);
        Vec3 posA = new Vec3(ax, ay, az);
        Vec3 posB = new Vec3(bx, by, bz);
        Vec3 center = new Vec3(cx, Math.min(ay, by), cz);

        boolean secondIsDummy = (kit == McGymKit.STUN_SHOWCASE);
        String labelA = policy.header.path().getFileName().toString();
        String labelB = secondIsDummy ? "Shield Dummy (0.5s)" : labelA;

        final McGymBotPlayer[] ref = new McGymBotPlayer[2];
        ref[0] = createAndPlaceBot(
            server, (ServerLevel) host.level(), "MCGym_Blue", posA, posB,
            kit, policy, labelA, temperature, false, showcaseFastShield, secondIsDummy ? posB : center,
            () -> ref[1]
        );
        ref[1] = createAndPlaceBot(
            server, (ServerLevel) host.level(), secondIsDummy ? "Shield_Dummy" : "MCGym_Red", posB, posA,
            kit, secondIsDummy ? null : policy2, labelB, temperature, secondIsDummy, showcaseFastShield, secondIsDummy ? posB : center,
            () -> ref[0]
        );
        KitLoadout.equip(ref[0], kit, false);
        KitLoadout.equip(ref[1], kit, secondIsDummy);
        ACTIVE_BOTS.add(ref[0]);
        ACTIVE_BOTS.add(ref[1]);
        globalPaused = false;

        pendingRespawn = () -> spawnMirror(host, kit, preferredModel, temperature, autoRespawnEnabled, showcaseFastShield);

        host.sendSystemMessage(Component.literal(
            "[MCGym] Spawned 1v1 Mirror (" + kit.displayName + " • " + labelA + ")"
        ).withStyle(ChatFormatting.GREEN));
        syncHud(server, host);
    }

    private static McGymBotPlayer createAndPlaceBot(
        MinecraftServer server,
        ServerLevel level,
        String name,
        Vec3 pos,
        Vec3 lookAt,
        McGymKit kit,
        McGymPolicy policy,
        String modelLabel,
        float temperature,
        boolean passiveDummy,
        boolean showcaseFastShield,
        Vec3 arenaOrigin,
        Supplier<Player> targetSupplier
    ) {
        UUID uuid = UUID.nameUUIDFromBytes(("MCGymBot:" + name + ":" + System.nanoTime()).getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(uuid, name);
        McGymBotConnection conn = new McGymBotConnection();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);

        McGymBotPlayer bot = new McGymBotPlayer(
            server, level, profile, kit, policy, modelLabel,
            temperature, passiveDummy, showcaseFastShield, arenaOrigin, targetSupplier
        );
        bot.attachConnection(conn);

        double dx = lookAt.x - pos.x;
        double dz = lookAt.z - pos.z;
        float yaw = McGymObsBuilder.wrapDegrees((float) (Math.atan2(-dx, dz) * (180.0 / Math.PI)));
        bot.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);

        server.getPlayerList().placeNewPlayer(conn, bot, cookie);
        // Replace vanilla listener with lightweight no-keepalive McGymBotNetHandler
        bot.connection = new McGymBotNetHandler(server, conn, bot, cookie);
        bot.setGameMode(GameType.SURVIVAL);
        bot.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
        bot.setYHeadRot(yaw);
        return bot;
    }

    public static void onBotDied(McGymBotPlayer deadBot) {
        if (deadBot.isPassiveDummy()) return;
        if (autoRespawn && pendingRespawn != null && respawnDelayTicks <= 0) {
            respawnDelayTicks = 30; // 1.5s clean pause before auto-respawn
        }
    }

    public static void togglePause(ServerPlayer host) {
        if (!SingleplayerGuard.isAllowed(host)) return;
        globalPaused = !globalPaused;
        for (McGymBotPlayer b : ACTIVE_BOTS) {
            b.setPaused(globalPaused);
        }
        host.sendSystemMessage(Component.literal(
            globalPaused ? "[MCGym] Bots PAUSED" : "[MCGym] Bots RESUMED"
        ).withStyle(globalPaused ? ChatFormatting.YELLOW : ChatFormatting.GREEN));
        syncHud(host.level().getServer(), host);
    }

    public static void startTrace(ServerPlayer host, int ticks) {
        if (!SingleplayerGuard.isAllowed(host)) return;
        for (McGymBotPlayer b : ACTIVE_BOTS) {
            if (!b.isPassiveDummy()) b.startTrace(ticks);
        }
        host.sendSystemMessage(Component.literal("[MCGym] Tracing bot ticks to latest.log for " + (ticks / 20.0) + "s.").withStyle(ChatFormatting.YELLOW));
    }

    public static void printStats(ServerPlayer host) {
        if (!SingleplayerGuard.isAllowed(host)) return;
        if (ACTIVE_BOTS.isEmpty()) {
            host.sendSystemMessage(Component.literal("[MCGym] No active bots.").withStyle(ChatFormatting.GRAY));
            return;
        }
        for (McGymBotPlayer b : ACTIVE_BOTS) {
            String line = "[MCGym Stats] " + b.formatStats();
            System.out.println(line);
            host.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.AQUA));
        }
    }

    public static void despawnAll(MinecraftServer server) {
        pendingRespawn = null;
        respawnDelayTicks = 0;
        if (server != null) {
            for (McGymBotPlayer bot : new ArrayList<>(ACTIVE_BOTS)) {
                try {
                    System.out.println("[MCGym Stats] " + bot.formatStats());
                    server.getPlayerList().remove(bot);
                    if (bot.getBotConnection() != null) {
                        bot.getBotConnection().closeEmbedded();
                    }
                } catch (Exception ignored) {
                }
            }
        }
        ACTIVE_BOTS.clear();
        if (server != null && SingleplayerGuard.isAllowed(server)) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!(p instanceof McGymBotPlayer)) {
                    syncHud(server, p);
                }
            }
        }
    }

    public static void onServerTick(MinecraftServer server) {
        if (!SingleplayerGuard.isAllowed(server)) {
            if (!ACTIVE_BOTS.isEmpty()) despawnAll(server);
            return;
        }
        if (respawnDelayTicks > 0) {
            respawnDelayTicks--;
            if (respawnDelayTicks == 0 && pendingRespawn != null) {
                Runnable r = pendingRespawn;
                r.run();
            }
        }
        hudSyncCounter++;
        if (hudSyncCounter >= 4) { // 5 Hz smooth HUD sync
            hudSyncCounter = 0;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!(p instanceof McGymBotPlayer)) {
                    syncHud(server, p);
                }
            }
        }
    }

    public static void syncHud(MinecraftServer server, ServerPlayer host) {
        if (!SingleplayerGuard.isAllowed(server)) return;
        if (ACTIVE_BOTS.isEmpty()) {
            ServerPlayNetworking.send(host, new McGymPayloads.BotHudStatePayload(0, false, "", "", "", 0, 0, ""));
            return;
        }
        McGymBotPlayer primary = ACTIVE_BOTS.get(0);
        ServerPlayNetworking.send(host, new McGymPayloads.BotHudStatePayload(
            ACTIVE_BOTS.size(),
            globalPaused,
            primary.kit.id,
            primary.getGameProfile().name(),
            primary.modelLabel,
            primary.getHealth(),
            primary.getAbsorptionAmount(),
            primary.getHudStateLabel()
        ));
    }

    private static double findSafeGroundY(ServerLevel level, double x, double refY, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int baseY = (int) Math.floor(refY);
        for (int dy = 0; dy <= 8; dy++) {
            for (int sign : (dy == 0 ? new int[]{0} : new int[]{1, -1})) {
                int y = baseY + dy * sign;
                var feet = new net.minecraft.core.BlockPos(bx, y, bz);
                var head = feet.above();
                var floor = feet.below();
                if (!level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()
                    && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                    && level.getBlockState(head).getCollisionShape(level, head).isEmpty()) {
                    return y;
                }
            }
        }
        return refY;
    }

    private static String sanitizeName(String raw, String fallback) {
        if (raw == null) return fallback;
        String clean = raw.replaceAll("[^A-Za-z0-9_]", "");
        if (clean.isEmpty()) return fallback;
        return clean.length() > 16 ? clean.substring(0, 16) : clean;
    }
}
