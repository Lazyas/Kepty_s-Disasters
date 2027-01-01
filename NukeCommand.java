package com.kepty_.meteormod;

import com.kepty_.meteormod.nuke.NukeEntity;
import com.kepty_.meteormod.nuke.NukeSettings;
import com.kepty_.meteormod.nuke.NukeType;
import com.kepty_.meteormod.radiation.Radiation;
import com.kepty_.meteormod.radiation.RadiationZones;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * <pre>
 * /nuke &lt;type&gt; &lt;pos&gt; [radius]   drops one from high above
 * /nuke cleanup                 removes all fallout and everyone's dose
 * </pre>
 */
public final class NukeCommand {
	private NukeCommand() {}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
			var root = literal("nuke").requires(s -> s.hasPermission(2));
			for (NukeType type : NukeType.values()) {
				NukeSettings base = NukeSettings.defaults(type);
				root.then(literal(type.getSerializedName()).then(argument("pos", Vec3Argument.vec3())
						.executes(c -> drop(c.getSource(), Vec3Argument.getVec3(c, "pos"), base))
						.then(argument("radius", IntegerArgumentType.integer(NukeSettings.MIN_RADIUS, NukeSettings.MAX_RADIUS))
								.executes(c -> drop(c.getSource(), Vec3Argument.getVec3(c, "pos"), new NukeSettings(type,
										IntegerArgumentType.getInteger(c, "radius"), base.power(), base.shock(), base.fire(), base.radiation(), base.airburst()))))));
			}
			root.then(literal("cleanup").executes(c -> {
				int n = 0;
				for (ServerLevel level : c.getSource().getServer().getAllLevels()) n += RadiationZones.of(level).clear();
				c.getSource().getServer().getPlayerList().getPlayers().forEach(p -> Radiation.addDose(p, -100));
				int zones = n;
				c.getSource().sendSuccess(() -> Component.translatable("nuke.meteormod.cleanup", zones), true);
				return n;
			}));
			dispatcher.register(root);
		});
	}

	private static int drop(CommandSourceStack src, Vec3 pos, NukeSettings nuke) {
		NukeSettings used = nuke.limited(src.getLevel().getGameRules().getInt(MeteorMod.RULE_NUKE_MAX_RADIUS));
		NukeEntity.drop(src.getLevel(), pos.add(0, Math.max(150, used.burstHeight() + 60), 0), new Vec3(0, -0.3, 0), used, src.getEntity());
		src.sendSuccess(() -> Component.translatable("nuke.meteormod.command", Component.translatable(used.type().translationKey()), used.radius()).withStyle(ChatFormatting.RED), true);
		return 1;
	}
}
