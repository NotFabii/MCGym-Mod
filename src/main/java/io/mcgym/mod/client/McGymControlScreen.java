package io.mcgym.mod.client;

import io.mcgym.mod.McGymMod;
import io.mcgym.mod.config.McGymConfig;
import io.mcgym.mod.net.McGymPayloads;
import io.mcgym.mod.policy.McGymKit;
import io.mcgym.mod.policy.McGymPolicy;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Modern Dark-Glass Singleplayer Bot Control Screen for MCGym.
 * Enforces strict visual & functional lockout whenever the player is on a Multiplayer server.
 */
public final class McGymControlScreen extends Screen {
    private static final int PANEL_W = 472;
    private static final int PANEL_H_SP = 356;
    private static final int PANEL_H_MP = 384;

    private record ClickRegion(int x, int y, int w, int h, boolean enabled, Runnable onClick) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private final List<ClickRegion> regions = new ArrayList<>();
    private List<McGymPolicy.Header> kitModels = List.of();
    private int panelX;
    private int panelY;
    private int panelH = PANEL_H_SP;
    private String statusToast = "";
    private long statusToastUntil = 0L;

    public McGymControlScreen() {
        super(Component.literal("MCGym Singleplayer Bots"));
    }

    @Override
    protected void init() {
        boolean spAllowed = McGymClient.isClientInSingleplayer(Minecraft.getInstance());
        this.panelH = spAllowed ? PANEL_H_SP : PANEL_H_MP;
        this.panelX = (this.width - PANEL_W) / 2;
        this.panelY = Math.max(8, (this.height - this.panelH) / 2);
        refreshModels();
    }

    private void refreshModels() {
        McGymMod.MODELS.scan();
        McGymKit kit = McGymMod.CONFIG.getKit();
        kitModels = McGymMod.MODELS.listForKit(kit);
    }

    private void toast(String msg) {
        statusToast = msg;
        statusToastUntil = System.currentTimeMillis() + 3000L;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Subtle dark vignette backdrop (keeps live 3D world visible behind the glass panel)
        g.fill(0, 0, this.width, this.height, 0x88020617);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        regions.clear();

        Minecraft mc = Minecraft.getInstance();
        boolean spAllowed = McGymClient.isClientInSingleplayer(mc);
        McGymConfig cfg = McGymMod.CONFIG;
        McGymKit selKit = cfg.getKit();

        int px = panelX;
        int py = panelY;
        int ph = this.panelH;

        // Main dark-slate glass card + glowing top accent line
        g.fill(px, py, px + PANEL_W, py + ph, 0xEE0B1120);
        g.fill(px, py, px + PANEL_W, py + 2, selKit.accentColor);
        McGymHudOverlay.drawBorder(g, px, py, PANEL_W, ph, 0xFF1E293B);

        // Header bar
        g.fill(px + 1, py + 2, px + PANEL_W - 1, py + 34, 0xFF0F172A);
        g.fill(px + 1, py + 34, px + PANEL_W - 1, py + 35, 0xFF1E293B);
        g.drawString(font, "MCGym", px + 14, py + 13, selKit.accentColor, true);
        g.drawString(font, "Singleplayer Bots", px + 14 + font.width("MCGym ") + 1, py + 13, 0xFFF8FAFC, true);

        // Singleplayer vs Multiplayer Security Status Pill
        String pillTxt = spAllowed ? "● SINGLEPLAYER READY" : "🔒 MULTIPLAYER LOCKED";
        int pillBg = spAllowed ? 0x3310B981 : 0x55F43F5E;
        int pillFg = spAllowed ? 0xFF34D399 : 0xFFFB7185;
        int pillW = font.width(pillTxt) + 14;
        int pillX = px + PANEL_W - pillW - 12;
        g.fill(pillX, py + 10, pillX + pillW, py + 25, pillBg);
        McGymHudOverlay.drawBorder(g, pillX, py + 10, pillW, 15, pillFg & 0x66FFFFFF | 0x44000000);
        g.drawString(font, pillTxt, pillX + 7, py + 14, pillFg, false);

        // Multiplayer lockout banner if not in singleplayer
        int contentTop = py + 44;
        if (!spAllowed) {
            int bx = px + 14;
            int bw = PANEL_W - 28;
            g.fill(bx, contentTop, bx + bw, contentTop + 22, 0x55BE123C);
            McGymHudOverlay.drawBorder(g, bx, contentTop, bw, 22, 0xFFF43F5E);
            g.drawCenteredString(font, "Multiplayer detected — Bot spawning is permanently disabled here.", px + PANEL_W / 2, contentTop + 7, 0xFFFFE4E6);
            contentTop += 28;
        }

        // ==================== LEFT COLUMN: KIT & MODEL SELECTOR ====================
        int leftX = px + 14;
        int leftW = 204;
        int curY = contentTop;
        g.drawString(font, "PVP KIT", leftX, curY, 0xFF64748B, false);
        curY += 12;

        for (McGymKit kit : McGymKit.values()) {
            boolean selected = (kit == selKit);
            int cardH = 26;
            boolean hov = mouseX >= leftX && mouseX <= leftX + leftW && mouseY >= curY && mouseY <= curY + cardH;
            int bg = selected ? 0xFF1E293B : (hov ? 0xFF172033 : 0xFF111827);
            g.fill(leftX, curY, leftX + leftW, curY + cardH, bg);
            g.fill(leftX, curY, leftX + (selected ? 4 : 2), curY + cardH, kit.accentColor);
            McGymHudOverlay.drawBorder(g, leftX, curY, leftW, cardH, selected ? kit.accentColor : 0xFF1E293B);

            g.drawString(font, kit.displayName, leftX + 10, curY + 5, selected ? 0xFFF8FAFC : 0xFFCBD5E1, selected);
            int count = McGymMod.MODELS.listForKit(kit).size();
            String sub = count > 0 ? count + " model" + (count > 1 ? "s" : "") + " ready" : "no .mcgym found";
            g.drawString(font, sub, leftX + 10, curY + 16, count > 0 ? 0xFF64748B : 0xFFF59E0B, false);

            regions.add(new ClickRegion(leftX, curY, leftW, cardH, true, () -> {
                cfg.setKit(kit);
                McGymMod.saveConfig();
                refreshModels();
            }));
            curY += cardH + 4;
        }

        // Model selector box below kits
        curY += 3;
        g.drawString(font, "NEURAL MODEL (.mcgym)", leftX, curY, 0xFF64748B, false);
        curY += 11;

        String chosenFile = cfg.getModelForKit(selKit);
        McGymPolicy.Header activeHeader = findMatchingHeader(chosenFile);
        int modBoxH = 24;
        boolean modHov = mouseX >= leftX && mouseX <= leftX + leftW && mouseY >= curY && mouseY <= curY + modBoxH;
        g.fill(leftX, curY, leftX + leftW, curY + modBoxH, modHov ? 0xFF1E293B : 0xFF111827);
        McGymHudOverlay.drawBorder(g, leftX, curY, leftW, modBoxH, 0xFF334155);

        String modName = activeHeader != null
            ? activeHeader.path().getFileName().toString()
            : "(none in config/mcgym/models)";
        if (font.width(modName) > leftW - 18) modName = font.plainSubstrByWidth(modName, leftW - 24) + "..";
        g.drawString(font, modName, leftX + 7, curY + 4, activeHeader != null ? 0xFF38BDF8 : 0xFFF59E0B, false);
        String meta = activeHeader != null
            ? activeHeader.width() + "x" + activeHeader.nBlocks() + " " + activeHeader.dtypeLabel() + "  (click to cycle)"
            : "Click Open Folder to add .mcgym";
        g.drawString(font, meta, leftX + 7, curY + 14, 0xFF64748B, false);

        regions.add(new ClickRegion(leftX, curY, leftW, modBoxH, !kitModels.isEmpty(), () -> {
            if (kitModels.isEmpty()) return;
            int idx = 0;
            for (int i = 0; i < kitModels.size(); i++) {
                if (kitModels.get(i).path().getFileName().toString().equalsIgnoreCase(chosenFile)) {
                    idx = (i + 1) % kitModels.size();
                    break;
                }
            }
            String nextFile = kitModels.get(idx).path().getFileName().toString();
            cfg.setModelForKit(selKit, nextFile);
            McGymMod.saveConfig();
            toast("Selected " + nextFile);
        }));
        curY += modBoxH + 5;

        // Compact utility buttons: Reload | Open Models Folder
        int halfL = (leftW - 4) / 2;
        drawActionButton(g, leftX, curY, halfL, 20, "↻ Reload", 0xFF1E293B, 0xFF334155, 0xFFE2E8F0, true, mouseX, mouseY, () -> {
            McGymMod.MODELS.clearCache();
            refreshModels();
            if (spAllowed && mc.getConnection() != null) {
                ClientPlayNetworking.send(new McGymPayloads.SimpleActionPayload(McGymPayloads.SimpleActionPayload.ACTION_RELOAD_MODELS));
            }
            toast("Reloaded " + McGymMod.MODELS.listAll().size() + " model(s)");
        });
        drawActionButton(g, leftX + halfL + 4, curY, halfL, 20, "Open Folder", 0xFF1E293B, 0xFF334155, 0xFFE2E8F0, true, mouseX, mouseY, () -> {
            openModelsFolder(McGymMod.MODELS.getModelsDir());
            toast("Opened config/mcgym/models");
        });

        // ==================== RIGHT COLUMN: SETTINGS & ACTIONS ====================
        int rightX = leftX + leftW + 14;
        int rightW = PANEL_W - (rightX - px) - 14;
        int ry = contentTop;
        g.drawString(font, "BOT SETTINGS", rightX, ry, 0xFF64748B, false);
        ry += 12;

        ry = drawToggleRow(g, rightX, ry, rightW, "Policy Sampling", cfg.deterministic ? "ARGMAX" : "NATURAL", !cfg.deterministic, mouseX, mouseY, () -> {
            cfg.deterministic = !cfg.deterministic;
            McGymMod.saveConfig();
        });
        ry = drawToggleRow(g, rightX, ry, rightW, "Auto-Equip My Kit", cfg.autoEquipPlayerKit ? "ON" : "OFF", cfg.autoEquipPlayerKit, mouseX, mouseY, () -> {
            cfg.autoEquipPlayerKit = !cfg.autoEquipPlayerKit;
            McGymMod.saveConfig();
        });
        ry = drawToggleRow(g, rightX, ry, rightW, "Auto-Respawn Bot", cfg.autoRespawnBot ? "ON" : "OFF", cfg.autoRespawnBot, mouseX, mouseY, () -> {
            cfg.autoRespawnBot = !cfg.autoRespawnBot;
            McGymMod.saveConfig();
        });
        ry = drawToggleRow(g, rightX, ry, rightW, "0.5s Showcase Shield", cfg.showcaseFastShield ? "ON" : "OFF", cfg.showcaseFastShield, mouseX, mouseY, () -> {
            cfg.showcaseFastShield = !cfg.showcaseFastShield;
            McGymMod.saveConfig();
        });
        ry = drawToggleRow(g, rightX, ry, rightW, "Static Shield Dummy", cfg.botPassiveDummy ? "ON" : "OFF", cfg.botPassiveDummy, mouseX, mouseY, () -> {
            cfg.botPassiveDummy = !cfg.botPassiveDummy;
            McGymMod.saveConfig();
        });
        ry = drawToggleRow(g, rightX, ry, rightW, "Live Bot HUD", cfg.showHud ? "ON" : "OFF", cfg.showHud, mouseX, mouseY, () -> {
            cfg.showHud = !cfg.showHud;
            McGymMod.saveConfig();
        });
        ry = drawToggleRow(g, rightX, ry, rightW, "Spawn Distance", cfg.spawnDistance + "m", true, mouseX, mouseY, () -> {
            int[] dists = {12, 20, 28, 36};
            int next = dists[0];
            for (int i = 0; i < dists.length; i++) {
                if (dists[i] == cfg.spawnDistance) {
                    next = dists[(i + 1) % dists.length];
                    break;
                }
            }
            cfg.spawnDistance = next;
            McGymMod.saveConfig();
        });

        ry += 5;
        g.drawString(font, "SINGLEPLAYER ACTIONS", rightX, ry, 0xFF64748B, false);
        ry += 11;

        // Pre-Fight Kit Prep Row: Equip Kit | Save My Hotbar Layout
        int halfR = (rightW - 4) / 2;
        boolean hasCustom = cfg.customHotbars.containsKey(selKit.id);
        drawActionButton(g, rightX, ry, halfR, 20, "Equip Kit", 0xFF1E293B, 0xFF475569, 0xFFE2E8F0, spAllowed, mouseX, mouseY, () -> {
            ClientPlayNetworking.send(new McGymPayloads.EquipKitPayload(selKit.id, false, false));
            toast(hasCustom ? "Equipped (your saved layout)" : "Equipped " + selKit.displayName);
        });
        drawActionButton(g, rightX + halfR + 4, ry, halfR, 20, hasCustom ? "✓ Save Layout" : "Save Layout",
            hasCustom ? 0xFF065F46 : 0xFF1E293B, hasCustom ? 0xFF10B981 : 0xFF475569, 0xFFE2E8F0, spAllowed, mouseX, mouseY, () -> {
            ClientPlayNetworking.send(new McGymPayloads.EquipKitPayload(selKit.id, true, false));
            toast("Saved your " + selKit.displayName + " hotbar!");
        });
        ry += 24;

        // Big Primary Button: Spawn Bot vs Me
        String spawnLabel = cfg.botPassiveDummy ? "▶ Spawn Static Shield Dummy" : "▶ Spawn Bot (1v1 vs Me)";
        drawActionButton(g, rightX, ry, rightW, 23, spawnLabel, 0xFF059669, 0xFF10B981, 0xFFFFFFFF, spAllowed, mouseX, mouseY, () -> {
            McGymClient.sendSpawn(false);
            this.onClose();
        });
        ry += 27;

        // Secondary Primary Button: Spawn 1v1 Mirror (or Showcase Bot vs Dummy!)
        String mirrorLabel = (selKit == McGymKit.STUN_SHOWCASE)
            ? "⚡ Spawn Showcase vs Shield Dummy"
            : "⚔ Spawn 1v1 Mirror (2 Bots)";
        drawActionButton(g, rightX, ry, rightW, 21, mirrorLabel, 0xFF0284C7, 0xFF38BDF8, 0xFFFFFFFF, spAllowed, mouseX, mouseY, () -> {
            McGymClient.sendSpawn(true);
            this.onClose();
        });
        ry += 25;

        // Half-width pair: Freeze/Resume | Despawn All
        boolean isPaused = McGymHudOverlay.getState().paused();
        drawActionButton(g, rightX, ry, halfR, 20, isPaused ? "▶ Resume" : "⏸ Pause", 0xFFB45309, 0xFFF59E0B, 0xFFFFFFFF, spAllowed, mouseX, mouseY, () -> {
            ClientPlayNetworking.send(new McGymPayloads.SimpleActionPayload(McGymPayloads.SimpleActionPayload.ACTION_TOGGLE_PAUSE));
        });
        drawActionButton(g, rightX + halfR + 4, ry, halfR, 20, "✕ Despawn All", 0xFFBE123C, 0xFFF43F5E, 0xFFFFFFFF, spAllowed, mouseX, mouseY, () -> {
            ClientPlayNetworking.send(new McGymPayloads.SimpleActionPayload(McGymPayloads.SimpleActionPayload.ACTION_DESPAWN_ALL));
            toast("Despawned all bots");
        });

        // Footer bar: Keybind hints + Toast
        int fy = py + ph - 18;
        g.fill(px + 1, fy - 2, px + PANEL_W - 1, py + ph - 1, 0xFF0F172A);
        g.fill(px + 1, fy - 3, px + PANEL_W - 1, fy - 2, 0xFF1E293B);
        if (System.currentTimeMillis() < statusToastUntil && !statusToast.isEmpty()) {
            g.drawCenteredString(font, statusToast, px + PANEL_W / 2, fy + 3, 0xFF34D399);
        } else {
            String footer = "[" + McGymClient.KEY_OPEN_UI.getTranslatedKeyMessage().getString() + "] Menu  •  ["
                + McGymClient.KEY_QUICK_SPAWN.getTranslatedKeyMessage().getString() + "] Spawn  •  ["
                + McGymClient.KEY_DESPAWN.getTranslatedKeyMessage().getString() + "] Clear  •  ["
                + McGymClient.KEY_TOGGLE_PAUSE.getTranslatedKeyMessage().getString() + "] Pause  •  No Player Takeover";
            g.drawCenteredString(font, footer, px + PANEL_W / 2, fy + 3, 0xFF64748B);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private int drawToggleRow(
        GuiGraphics g, int x, int y, int w,
        String label, String pillText, boolean active,
        int mx, int my, Runnable onToggle
    ) {
        int h = 19;
        boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF172033 : 0xFF111827);
        McGymHudOverlay.drawBorder(g, x, y, w, h, 0xFF1E293B);
        g.drawString(font, label, x + 7, y + 6, 0xFFE2E8F0, false);

        int pw = Math.max(36, font.width(pillText) + 10);
        int px = x + w - pw - 4;
        g.fill(px, y + 3, px + pw, y + h - 3, active ? 0x4410B981 : 0xFF1E293B);
        McGymHudOverlay.drawBorder(g, px, y + 3, pw, h - 6, active ? 0xFF10B981 : 0xFF334155);
        g.drawCenteredString(font, pillText, px + pw / 2, y + 6, active ? 0xFF34D399 : 0xFF94A3B8);

        regions.add(new ClickRegion(x, y, w, h, true, onToggle));
        return y + h + 3;
    }

    private void drawActionButton(
        GuiGraphics g, int x, int y, int w, int h,
        String text, int bg, int border, int fg, boolean enabled,
        int mx, int my, Runnable onClick
    ) {
        boolean hov = enabled && mx >= x && mx <= x + w && my >= y && my <= y + h;
        int effBg = !enabled ? 0xFF1E293B : (hov ? brighten(bg) : bg);
        int effBorder = !enabled ? 0xFF334155 : border;
        int effFg = !enabled ? 0xFF64748B : fg;

        g.fill(x, y, x + w, y + h, effBg);
        McGymHudOverlay.drawBorder(g, x, y, w, h, effBorder);
        g.drawCenteredString(font, text, x + w / 2, y + (h - 8) / 2, effFg);

        regions.add(new ClickRegion(x, y, w, h, enabled, onClick));
    }

    private McGymPolicy.Header findMatchingHeader(String preferredFile) {
        if (kitModels.isEmpty()) return null;
        for (McGymPolicy.Header h : kitModels) {
            if (h.path().getFileName().toString().equalsIgnoreCase(preferredFile)) return h;
        }
        return kitModels.get(0);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (ClickRegion r : regions) {
                if (r.contains(event.x(), event.y())) {
                    if (r.enabled()) {
                        r.onClick().run();
                    } else {
                        toast("Disabled in Multiplayer — Singleplayer only!");
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || McGymClient.KEY_OPEN_UI.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private static int brighten(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, ((argb >>> 16) & 0xFF) + 22);
        int gr = Math.min(255, ((argb >>> 8) & 0xFF) + 22);
        int b = Math.min(255, (argb & 0xFF) + 22);
        return (a << 24) | (r << 16) | (gr << 8) | b;
    }

    private static void openModelsFolder(Path dir) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                new ProcessBuilder("explorer.exe", dir.toAbsolutePath().toString()).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", dir.toAbsolutePath().toString()).start();
            } else {
                new ProcessBuilder("xdg-open", dir.toAbsolutePath().toString()).start();
            }
        } catch (Exception ignored) {
        }
    }
}
