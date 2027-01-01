package com.kepty_.meteormod;

import com.kepty_.meteormod.config.Option;
import com.kepty_.meteormod.impact.Impact;
import com.kepty_.meteormod.impact.ImpactManager;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** Easter egg: an operator saying "coming soon" in chat gets exactly that. */
public final class ChatTrigger {
	private static final String PHRASE = "coming soon";
	private static final int MIN_RADIUS = 50, MAX_RADIUS = 100;
	/** Ticks between the message and the meteor, so the chat line shows up first. */
	private static final int DELAY = 20;

	private ChatTrigger() {}

	public static void register() {
		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
			// Same permission as /meteor.
			if (!Option.CHAT_TRIGGER.on() || !sender.hasPermissions(2) || !message.signedContent().toLowerCase(Locale.ROOT).contains(PHRASE)) return;
			ServerLevel level = sender.serverLevel();
			ImpactManager.schedule(level, DELAY, () -> {
				if (sender.hasDisconnected() || sender.serverLevel() != level) return;
				float radius = MeteorSpawner.strike(level, target(level, sender), Mth.nextInt(level.random, MIN_RADIUS, MAX_RADIUS), sender);
				level.getServer().getPlayerList().broadcastSystemMessage(
						Component.translatable("commands.meteormod.incoming", String.format("%.0f", radius)).withStyle(ChatFormatting.GOLD), false);
			});
		});
	}

	/** Where they are looking, or the ground some way ahead of them if they are looking at the sky. */
	private static Vec3 target(ServerLevel level, ServerPlayer player) {
		HitResult hit = player.pick(192, 1, true);
		if (hit.getType() != HitResult.Type.MISS) return hit.getLocation();
		Vec3 ahead = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(100));
		int x = Mth.floor(ahead.x), z = Mth.floor(ahead.z);
		if (level.dimensionType().hasCeiling() || !Impact.isReady(level, x, z)) return ahead;
		return new Vec3(ahead.x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), ahead.z);
	}
}
