package dev.suneater.windseasons.compat.xaero;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.suneater.windseasons.client.ClientWindSeasonState;
import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.season.Season;
import dev.suneater.windseasons.wind.WindSimulation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.joml.Matrix4f;
import xaero.common.HudMod;
import xaero.common.graphics.CustomRenderTypes;
import xaero.common.minimap.write.MinimapWriter;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.info.InfoDisplay;
import xaero.hud.minimap.info.InfoDisplayManager;
import xaero.hud.minimap.info.widget.InfoDisplayCommonWidgetFactories;
import xaero.hud.minimap.module.MinimapSession;
import xaero.lib.client.graphics.XaeroBufferProvider;
import xaero.lib.common.config.option.value.io.serialization.BuiltInConfigValueIOCodecs;

/**
 * Xaero's Minimap integration logic. Only loaded/invoked when {@code xaerominimap} is present.
 */
public final class XaeroCompat {
	private static final int DEFAULT_XAERO_TEXT_COLOR_INDEX = 15;
	private static final int DISC_SEGMENTS = 16;
	private static final float[] DISC_COS = new float[DISC_SEGMENTS + 1];
	private static final float[] DISC_SIN = new float[DISC_SEGMENTS + 1];

	private static Season cachedSeason;
	private static int cachedDayInSeason = -1;
	private static int cachedDaysPerSeason = -1;
	private static int cachedSeasonColorIdx = Integer.MIN_VALUE;
	private static Component cachedSeasonComponent;

	private static WindSimulation.Beaufort cachedBeaufort;
	private static String cachedCompassLabel;
	private static int cachedWindColorIdx = Integer.MIN_VALUE;
	private static Component cachedWindComponent;

	static {
		for (int i = 0; i <= DISC_SEGMENTS; i++) {
			double a = (Math.PI * 2.0 * i) / DISC_SEGMENTS;
			DISC_COS[i] = (float) Math.cos(a);
			DISC_SIN[i] = (float) Math.sin(a);
		}
	}

	private XaeroCompat() {}

	public static void registerInfoDisplays(InfoDisplayManager manager) {
		if (manager == null) {
			return;
		}
		InfoDisplay<Boolean> seasonDisplay = InfoDisplay.Builder.<Boolean>begin()
			.setId("windseasons_season")
			.setName(Component.translatable("gui.windseasons.xaero_infodisplay_season"))
			.setDefaultState(Boolean.TRUE)
			.setCodec(BuiltInConfigValueIOCodecs.BOOLEAN)
			.setWidgetFactory(InfoDisplayCommonWidgetFactories.OFF_ON)
			.setCompiler((display, compiler, session, availableWidth, playerPos) -> {
				if (!Boolean.TRUE.equals(display.getEffectiveState()) || !ClientWindSeasonState.isOverworldActive()) {
					return;
				}
				Season season = ClientWindSeasonState.season();
				int day = ClientWindSeasonState.dayInSeason();
				int daysPerSeason = ClientWindSeasonState.daysPerSeason();
				int colorIdx = display.getTextColor();
				if (cachedSeasonComponent == null
					|| season != cachedSeason
					|| day != cachedDayInSeason
					|| daysPerSeason != cachedDaysPerSeason
					|| colorIdx != cachedSeasonColorIdx
				) {
					MutableComponent line = Component.translatable(season.translationKey())
						.append(" " + day + "/" + daysPerSeason);
					if (colorIdx < 0 || colorIdx == DEFAULT_XAERO_TEXT_COLOR_INDEX) {
						line = line.withStyle(style -> style.withColor(season.hudAccentArgb() & 0xFFFFFF));
					}
					cachedSeason = season;
					cachedDayInSeason = day;
					cachedDaysPerSeason = daysPerSeason;
					cachedSeasonColorIdx = colorIdx;
					cachedSeasonComponent = line;
				}
				compiler.addLine(cachedSeasonComponent);
			})
			.build();

		InfoDisplay<Boolean> windDisplay = InfoDisplay.Builder.<Boolean>begin()
			.setId("windseasons_wind")
			.setName(Component.translatable("gui.windseasons.xaero_infodisplay_wind"))
			.setDefaultState(Boolean.TRUE)
			.setCodec(BuiltInConfigValueIOCodecs.BOOLEAN)
			.setWidgetFactory(InfoDisplayCommonWidgetFactories.OFF_ON)
			.setCompiler((display, compiler, session, availableWidth, playerPos) -> {
				if (!Boolean.TRUE.equals(display.getEffectiveState()) || !ClientWindSeasonState.isOverworldActive()) {
					return;
				}
				float wx = ClientWindSeasonState.smoothWindX();
				float wz = ClientWindSeasonState.smoothWindZ();
				float strength = ClientWindSeasonState.smoothStrength();
				WindSimulation.Beaufort beaufort = WindSimulation.classify(strength);
				String compass = WindSimulation.compassLabel(wx, wz);
				int colorIdx = display.getTextColor();
				if (cachedWindComponent == null
					|| beaufort != cachedBeaufort
					|| !compass.equals(cachedCompassLabel)
					|| colorIdx != cachedWindColorIdx
				) {
					String arrow = WindSimulation.compassArrow(wx, wz);
					MutableComponent line = Component.literal(arrow + " " + compass + " ")
						.append(Component.translatable(beaufort.translationKey()));
					if (colorIdx < 0 || colorIdx == DEFAULT_XAERO_TEXT_COLOR_INDEX) {
						line = line.withStyle(style -> style.withColor(beaufort.colorArgb() & 0xFFFFFF));
					}
					cachedBeaufort = beaufort;
					cachedCompassLabel = compass;
					cachedWindColorIdx = colorIdx;
					cachedWindComponent = line;
				}
				compiler.addLine(cachedWindComponent);
			})
			.build();

		manager.add(seasonDisplay);
		manager.add(windDisplay);
	}

	public static boolean isXaeroMinimapActive() {
		HudMod hudMod = HudMod.INSTANCE;
		if (hudMod == null || !hudMod.isLoadedClient()) {
			return false;
		}
		var configs = hudMod.getHudConfigs();
		if (configs == null || configs.getClientConfigManager() == null) {
			return false;
		}
		if (!BuiltInHudModules.MINIMAP.isActive(configs.getClientConfigManager())) {
			return false;
		}
		MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
		return session != null && session.getProcessor() != null && !session.getProcessor().getNoMinimapMessageReceived();
	}

	public static void refreshMinimapColors() {
		if (!WindSeasonsConfig.get().enableXaeroMinimapColors) {
			return;
		}
		MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
		if (session == null || session.getProcessor() == null) {
			return;
		}
		MinimapWriter writer = session.getProcessor().getMinimapWriter();
		if (writer != null) {
			writer.setClearBlockColours(true);
		}
	}

	/**
	 * Renders a compact circular Mini Wind Dial in the top-right corner of Xaero's minimap
	 * with a smooth 360-degree rotating Beaufort-colored vector dart needle.
	 */
	public static void renderWindDial(
		PoseStack poseStack,
		int halfW,
		int halfH,
		double ps,
		double pc,
		boolean circle,
		float minimapScale,
		XaeroBufferProvider bufferProvider
	) {
		if (!WindSeasonsConfig.get().enableXaeroWindCompass || !ClientWindSeasonState.isOverworldActive() || bufferProvider == null) {
			return;
		}
		VertexConsumer vc = bufferProvider.getBuffer(CustomRenderTypes.RADAR_NAME_BGS);

		float wx = ClientWindSeasonState.smoothWindX();
		float wz = ClientWindSeasonState.smoothWindZ();
		float strength = ClientWindSeasonState.smoothStrength();
		int beaufortArgb = WindSimulation.classify(strength).colorArgb();

		float scale = Math.max(0.75f, minimapScale);
		float outerR = 10.5f;
		float innerR = 9.0f;
		float screenR = outerR * scale;

		float cx;
		float cy;
		if (circle) {
			cx = Math.max(0.0f, halfW - screenR * 0.85f);
			cy = -Math.max(0.0f, halfH - screenR * 0.85f);
		} else {
			float margin = 3.0f * scale;
			cx = Math.max(0.0f, halfW - screenR - margin);
			cy = -Math.max(0.0f, halfH - screenR - margin);
		}

		poseStack.pushPose();
		poseStack.translate(cx, cy, 0.0f);
		poseStack.scale(scale, scale, 1.0f);

		Matrix4f basePose = poseStack.last().pose();
		int rimColor = blendRgbWithAlpha(0xFF2B3442, beaufortArgb, 0.35f, 0xE6);
		drawDisc(basePose, vc, outerR, 0.0f, rimColor);
		drawDisc(basePose, vc, innerR, 0.05f, 0xCC0D1218);

		// Subtle 12, 3, 6, 9 o'clock cardinal dial ticks
		int tickColor = 0x66DCE6F2;
		addQuad(basePose, vc, -0.45f, -8.4f, -0.45f, -7.0f, 0.45f, -7.0f, 0.45f, -8.4f, 0.1f, tickColor);
		addQuad(basePose, vc, -0.45f, 7.0f, -0.45f, 8.4f, 0.45f, 8.4f, 0.45f, 7.0f, 0.1f, tickColor);
		addQuad(basePose, vc, -8.4f, -0.45f, -8.4f, 0.45f, -7.0f, 0.45f, -7.0f, -0.45f, 0.1f, tickColor);
		addQuad(basePose, vc, 7.0f, -0.45f, 7.0f, 0.45f, 8.4f, 0.45f, 8.4f, -0.45f, 0.1f, tickColor);

		double len = Math.hypot(wx, wz);
		if (strength >= 0.08f && len >= 1.0e-4) {
			float angleRad = (float) WindSimulation.screenWindAngleRad(wx / len, wz / len, ps, pc);
			poseStack.pushPose();
			poseStack.rotate(Axis.ZP, angleRad);
			Matrix4f needlePose = poseStack.last().pose();

			// Dark outline wings for crisp contrast over both terrain and shaders
			int outline = 0xEB080B10;
			addQuad(needlePose, vc, 0.0f, -7.1f, -4.4f, 4.3f, 0.0f, 2.0f, 0.0f, -2.5f, 0.2f, outline);
			addQuad(needlePose, vc, 0.0f, -7.1f, 0.0f, -2.5f, 0.0f, 2.0f, 4.4f, 4.3f, 0.2f, outline);

			// Two-tone shaded Beaufort dart wings
			int rightShade = darkenArgb(beaufortArgb, 0.78f);
			addQuad(needlePose, vc, 0.0f, -6.2f, -3.5f, 3.5f, 0.0f, 1.2f, 0.0f, -2.2f, 0.35f, beaufortArgb);
			addQuad(needlePose, vc, 0.0f, -6.2f, 0.0f, -2.2f, 0.0f, 1.2f, 3.5f, 3.5f, 0.35f, rightShade);

			// Center pivot diamond
			addQuad(needlePose, vc, 0.0f, -1.1f, -1.1f, 0.0f, 0.0f, 1.1f, 1.1f, 0.0f, 0.5f, 0xEEFFFFFF);
			poseStack.popPose();
		} else {
			drawDisc(basePose, vc, 2.2f, 0.3f, WindSimulation.Beaufort.CALM.colorArgb());
		}

		poseStack.popPose();
	}

	private static void drawDisc(Matrix4f pose, VertexConsumer vc, float radius, float z, int argb) {
		for (int i = 0; i < DISC_SEGMENTS; i += 2) {
			float x1 = DISC_COS[i] * radius;
			float y1 = DISC_SIN[i] * radius;
			float x2 = DISC_COS[i + 1] * radius;
			float y2 = DISC_SIN[i + 1] * radius;
			float x3 = DISC_COS[i + 2] * radius;
			float y3 = DISC_SIN[i + 2] * radius;
			addQuad(pose, vc, 0.0f, 0.0f, x1, y1, x2, y2, x3, y3, z, argb);
		}
	}

	private static void addQuad(
		Matrix4f pose,
		VertexConsumer vc,
		float x0, float y0,
		float x1, float y1,
		float x2, float y2,
		float x3, float y3,
		float z,
		int argb
	) {
		float a = ((argb >>> 24) & 0xFF) / 255.0f;
		float r = ((argb >>> 16) & 0xFF) / 255.0f;
		float g = ((argb >>> 8) & 0xFF) / 255.0f;
		float b = (argb & 0xFF) / 255.0f;

		// Ensure consistent front-facing winding matching RenderBufferUtil.addColoredRect
		float cross = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0);
		if (cross <= 0.0f) {
			emitVertex(pose, vc, x0, y0, z, r, g, b, a);
			emitVertex(pose, vc, x1, y1, z, r, g, b, a);
			emitVertex(pose, vc, x2, y2, z, r, g, b, a);
			emitVertex(pose, vc, x3, y3, z, r, g, b, a);
		} else {
			emitVertex(pose, vc, x0, y0, z, r, g, b, a);
			emitVertex(pose, vc, x3, y3, z, r, g, b, a);
			emitVertex(pose, vc, x2, y2, z, r, g, b, a);
			emitVertex(pose, vc, x1, y1, z, r, g, b, a);
		}
	}

	private static void emitVertex(
		Matrix4f pose,
		VertexConsumer vc,
		float x,
		float y,
		float z,
		float r,
		float g,
		float b,
		float a
	) {
		vc.addVertex(pose, x, y, z).setColor(r, g, b, a);
	}

	private static int blendRgbWithAlpha(int baseArgb, int tintArgb, float t, int alpha) {
		int r0 = (baseArgb >>> 16) & 0xFF;
		int g0 = (baseArgb >>> 8) & 0xFF;
		int b0 = baseArgb & 0xFF;
		int r1 = (tintArgb >>> 16) & 0xFF;
		int g1 = (tintArgb >>> 8) & 0xFF;
		int b1 = tintArgb & 0xFF;
		int r = Math.min(255, Math.max(0, Math.round(r0 + (r1 - r0) * t)));
		int g = Math.min(255, Math.max(0, Math.round(g0 + (g1 - g0) * t)));
		int b = Math.min(255, Math.max(0, Math.round(b0 + (b1 - b0) * t)));
		return ((alpha & 0xFF) << 24) | (r << 16) | (g << 8) | b;
	}

	private static int darkenArgb(int argb, float factor) {
		int a = (argb >>> 24) & 0xFF;
		int r = Math.min(255, Math.max(0, Math.round(((argb >>> 16) & 0xFF) * factor)));
		int g = Math.min(255, Math.max(0, Math.round(((argb >>> 8) & 0xFF) * factor)));
		int b = Math.min(255, Math.max(0, Math.round((argb & 0xFF) * factor)));
		return (a << 24) | (r << 16) | (g << 8) | b;
	}
}
