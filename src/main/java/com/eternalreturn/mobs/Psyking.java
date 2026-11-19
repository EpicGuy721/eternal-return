package com.eternalreturn.mobs;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Psyker's mind control (com.eternalreturn.mobs.entity.PsykerEntity): a passive or neutral mob it psyks turns on
 * a player for DURATION ticks, purple sparks over its head. One that can fight (it has an attack: wolves, iron golems,
 * bees, polar bears, ...) is set on the player and fights as it would; one that can't (cows, sheep, villagers, ...)
 * walks up and butts them for BUTT damage every BUTT_COOLDOWN ticks. The control ends with the time, the player's
 * death or the player gone; the mob goes back to its life.
 */
public final class Psyking {
	public static final int DURATION = 600;
	public static final float BUTT = 2.0F;
	public static final int BUTT_COOLDOWN = 20;
	private static final Map<MobEntity, Control> CONTROLLED = new WeakHashMap<>();

	private Psyking() {
	}

	private static final class Control {
		final PlayerEntity target;
		final long until;
		int cooldown;

		Control(PlayerEntity target, long until) {
			this.target = target;
			this.until = until;
		}
	}

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(Psyking::tick);
	}

	/** A mob the Psyker can turn: passive or neutral (no monster), able to walk. */
	public static boolean canPsyk(LivingEntity entity) {
		return entity instanceof PathAwareEntity mob && !(entity instanceof Monster) && mob.isAlive() && !mob.isAiDisabled();
	}

	public static void psyk(MobEntity mob, PlayerEntity target) {
		CONTROLLED.put(mob, new Control(target, mob.getWorld().getTime() + DURATION));
	}

	public static boolean isPsyked(MobEntity mob) {
		return CONTROLLED.containsKey(mob);
	}

	/** Whom it was turned on, or null. */
	public static PlayerEntity targetOf(MobEntity mob) {
		Control control = CONTROLLED.get(mob);
		return control == null ? null : control.target;
	}

	private static boolean fights(MobEntity mob) {
		return mob.getAttributes().hasAttribute(EntityAttributes.GENERIC_ATTACK_DAMAGE);
	}

	private static void tick(ServerWorld world) {
		if (CONTROLLED.isEmpty()) {
			return;
		}
		long now = world.getTime();
		for (Iterator<Map.Entry<MobEntity, Control>> it = CONTROLLED.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<MobEntity, Control> entry = it.next();
			MobEntity mob = entry.getKey();
			if (mob.getWorld() != world) {
				continue;
			}
			Control control = entry.getValue();
			PlayerEntity target = control.target;
			if (!mob.isAlive() || mob.isRemoved() || now > control.until || !target.isAlive() || target.isRemoved() || target.isSpectator()
					|| target.isCreative() || target.getWorld() != world || mob.squaredDistanceTo(target) > 48 * 48) {
				if (mob.getTarget() == target) {
					mob.setTarget(null);
				}
				mob.getNavigation().stop();
				it.remove();
				continue;
			}
			if (now % 10 == 0) {
				world.spawnParticles(ParticleTypes.WITCH, mob.getX(), mob.getEyeY() + 0.5, mob.getZ(), 2, 0.2, 0.1, 0.2, 0.0);
			}
			if (fights(mob)) {
				if (mob.getTarget() != target) {
					mob.setTarget(target);
				}
				continue;
			}
			if (control.cooldown > 0) {
				control.cooldown--;
			}
			mob.getLookControl().lookAt(target, 30.0F, 30.0F);
			double reach = mob.getWidth() * 2.0 * mob.getWidth() * 2.0 + target.getWidth();
			if (mob.squaredDistanceTo(target) <= reach + 1.0) {
				if (control.cooldown == 0) {
					mob.swingHand(Hand.MAIN_HAND);
					target.damage(mob.getDamageSources().mobAttack(mob), BUTT);
					control.cooldown = BUTT_COOLDOWN;
				}
			} else if (now % 5 == 0) {
				mob.getNavigation().startMovingTo(target, 1.3);
			}
		}
	}

	/** The mobs it holds now (for tests). */
	public static java.util.List<MobEntity> controlled() {
		return new ArrayList<>(CONTROLLED.keySet());
	}
}
