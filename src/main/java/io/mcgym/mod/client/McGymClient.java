package io.mcgym.mod.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.mcgym.mod.McGymMod;
import io.mcgym.mod.config.McGymConfig;
import io.mcgym.mod.net.McGymPayloads;
import io.mcgym.mod.policy.McGymKit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Client entrypoint: Registers rebindable Keybinds, sleek Control UI, Live HUD,
 * and strict Singleplayer-only enforcement. NEVER touches or automates `Minecraft.player`!
 */
public final class McGymClient implements ClientModInitializer {
    public static final KeyMapping.Category KEY_CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath(McGymMod.MOD_ID, "main"));

    public static KeyMapping KEY_OPEN_UI;
    public static KeyMapping KEY_QUICK_SPAWN;
    public static KeyMapping KEY_DESPAWN;
    public static KeyMapping KEY_TOGGLE_PAUSE;

    @Override
    public void onInitializeClient() {
        KEY_OPEN_UI = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.mcgym_bots.open_ui", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, KEY_CATEGORY
        ));
        KEY_QUICK_SPAWN = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.mcgym_bots.quick_spawn", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, KEY_CATEGORY
        ));
        KEY_DESPAWN = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.mcgym_bots.despawn", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, KEY_CATEGORY
        ));
        KEY_TOGGLE_PAUSE = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.mcgym_bots.toggle_pause", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, KEY_CATEGORY
        ));

        // Receive live bot status from Integrated Server for HUD
        ClientPlayNetworking.registerGlobalReceiver(McGymPayloads.BotHudStatePayload.TYPE, (payload, ctx) -> {
            ctx.client().execute(() -> {
                if (isClientInSingleplayer(ctx.client())) {
                    McGymHudOverlay.update(payload);
                } else {
                    McGymHudOverlay.clear();
                }
            });
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> McGymHudOverlay.clear());

        // Register Live HUD overlay
        HudElementRegistry.addLast(
            Identifier.fromNamespaceAndPath(McGymMod.MOD_ID, "bot_hud"),
            McGymHudOverlay::render
        );

        // Handle Keybinds cleanly on client tick (strictly blocked in Multiplayer!)
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            while (KEY_OPEN_UI.consumeClick()) {
                client.setScreen(new McGymControlScreen());
            }

            while (KEY_QUICK_SPAWN.consumeClick()) {
                if (!requireSingleplayer(client)) continue;
                sendSpawn(false);
            }

            while (KEY_DESPAWN.consumeClick()) {
                if (!requireSingleplayer(client)) continue;
                ClientPlayNetworking.send(new McGymPayloads.SimpleActionPayload(
                    McGymPayloads.SimpleActionPayload.ACTION_DESPAWN_ALL
                ));
            }

            while (KEY_TOGGLE_PAUSE.consumeClick()) {
                if (!requireSingleplayer(client)) continue;
                ClientPlayNetworking.send(new McGymPayloads.SimpleActionPayload(
                    McGymPayloads.SimpleActionPayload.ACTION_TOGGLE_PAUSE
                ));
            }
        });
    }

    /**
     * Strict client-side Singleplayer verification:
     * Requires an active local IntegratedServer AND zero external multiplayer server connection.
     */
    public static boolean isClientInSingleplayer(Minecraft client) {
        return client != null
            && client.hasSingleplayerServer()
            && client.getSingleplayerServer() != null
            && client.getCurrentServer() == null
            && client.isLocalServer();
    }

    private static boolean requireSingleplayer(Minecraft client) {
        if (isClientInSingleplayer(client)) return true;
        if (client.player != null) {
            client.player.displayClientMessage(
                Component.literal("MCGym Bots are Singleplayer-Only!").withStyle(ChatFormatting.RED),
                true
            );
        }
        return false;
    }

    public static void sendSpawn(boolean mirror) {
        Minecraft client = Minecraft.getInstance();
        if (!requireSingleplayer(client)) return;
        McGymConfig cfg = McGymMod.CONFIG;
        McGymKit kit = cfg.getKit();
        ClientPlayNetworking.send(new McGymPayloads.SpawnBotPayload(
            kit.id,
            cfg.getModelForKit(kit),
            cfg.botName,
            mirror,
            cfg.samplingTemperature(),
            cfg.autoEquipPlayerKit,
            cfg.autoRespawnBot,
            cfg.showcaseFastShield,
            cfg.botPassiveDummy,
            cfg.spawnDistance
        ));
    }
}
