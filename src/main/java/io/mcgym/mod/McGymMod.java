package io.mcgym.mod;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.mcgym.mod.bot.BotManager;
import io.mcgym.mod.bot.KitLoadout;
import io.mcgym.mod.config.McGymConfig;
import io.mcgym.mod.net.McGymPayloads;
import io.mcgym.mod.policy.McGymKit;
import io.mcgym.mod.policy.ModelRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;

/**
 * Main entrypoint for MCGym Singleplayer Bots (Fabric 1.21.11).
 * All bot actions are strictly restricted to Integrated Singleplayer Servers.
 */
public final class McGymMod implements ModInitializer {
    public static final String MOD_ID = "mcgym_bots";
    public static Path CONFIG_FILE;
    public static McGymConfig CONFIG;
    public static ModelRegistry MODELS;

    @Override
    public void onInitialize() {
        Path cfgDir = FabricLoader.getInstance().getConfigDir();
        CONFIG_FILE = cfgDir.resolve("mcgym_bots.json");
        CONFIG = McGymConfig.load(CONFIG_FILE);
        MODELS = new ModelRegistry(cfgDir.resolve("mcgym").resolve("models"));
        MODELS.scan();

        // Register C2S & S2C Payloads
        PayloadTypeRegistry.playC2S().register(McGymPayloads.SpawnBotPayload.TYPE, McGymPayloads.SpawnBotPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(McGymPayloads.SimpleActionPayload.TYPE, McGymPayloads.SimpleActionPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(McGymPayloads.EquipKitPayload.TYPE, McGymPayloads.EquipKitPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(McGymPayloads.BotHudStatePayload.TYPE, McGymPayloads.BotHudStatePayload.CODEC);

        // C2S Packet Handlers (ALL strictly gated by SingleplayerGuard!)
        ServerPlayNetworking.registerGlobalReceiver(McGymPayloads.SpawnBotPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            ctx.server().execute(() -> {
                if (!SingleplayerGuard.isAllowed(player)) return;
                McGymKit kit = McGymKit.fromId(payload.kitId());
                if (payload.mirror()) {
                    BotManager.spawnMirror(
                        player, kit, payload.modelFile(), payload.temperature(),
                        payload.autoRespawn(), payload.showcaseFastShield()
                    );
                } else {
                    BotManager.spawnSingle(
                        player, kit, payload.modelFile(), payload.botName(),
                        payload.temperature(), payload.autoEquipPlayer(),
                        payload.autoRespawn(), payload.showcaseFastShield(), payload.passiveDummy(),
                        payload.spawnDistance()
                    );
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(McGymPayloads.SimpleActionPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            ctx.server().execute(() -> {
                if (!SingleplayerGuard.isAllowed(player)) return;
                switch (payload.action()) {
                    case McGymPayloads.SimpleActionPayload.ACTION_DESPAWN_ALL -> {
                        BotManager.despawnAll(ctx.server());
                        player.sendSystemMessage(Component.literal("[MCGym] Despawned all bots.").withStyle(ChatFormatting.GRAY));
                    }
                    case McGymPayloads.SimpleActionPayload.ACTION_TOGGLE_PAUSE -> BotManager.togglePause(player);
                    case McGymPayloads.SimpleActionPayload.ACTION_RELOAD_MODELS -> {
                        MODELS.clearCache();
                        player.sendSystemMessage(Component.literal(
                            "[MCGym] Reloaded " + MODELS.listAll().size() + " model(s)."
                        ).withStyle(ChatFormatting.AQUA));
                    }
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(McGymPayloads.EquipKitPayload.TYPE, (payload, ctx) -> {
            ServerPlayer player = ctx.player();
            ctx.server().execute(() -> {
                if (!SingleplayerGuard.isAllowed(player)) return;
                McGymKit kit = McGymKit.fromId(payload.kitId());
                if (payload.resetLayout()) {
                    KitLoadout.resetLayout(kit);
                    KitLoadout.equip(player, kit, false, false);
                    player.sendSystemMessage(Component.literal("[MCGym] Reset hotbar layout for " + kit.displayName + ".").withStyle(ChatFormatting.YELLOW));
                } else if (payload.saveLayout()) {
                    int n = KitLoadout.saveLayoutFromPlayer(player, kit);
                    player.sendSystemMessage(Component.literal("[MCGym] Saved your custom " + kit.displayName + " hotbar (" + n + " items)!").withStyle(ChatFormatting.GREEN));
                } else {
                    KitLoadout.equip(player, kit, false, true);
                    player.sendSystemMessage(Component.literal("[MCGym] Equipped " + kit.displayName + " kit.").withStyle(ChatFormatting.GREEN));
                }
            });
        });

        // Tick & Cleanup Hooks
        ServerTickEvents.END_SERVER_TICK.register(BotManager::onServerTick);
        ServerLifecycleEvents.SERVER_STOPPING.register(BotManager::despawnAll);

        // Singleplayer-only slash commands (/mcgym spawn|mirror|despawn|pause|kit)
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            if (environment.includeDedicated && !environment.includeIntegrated) return;
            dispatcher.register(Commands.literal("mcgym")
                .then(Commands.literal("spawn")
                    .executes(c -> cmdSpawn(c.getSource().getPlayerOrException(), CONFIG.getKit(), false))
                    .then(Commands.argument("kit", StringArgumentType.word())
                        .executes(c -> cmdSpawn(c.getSource().getPlayerOrException(), McGymKit.fromId(StringArgumentType.getString(c, "kit")), false))))
                .then(Commands.literal("mirror")
                    .executes(c -> cmdSpawn(c.getSource().getPlayerOrException(), CONFIG.getKit(), true))
                    .then(Commands.argument("kit", StringArgumentType.word())
                        .executes(c -> cmdSpawn(c.getSource().getPlayerOrException(), McGymKit.fromId(StringArgumentType.getString(c, "kit")), true))))
                .then(Commands.literal("despawn")
                    .executes(c -> {
                        ServerPlayer p = c.getSource().getPlayerOrException();
                        if (!SingleplayerGuard.isAllowed(p)) return 0;
                        BotManager.despawnAll(p.level().getServer());
                        p.sendSystemMessage(Component.literal("[MCGym] Despawned all bots.").withStyle(ChatFormatting.GRAY));
                        return 1;
                    }))
                .then(Commands.literal("pause")
                    .executes(c -> {
                        ServerPlayer p = c.getSource().getPlayerOrException();
                        if (!SingleplayerGuard.isAllowed(p)) return 0;
                        BotManager.togglePause(p);
                        return 1;
                    }))
                .then(Commands.literal("kit")
                    .then(Commands.argument("kit", StringArgumentType.word())
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            if (!SingleplayerGuard.isAllowed(p)) return 0;
                            McGymKit k = McGymKit.fromId(StringArgumentType.getString(c, "kit"));
                            KitLoadout.equip(p, k, false, true);
                            return 1;
                        })))
                .then(Commands.literal("savelayout")
                    .executes(c -> {
                        ServerPlayer p = c.getSource().getPlayerOrException();
                        if (!SingleplayerGuard.isAllowed(p)) return 0;
                        int n = KitLoadout.saveLayoutFromPlayer(p, CONFIG.getKit());
                        p.sendSystemMessage(Component.literal("[MCGym] Saved custom " + CONFIG.getKit().displayName + " layout (" + n + " items).").withStyle(ChatFormatting.GREEN));
                        return 1;
                    }))
                .then(Commands.literal("stats")
                    .executes(c -> {
                        ServerPlayer p = c.getSource().getPlayerOrException();
                        if (!SingleplayerGuard.isAllowed(p)) return 0;
                        BotManager.printStats(p);
                        return 1;
                    }))
                .then(Commands.literal("trace")
                    .executes(c -> {
                        ServerPlayer p = c.getSource().getPlayerOrException();
                        if (!SingleplayerGuard.isAllowed(p)) return 0;
                        BotManager.startTrace(p, 100);
                        return 1;
                    }))
            );
        });
    }

    private static int cmdSpawn(ServerPlayer p, McGymKit kit, boolean mirror) {
        if (!SingleplayerGuard.isAllowed(p)) {
            p.sendSystemMessage(Component.literal("[MCGym] Singleplayer only!").withStyle(ChatFormatting.RED));
            return 0;
        }
        String modelFile = CONFIG.getModelForKit(kit);
        if (mirror) {
            BotManager.spawnMirror(p, kit, modelFile, CONFIG.samplingTemperature(), CONFIG.autoRespawnBot, CONFIG.showcaseFastShield);
        } else {
            BotManager.spawnSingle(p, kit, modelFile, CONFIG.botName, CONFIG.samplingTemperature(), CONFIG.autoEquipPlayerKit, CONFIG.autoRespawnBot, CONFIG.showcaseFastShield, CONFIG.botPassiveDummy, CONFIG.spawnDistance);
        }
        return 1;
    }

    public static void saveConfig() {
        if (CONFIG != null && CONFIG_FILE != null) {
            CONFIG.save(CONFIG_FILE);
        }
    }
}
