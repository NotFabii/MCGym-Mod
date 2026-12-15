package io.mcgym.mod.client;

import io.mcgym.mod.McGymMod;
import io.mcgym.mod.net.McGymPayloads;
import io.mcgym.mod.policy.McGymKit;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Compact dark-glass live HUD showing active Singleplayer MCGym bot status.
 */
public final class McGymHudOverlay {
    private static McGymPayloads.BotHudStatePayload state =
        new McGymPayloads.BotHudStatePayload(0, false, "", "", "", 0.0f, 0.0f, "");

    private McGymHudOverlay() {}

    public static void update(McGymPayloads.BotHudStatePayload next) {
        state = next;
    }

    public static McGymPayloads.BotHudStatePayload getState() {
        return state;
    }

    public static void clear() {
        state = new McGymPayloads.BotHudStatePayload(0, false, "", "", "", 0.0f, 0.0f, "");
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        if (!McGymClient.isClientInSingleplayer(mc)) return;
        if (McGymMod.CONFIG == null || !McGymMod.CONFIG.showHud) return;
        if (state.activeCount() <= 0) return;

        Font font = mc.font;
        McGymKit kit = McGymKit.fromId(state.kitId());
        int w = 188;
        int h = 54;
        int x = g.guiWidth() - w - 10;
        int y = 10;

        // Dark translucent glass card
        g.fill(x, y, x + w, y + h, 0xCC0F172A);
        g.fill(x, y, x + 3, y + h, kit.accentColor);
        drawBorder(g, x, y, w, h, 0xAA334155);

        // Header: Bot Name + Active State Pill
        String title = state.activeCount() > 1
            ? state.botName() + " (+" + (state.activeCount() - 1) + ")"
            : state.botName();
        g.drawString(font, title, x + 8, y + 6, 0xFFF8FAFC, true);

        String badge = state.botState();
        int bw = font.width(badge) + 8;
        int badgeColor = state.paused() ? 0xDDF59E0B : (kit.accentColor & 0x00FFFFFF) | 0x44000000;
        int badgeText = state.paused() ? 0xFF0F172A : 0xFFE2E8F0;
        g.fill(x + w - bw - 6, y + 5, x + w - 6, y + 16, badgeColor);
        g.drawString(font, badge, x + w - bw - 2, y + 7, badgeText, false);

        // Subtitle: Kit + Model
        String sub = kit.displayName;
        if (font.width(sub) > w - 16) sub = font.plainSubstrByWidth(sub, w - 20) + "..";
        g.drawString(font, sub, x + 8, y + 18, 0xFF94A3B8, false);

        // Smooth HP bar
        int barX = x + 8;
        int barY = y + 30;
        int barW = w - 62;
        int barH = 7;
        float hpRatio = Math.max(0.0f, Math.min(1.0f, state.botHp() / 20.0f));
        g.fill(barX, barY, barX + barW, barY + barH, 0xFF1E293B);
        int hpColor = hpRatio > 0.5f ? 0xFF10B981 : (hpRatio > 0.25f ? 0xFFF59E0B : 0xFFF43F5E);
        g.fill(barX, barY, barX + Math.round(barW * hpRatio), barY + barH, hpColor);

        String hpTxt = state.botAbsorption() > 0.1f
            ? String.format("%.1f+%.0f", state.botHp(), state.botAbsorption())
            : String.format("%.1f HP", state.botHp());
        g.drawString(font, hpTxt, barX + barW + 5, barY - 1, 0xFFE2E8F0, false);

        // Subtle keybind footer
        String hint = "[" + McGymClient.KEY_OPEN_UI.getTranslatedKeyMessage().getString() + "] Menu  ["
            + McGymClient.KEY_TOGGLE_PAUSE.getTranslatedKeyMessage().getString() + "] Pause  ["
            + McGymClient.KEY_DESPAWN.getTranslatedKeyMessage().getString() + "] Clear";
        g.drawString(font, hint, x + 8, y + 42, 0xFF64748B, false);
    }

    public static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }
}
