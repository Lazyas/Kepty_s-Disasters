package com.kepty_.meteormod;

import com.kepty_.meteormod.tornado.TornadoManager;
import com.kepty_.meteormod.tornado.TornadoMath;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * <pre>
 * /tornado f0..f5         where you are looking
 * /tornado f0..f5 &lt;pos&gt;
 * /tornado stop           end all of them
 * </pre>
 */
public final class TornadoCommand {
	private TornadoCommand() {}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
			var root = literal("tornado").requires(s -> s.hasPermission(2));
			for (int i = 0; i <= TornadoMath.MAX_LEVEL; i++) {
				int f = i;
				root.then(literal("f" + f)
						.executes(c -> look(c.getSource(), f))
						.then(argument("pos", Vec3Argument.vec3()).executes(c -> spawn(c.getSource(), Vec3Argument.getVec3(c, "pos"), f))));
			}
			root.then(literal("stop").executes(c -> {
				int n = TornadoManager.stopAll();
				c.getSource().sendSuccess(() -> Component.translatable("commands.meteormod.tornado.stop", n), true);
				return n;
			}));
			dispatcher.register(root);
		});
	}

	private static int look(CommandSourceStack src, int f) throws CommandSyntaxException {
		HitResult hit = src.getPlayerOrException().pick(256, 1, true);
		if (hit.getType() == HitResult.Type.MISS) {
			src.sendFailure(Component.translatable("item.meteormod.starcaller.no_target"));
			return 0;
		}
		return spawn(src, hit.getLocation(), f);
	}

	private static int spawn(CommandSourceStack src, Vec3 pos, int f) {
		if (!TornadoManager.spawn(src.getLevel(), pos, f, src.getEntity())) {
			src.sendFailure(Component.translatable("commands.meteormod.tornado.no_sky"));
			return 0;
		}
		src.sendSuccess(() -> Component.translatable("commands.meteormod.tornado", f).withStyle(ChatFormatting.GRAY), true);
		return 1;
	}
}
