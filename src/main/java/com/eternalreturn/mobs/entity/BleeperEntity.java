package com.eternalreturn.mobs.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.world.World;

/**
 * The Bleeper: a tall blue creeper of the End. It hisses and blows up as a creeper does (the same blast, which breaks
 * blocks when mobGriefing is on, twice as big when charged by lightning), but the blast doesn't hurt it and it lives
 * on: it then rests REST ticks, unable to light its fuse, and goes for you again. No explosion hurts it. It drops TNT
 * (loot table eternalreturn:entities/bleeper). Lit with flint and steel, it blows once and is then itself again.
 */
public class BleeperEntity extends CreeperEntity {
	/** Ticks after a blast before it can light its fuse again. */
	public static final int REST = 100;
	private static final int RADIUS = 3;
	private int rest;
	/** It was lit with flint and steel and has blown since: the flag vanilla keeps for that no longer counts. */
	private boolean litSpent;
	private int fuse = 30;
	private int blasts;

	public BleeperEntity(EntityType<? extends CreeperEntity> type, World world) {
		super(type, world);
	}

	public static net.minecraft.entity.attribute.DefaultAttributeContainer.Builder createBleeperAttributes() {
		return HostileEntity.createHostileAttributes().add(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
				.add(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MAX_HEALTH, 30.0);
	}

	@Override
	public void tick() {
		if (!this.getWorld().isClient && this.isAlive()) {
			if (this.rest > 0) {
				this.rest--;
				super.setFuseSpeed(-1);
			} else {
				int speed = this.isIgnited() ? 1 : this.getFuseSpeed();
				// CreeperEntity.tick adds the fuse speed and explodes (and vanishes) at the fuse's end: blow here instead,
				// a tick before it would, and wind the fuse back so vanilla's never gets there.
				if (speed > 0 && this.fuseTicks() + speed >= this.fuse) {
					this.blast();
				}
			}
		}
		super.tick();
	}

	/** How far the fuse has burned, in ticks (CreeperEntity keeps the count to itself, and shows it as a fraction). */
	private int fuseTicks() {
		return Math.round(this.getClientFuseTime(1.0F) * (this.fuse - 2));
	}

	private void blast() {
		float size = RADIUS * (this.shouldRenderOverlay() ? 2.0F : 1.0F);
		// The bleeper itself is left out of the explosion's entities (it is the explosion's source).
		this.getWorld().createExplosion(this, this.getX(), this.getY(), this.getZ(), size, World.ExplosionSourceType.MOB);
		if (super.isIgnited()) {
			this.litSpent = true;
		}
		this.rest = REST;
		this.blasts++;
		super.setFuseSpeed(-1);
	}

	@Override
	public void setFuseSpeed(int fuseSpeed) {
		super.setFuseSpeed(this.rest > 0 ? -1 : fuseSpeed);
	}

	@Override
	public boolean isIgnited() {
		return super.isIgnited() && !this.litSpent && this.rest == 0;
	}

	/** Ticks of rest left after its last blast (0 when it can blow again). */
	public int getRest() {
		return this.rest;
	}

	/** How many times it has blown up. */
	public int getBlasts() {
		return this.blasts;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return source.isIn(DamageTypeTags.IS_EXPLOSION) || super.isInvulnerableTo(source);
	}

	@Override
	public float getSoundPitch() {
		return super.getSoundPitch() * 0.75F;
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putInt("BleeperRest", this.rest);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.rest = nbt.getInt("BleeperRest");
		if (nbt.contains("Fuse", 99)) {
			this.fuse = nbt.getShort("Fuse");
		}
	}
}
