package com.kepty_.meteormod;

import com.kepty_.meteormod.config.Option;
import com.kepty_.meteormod.entity.MeteorEntity;
import com.kepty_.meteormod.impact.Blast;
import com.kepty_.meteormod.impact.Impact;
import com.kepty_.meteormod.impact.ImpactManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Puts meteors in the sky, already aimed at their target. */
public final class MeteorSpawner {
	private MeteorSpawner() {}

	/** Clamps to what this world allows. */
	public static float clampRadius(ServerLevel level, float radius) {
		return Mth.clamp(radius, MeteorMod.MIN_RADIUS, level.getGameRules().getInt(MeteorMod.RULE_MAX_RADIUS));
	}

	/** Blocks per tick. Bigger rocks fall slower: the same speed looks frantic on something that huge. */
	private static double fallSpeed(float radius) {
		return (1.0 + 2.0 / (1 + radius / 25.0)) * Option.METEOR_SPEED.get();
	}

	/** Calls down one meteor, plus the fragments that broke off it on the way in. */
	public static float strike(ServerLevel level, Vec3 target, float requestedRadius, @Nullable Entity owner) {
		float radius = clampRadius(level, requestedRadius);
		RandomSource rnd = level.random;
		double heading = pickHeading(level, target);
		// Fragments share the parent's speed but start further down the path, so they hit just before it does.
		double speed = fallSpeed(radius);
		Impact.prepare(level, target, radius, Blast.METEOR);
		Vec3 origin = launch(level, target, radius, owner, heading, 1.0, speed, false);

		if (radius >= 8) {
			int fragments = 6 + (int) (Math.min(radius, 100) / 12 + Math.max(0, radius - 100) / 33);
			fragments = Math.round(fragments * Option.METEOR_FRAGMENTS.get());
			for (int i = 0; i < fragments; i++) {
				double a = rnd.nextDouble() * Math.PI * 2;
				double d = radius * (radius > 100 ? 0.8 + rnd.nextDouble() * 0.9 : 1.0 + rnd.nextDouble() * 1.6);
				Vec3 to = target.add(Math.cos(a) * d, 0, Math.sin(a) * d);
				if (!level.isPositionEntityTicking(BlockPos.containing(to))) continue;
				float size = Mth.clamp(radius * 0.1f * (0.6f + rnd.nextFloat() * 0.8f), 1.5f, 8f + Math.max(0, radius - 100) * 0.06f);
				launch(level, to, size, owner, heading + (rnd.nextDouble() - 0.5) * 0.12, 0.72 + rnd.nextDouble() * 0.18, speed, true);
			}
		}
		MeteorMod.LOGGER.debug("Meteor r={} launched from {} at {}", radius, origin, target);
		return radius;
	}

	/** A random direction, but one where the approach is over loaded land so the whole descent can be seen. */
	private static double pickHeading(ServerLevel level, Vec3 target) {
		double run = level.dimensionType().hasCeiling() ? 25 : 140;
		double heading = 0;
		for (int i = 0; i < 24; i++) {
			heading = level.random.nextDouble() * Math.PI * 2;
			if (level.isPositionEntityTicking(BlockPos.containing(target.x + Math.cos(heading) * run, target.y, target.z + Math.sin(heading) * run))) break;
		}
		return heading;
	}

	private static Vec3 launch(ServerLevel level, Vec3 target, float radius, @Nullable Entity owner,
							   double heading, double distanceScale, double fallSpeed, boolean fragment) {
		boolean roofed = level.dimensionType().hasCeiling();
		// The really huge ones start higher up, or they would pop into view right overhead.
		double height = (roofed ? 45 : 190 + Math.max(0, radius - 100) * 0.4) * distanceScale;
		double run = (roofed ? 25 : 125) * distanceScale;
		Vec3 full = new Vec3(Math.cos(heading) * run, height, Math.sin(heading) * run);
		// Near the edge of loaded land, come in steeper rather than waiting for new terrain.
		Vec3 origin = target.add(full);
		for (double lean = 0.75; lean > 0 && !level.isPositionEntityTicking(BlockPos.containing(origin)); lean -= 0.25) {
			origin = target.add(full.x * lean, height, full.z * lean);
		}

		MeteorEntity meteor = new MeteorEntity(MeteorMod.METEOR, level);
		meteor.setRadius(radius);
		meteor.setOwner(owner);
		meteor.setFragment(fragment);
		meteor.setPos(origin);
		// In the Nether the meteor has to get through the bedrock roof before it can hit anything.
		if (roofed) meteor.setPhaseY(target.y + 14);
		double speed = roofed ? fallSpeed * 0.6 : fallSpeed;
		meteor.setDeltaMovement(target.subtract(origin).normalize().scale(speed));
		// Only needed for targets far from any player; loading more than this would starve terrain generation.
		MeteorEntity.keepLoaded(level, target);
		MeteorEntity.keepLoaded(level, origin);
		meteor.setTarget(target);
		level.addFreshEntity(meteor);
		ImpactManager.track(level, meteor, target, radius);
		return origin;
	}

	/** Staggers many smaller strikes over a wide area. */
	public static void shower(ServerLevel level, Vec3 center, int count, float maxRadius, float spread, @Nullable Entity owner) {
		RandomSource rnd = level.random;
		double heading = pickHeading(level, center);
		int delay = 0;
		for (int i = 0; i < count; i++) {
			double a = rnd.nextDouble() * Math.PI * 2;
			double d = Math.sqrt(rnd.nextDouble()) * spread;
			Vec3 to = center.add(Math.cos(a) * d, 0, Math.sin(a) * d);
			// Squaring skews towards small ones, so the big one feels special.
			float t = rnd.nextFloat();
			float radius = clampRadius(level, Math.max(1.5f, maxRadius * (0.25f + 0.75f * t * t)));
			double h = heading + (rnd.nextDouble() - 0.5) * 0.25;
			if (!level.isPositionEntityTicking(BlockPos.containing(to))) continue;
			ImpactManager.schedule(level, delay, () -> launch(level, to, radius, owner, h, 1.0, fallSpeed(radius), false));
			delay += 4 + rnd.nextInt(22);
		}
	}
}
