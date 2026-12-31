package dev.suneater.windseasons.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.suneater.windseasons.api.WindApi;
import dev.suneater.windseasons.season.Season;
import dev.suneater.windseasons.season.SeasonRuntime;
import dev.suneater.windseasons.wind.WindSimulation;
import dev.suneater.windseasons.world.WindSeasonManager;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.function.Predicate;

/**
 * Registers {@code /wind} and {@code /season} commands for inspection and admin control.
 */
public final class WindSeasonCommands {
	private WindSeasonCommands() {}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		registerWindCommand(dispatcher);
		registerSeasonCommand(dispatcher);
	}

	private static Predicate<CommandSourceStack> gamemaster() {
		return Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS);
	}

	private static void registerWindCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("wind")
			.executes(WindSeasonCommands::sendWindInfo)
			.then(Commands.literal("info").executes(WindSeasonCommands::sendWindInfo))
			.then(Commands.literal("gust")
				.requires(gamemaster())
				.executes(ctx -> {
					ServerLevel overworld = ctx.getSource().getServer().overworld();
					WindSeasonManager.get().triggerGust(overworld);
					ctx.getSource().sendSuccess(() -> Component.literal("Wind gust triggered."), true);
					return 1;
				}))
			.then(Commands.literal("auto")
				.requires(gamemaster())
				.executes(ctx -> {
					ServerLevel overworld = ctx.getSource().getServer().overworld();
					WindSeasonManager.get().setWindAuto(overworld);
					ctx.getSource().sendSuccess(() -> Component.literal("Wind returned to automatic simulation."), true);
					return 1;
				}))
			.then(Commands.literal("set")
				.requires(gamemaster())
				.then(Commands.argument("strength", DoubleArgument.doubleArg(0.0, 1.5))
					.executes(ctx -> setWind(ctx, DoubleArgument.getDouble(ctx, "strength"), null))
					.then(Commands.argument("angleDeg", DoubleArgument.doubleArg(0.0, 360.0))
						.executes(ctx -> setWind(
							ctx,
							DoubleArgument.getDouble(ctx, "strength"),
							DoubleArgument.getDouble(ctx, "angleDeg")
						))))));
	}

	private static void registerSeasonCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("season")
			.executes(WindSeasonCommands::sendSeasonInfo)
			.then(Commands.literal("info").executes(WindSeasonCommands::sendSeasonInfo))
			.then(Commands.literal("next")
				.requires(gamemaster())
				.executes(ctx -> {
					ServerLevel overworld = ctx.getSource().getServer().overworld();
					Season next = SeasonRuntime.get().season().next();
					WindSeasonManager.get().setSeason(overworld, next);
					ctx.getSource().sendSuccess(() -> Component.literal("Season advanced to " + next.name()), true);
					return 1;
				}))
			.then(Commands.literal("unlock")
				.requires(gamemaster())
				.executes(ctx -> {
					ServerLevel overworld = ctx.getSource().getServer().overworld();
					WindSeasonManager.get().setLockedSeason(overworld, null);
					ctx.getSource().sendSuccess(() -> Component.literal("Season progression unlocked."), true);
					return 1;
				}))
			.then(Commands.literal("day")
				.requires(gamemaster())
				.then(Commands.argument("day", IntegerArgument.integer(1, 365))
					.executes(ctx -> {
						int day = IntegerArgument.getInteger(ctx, "day");
						ServerLevel overworld = ctx.getSource().getServer().overworld();
						WindSeasonManager.get().setDayInSeason(overworld, day);
						ctx.getSource().sendSuccess(() -> Component.literal("Set day in season to " + day), true);
						return 1;
					})))
			.then(buildSeasonSubcommand("set", false))
			.then(buildSeasonSubcommand("lock", true)));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> buildSeasonSubcommand(String name, boolean lock) {
		LiteralArgumentBuilder<CommandSourceStack> branch = Commands.literal(name).requires(gamemaster());
		for (Season season : Season.values()) {
			branch.then(Commands.literal(season.id()).executes(ctx -> {
				ServerLevel overworld = ctx.getSource().getServer().overworld();
				if (lock) {
					WindSeasonManager.get().setLockedSeason(overworld, season);
					ctx.getSource().sendSuccess(() -> Component.literal("Locked season to " + season.name()), true);
				} else {
					WindSeasonManager.get().setSeason(overworld, season);
					ctx.getSource().sendSuccess(() -> Component.literal("Season changed to " + season.name()), true);
				}
				return 1;
			}));
		}
		return branch;
	}

	private static int setWind(CommandContext<CommandSourceStack> ctx, double strength, Double angleDegOpt) {
		ServerLevel overworld = ctx.getSource().getServer().overworld();
		double angleDeg = angleDegOpt != null
			? angleDegOpt
			: Math.toDegrees(WindSeasonManager.get().windSimulation().angleRad());
		WindSeasonManager.get().setWindOverride(overworld, strength, angleDeg);
		ctx.getSource().sendSuccess(
			() -> Component.literal(String.format(Locale.ROOT, "Wind locked: strength=%.2f angle=%.0f deg", strength, angleDeg)),
			true
		);
		return 1;
	}

	private static int sendWindInfo(CommandContext<CommandSourceStack> ctx) {
		WindSimulation sim = WindSeasonManager.get().windSimulation();
		double globalStrength = sim.effectiveStrength();
		double[] local = new double[3];
		Vec3 pos = ctx.getSource().getPosition();
		boolean exposed = WindApi.sampleWind(ctx.getSource().getLevel(), pos.x, pos.y, pos.z, local);
		String dir = WindSimulation.compassLabel(sim.unitX(), sim.unitZ());
		WindSimulation.Beaufort beaufort = WindSimulation.classify(globalStrength);
		String mode = sim.isOverrideActive() ? "manual" : "auto";

		ctx.getSource().sendSuccess(() -> Component.literal(String.format(
			Locale.ROOT,
			"[Wind] %s (%s) | Global: %.2f (gust %.2f) | Dir: %s | Local here: %.2f (Redstone %d)",
			beaufort.id(),
			mode,
			globalStrength,
			sim.gustStrength(),
			dir,
			exposed ? local[2] : 0.0,
			exposed ? WindSimulation.toRedstonePower(local[2]) : 0
		)), false);
		return 1;
	}

	private static int sendSeasonInfo(CommandContext<CommandSourceStack> ctx) {
		Season.SeasonState s = SeasonRuntime.get();
		int pct = Math.round(s.progress() * 100.0f);
		String lockTag = s.locked() ? " [LOCKED]" : "";
		ctx.getSource().sendSuccess(() -> Component.literal(String.format(
			Locale.ROOT,
			"[Season] %s%s | Day %d/%d (%d%%) | Crop x%.2f (sheltered x%.2f) | Winter Snow: %s",
			s.season().name(),
			lockTag,
			s.dayInSeason(),
			s.daysPerSeason(),
			pct,
			s.season().cropGrowthMultiplier(false),
			s.season().cropGrowthMultiplier(true),
			SeasonRuntime.isWinterSnowActive() ? "ON" : "OFF"
		)), false);
		return 1;
	}
}
