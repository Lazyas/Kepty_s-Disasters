package com.kepty_.meteormod;

import com.kepty_.meteormod.entity.DebrisEntity;
import com.kepty_.meteormod.entity.MeteorEntity;
import com.kepty_.meteormod.impact.ImpactManager;
import com.kepty_.meteormod.network.MeteorNetwork;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static com.mojang.brigadier.arguments.FloatArgumentType.getFloat;
import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * <pre>
 * /meteor look [radius]                     where you are looking
 * /meteor coords &lt;pos&gt; [radius]
 * /meteor player &lt;targets&gt; [radius]
 * /meteor shower [count] [radius] [spread]  around you
 * /meteor radius [value]                    default radius for this world
 * /meteor griefing [true|false]             block damage on/off
 * /meteor stop                              cancel everything in progress
 * </pre>
 */
public final class MeteorCommand {
	private MeteorCommand() {}

	/** Dozens of the really huge ones at once would be too much for any computer. */
	private static final int SHOWER_MAX_RADIUS = 100;

	private static RequiredArgumentBuilder<CommandSourceStack, Float> radius() {
		return argument("radius", FloatArgumentType.floatArg(MeteorMod.MIN_RADIUS, MeteorMod.MAX_RADIUS))
				.suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"5", "10", "20", "50", "100", "150", "200", "300"}, b));
	}

	private static float defaultRadius(CommandSourceStack src) {
		return src.getLevel().getGameRules().getInt(MeteorMod.RULE_DEFAULT_RADIUS);
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(literal("meteor")
				.requires(s -> s.hasPermission(2))
				.then(literal("look")
						.executes(c -> look(c.getSource(), defaultRadius(c.getSource())))
						.then(radius().executes(c -> look(c.getSource(), getFloat(c, "radius")))))
				.then(literal("coords").then(argument("pos", Vec3Argument.vec3())
						.executes(c -> coords(c.getSource(), Vec3Argument.getVec3(c, "pos"), defaultRadius(c.getSource())))
						.then(radius().executes(c -> coords(c.getSource(), Vec3Argument.getVec3(c, "pos"), getFloat(c, "radius"))))))
				.then(literal("player").then(argument("targets", EntityArgument.players())
						.executes(c -> players(c.getSource(), EntityArgument.getPlayers(c, "targets"), defaultRadius(c.getSource())))
						.then(radius().executes(c -> players(c.getSource(), EntityArgument.getPlayers(c, "targets"), getFloat(c, "radius"))))))
				.then(literal("shower")
						.executes(c -> shower(c.getSource(), 15, 10, 70))
						.then(argument("count", IntegerArgumentType.integer(1, 100))
								.executes(c -> shower(c.getSource(), getInteger(c, "count"), 10, 70))
								.then(argument("radius", FloatArgumentType.floatArg(MeteorMod.MIN_RADIUS, SHOWER_MAX_RADIUS))
										.executes(c -> shower(c.getSource(), getInteger(c, "count"), getFloat(c, "radius"), 70))
										.then(argument("spread", FloatArgumentType.floatArg(1, 160))
												.executes(c -> shower(c.getSource(), getInteger(c, "count"), getFloat(c, "radius"), getFloat(c, "spread")))))))
				.then(literal("radius")
						.executes(c -> {
							int r = (int) defaultRadius(c.getSource());
							c.getSource().sendSuccess(() -> Component.translatable("commands.meteormod.radius.get", r), false);
							return r;
						})
						.then(argument("value", IntegerArgumentType.integer(MeteorMod.MIN_RADIUS, MeteorMod.MAX_RADIUS))
								.executes(c -> {
									int r = getInteger(c, "value");
									c.getSource().getLevel().getGameRules().getRule(MeteorMod.RULE_DEFAULT_RADIUS).set(r, c.getSource().getServer());
									c.getSource().sendSuccess(() -> Component.translatable("commands.meteormod.radius.set", r), true);
									return r;
								})))
				.then(literal("griefing")
						.executes(c -> griefing(c.getSource(), c.getSource().getLevel().getGameRules().getBoolean(MeteorMod.RULE_GRIEFING)))
						.then(argument("enabled", BoolArgumentType.bool()).executes(c -> {
							boolean on = BoolArgumentType.getBool(c, "enabled");
							c.getSource().getLevel().getGameRules().getRule(MeteorMod.RULE_GRIEFING).set(on, c.getSource().getServer());
							return griefing(c.getSource(), on);
						})))
				.then(literal("stop").executes(c -> stop(c.getSource())))
		));
	}

	private static void announce(CommandSourceStack src, float radius) {
		src.sendSuccess(() -> Component.translatable("commands.meteormod.incoming", String.format("%.0f", radius))
				.withStyle(ChatFormatting.GOLD), true);
	}

	private static int look(CommandSourceStack src, float radius) throws CommandSyntaxException {
		ServerPlayer player = src.getPlayerOrException();
		HitResult hit = player.pick(192, 1, true);
		if (hit.getType() == HitResult.Type.MISS) {
			src.sendFailure(Component.translatable("item.meteormod.starcaller.no_target"));
			return 0;
		}
		return coords(src, hit.getLocation(), radius);
	}

	private static int coords(CommandSourceStack src, Vec3 pos, float radius) {
		announce(src, MeteorSpawner.strike(src.getLevel(), pos, radius, src.getEntity()));
		return 1;
	}

	private static int players(CommandSourceStack src, Collection<ServerPlayer> targets, float radius) {
		float used = radius;
		for (ServerPlayer p : targets) used = MeteorSpawner.strike(p.serverLevel(), p.position(), radius, src.getEntity());
		announce(src, used);
		return targets.size();
	}

	private static int shower(CommandSourceStack src, int count, float radius, float spread) {
		MeteorSpawner.shower(src.getLevel(), src.getPosition(), count, radius, spread, src.getEntity());
		src.sendSuccess(() -> Component.translatable("commands.meteormod.shower", count).withStyle(ChatFormatting.GOLD), true);
		return count;
	}

	private static int griefing(CommandSourceStack src, boolean on) {
		src.sendSuccess(() -> Component.translatable(on ? "commands.meteormod.griefing.on" : "commands.meteormod.griefing.off"), true);
		return on ? 1 : 0;
	}

	private static int stop(CommandSourceStack src) {
		int n = 0;
		MeteorNetwork.sendClear(src.getServer());
		for (ServerLevel level : src.getServer().getAllLevels()) {
			n += ImpactManager.clear(level);
			List<Entity> doomed = new ArrayList<>();
			for (Entity e : level.getAllEntities()) {
				if (e instanceof MeteorEntity || e instanceof DebrisEntity) doomed.add(e);
			}
			doomed.forEach(Entity::discard);
			n += doomed.size();
		}
		int total = n;
		src.sendSuccess(() -> Component.translatable("commands.meteormod.stop", total), true);
		return total;
	}
}
