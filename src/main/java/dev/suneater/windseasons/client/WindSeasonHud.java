package dev.suneater.windseasons.client;

import dev.suneater.windseasons.compat.XaeroCompatBridge;
import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.season.Season;
import dev.suneater.windseasons.wind.WindSimulation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/**
 * Compact minimal HUD widget showing current season, day progress, and live wind compass/intensity.
 */
public final class WindSeasonHud {
	private WindSeasonHud() {}

	public static void render(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
		WindSeasonsConfig cfg = WindSeasonsConfig.get();
		if (!cfg.enableHud || !ClientWindSeasonState.isActive()) {
			return;
		}
		if (cfg.autoHideHudWithXaero && XaeroCompatBridge.isXaeroMinimapActive()) {
			return;
		}
		if (mc.player == null || mc.level == null || !Level.OVERWORLD.equals(mc.level.dimension())) {
			return;
		}
		if (mc.gui.hud.isHidden() || mc.debugEntries.isOverlayVisible()) {
			return;
		}

		Font font = mc.font;
		Season season = ClientWindSeasonState.season();
		Component seasonText = Component.translatable(season.translationKey())
			.append(" " + ClientWindSeasonState.dayInSeason() + "/" + ClientWindSeasonState.daysPerSeason());

		float wx = ClientWindSeasonState.smoothWindX();
		float wz = ClientWindSeasonState.smoothWindZ();
		float strength = ClientWindSeasonState.smoothStrength();
		WindSimulation.Beaufort beaufort = WindSimulation.classify(strength);
		String arrow = WindSimulation.compassArrow(wx, wz);
		String compass = WindSimulation.compassLabel(wx, wz);
		Component windText = Component.literal(arrow + " " + compass + " ")
			.append(Component.translatable(beaufort.translationKey()));

		int textW = Math.max(font.width(seasonText), font.width(windText));
		int padX = 5;
		int padY = 4;
		int boxW = Math.max(92, textW + padX * 2 + 2);
		int boxH = 29;
		int x = Math.min(cfg.hudX, Math.max(2, graphics.guiWidth() - boxW - 2));
		int y = Math.min(cfg.hudY, Math.max(2, graphics.guiHeight() - boxH - 2));

		int accent = season.hudAccentArgb();
		// Subtle translucent card + left seasonal accent stripe
		graphics.fill(x, y, x + boxW, y + boxH, 0x8810141A);
		graphics.fill(x, y, x + 2, y + boxH, accent);

		graphics.text(font, seasonText, x + padX + 1, y + padY, accent, true);
		graphics.text(font, windText, x + padX + 1, y + padY + 10, beaufort.colorArgb(), true);

		// Compact wind strength meter along the bottom edge
		int barX = x + padX + 1;
		int barY = y + boxH - 4;
		int barW = boxW - padX * 2 - 2;
		graphics.fill(barX, barY, barX + barW, barY + 2, 0x55FFFFFF);
		int filled = Math.max(1, Math.min(barW, Math.round((Math.min(strength, 1.35f) / 1.35f) * barW)));
		graphics.fill(barX, barY, barX + filled, barY + 2, beaufort.colorArgb());
	}
}
