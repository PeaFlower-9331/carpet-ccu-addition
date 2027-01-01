package com.ccu.addition.feature;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.frog.ShootTongue;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;

/** 仅在青蛙密集时存在，不写入存档。 */
public final class FrogFarm {
	private static final int NEIGHBORS = 5;
	private static final int RADIUS = 8;
	private static final int CHECK_INTERVAL = 20;
	public static final int MEAL_WINDOW = 5 * 60 * 20;
	// 第 0 刻出舌，第 7 刻原版 ShootTongue 造成伤害。下一轮再分配猎物。
	public static final int SCAN_INTERVAL = ShootTongue.CATCH_ANIMATION_DURATION + 2;

	public interface Participant {
		boolean ccu$inFrogFarm();
		void ccu$recordMagmaMeal(long gameTime);
	}

	private StationaryTongue tongue;
	private MagmaCube prey;

	public static boolean shouldCheck(Frog frog) {
		return frog.tickCount <= 1 || (frog.tickCount + frog.getId()) % CHECK_INTERVAL == 0;
	}

	public static boolean crowded(ServerLevel level, Frog frog) {
		var neighbors = new ArrayList<Frog>(NEIGHBORS);
		level.getEntities(EntityType.FROG, frog.getBoundingBox().inflate(RADIUS),
				other -> other != frog && other.isAlive() && frog.distanceToSqr(other) <= RADIUS * RADIUS,
				neighbors, NEIGHBORS);
		return neighbors.size() == NEIGHBORS;
	}

	public FrogFarm(ServerLevel level, Frog frog) {
		Brain<Frog> brain = frog.getBrain();
		brain.stopAll(level, frog);
		// 只清理中断的行为和传感器缓存，保留怀孕等持久记忆。
		brain.eraseMemory(MemoryModuleType.BREED_TARGET);
		brain.eraseMemory(MemoryModuleType.IS_PANICKING);
		brain.eraseMemory(MemoryModuleType.HURT_BY);
		brain.eraseMemory(MemoryModuleType.HURT_BY_ENTITY);
		brain.eraseMemory(MemoryModuleType.IS_TEMPTED);
		brain.eraseMemory(MemoryModuleType.TEMPTING_PLAYER);
		brain.eraseMemory(MemoryModuleType.NEAREST_LIVING_ENTITIES);
		brain.eraseMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES);
		brain.eraseMemory(MemoryModuleType.NEAREST_ATTACKABLE);
		brain.eraseMemory(MemoryModuleType.LONG_JUMP_MID_JUMP);
		brain.eraseMemory(MemoryModuleType.PATH);
		brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
		brain.eraseMemory(MemoryModuleType.WALK_TARGET);
		brain.eraseMemory(MemoryModuleType.LOOK_TARGET);
		brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
		brain.useDefaultActivity();
		frog.getNavigation().stop();
		frog.getSensing().tick();
		frog.setDiscardFriction(false);
		frog.setJumping(false);
		frog.setSpeed(0);
		frog.setXxa(0);
		frog.setYya(0);
		frog.setZza(0);
		frog.eraseTongueTarget();
		frog.setPose(Pose.STANDING);
	}

	public void tick(ServerLevel level, Frog frog, boolean freeze) {
		if (freeze) {
			// 跳过 baseTick 也要允许连续受击，不能永久保留无敌帧或累积击退。
			if (frog.invulnerableTime > 0) frog.invulnerableTime--;
			if (frog.hurtTime > 0) frog.hurtTime--;
			if (frog.getDeltaMovement() != Vec3.ZERO) frog.setDeltaMovement(Vec3.ZERO);
		}

		long now = level.getGameTime();
		if (prey != null && (!prey.isAlive() || prey.level() != level || prey.getSize() != 1
				|| frog.getTarget() != prey)) {
			stop(level, frog);
		}
		if (prey == null) {
			if (now % SCAN_INTERVAL != 0) return;
			prey = ((FrogFarmTargets.Provider) level).ccu$targets().claim(level, frog);
			if (prey == null) return;
			if (tongue == null) tongue = new StationaryTongue();
			frog.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, prey);
			if (!tongue.tryStart(level, frog, now)) {
				stop(level, frog);
				return;
			}
			frog.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
			frog.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
		}
		tongue.tickOrStop(level, frog, now);
		if (tongue.getStatus() == Behavior.Status.STOPPED) prey = null;
	}

	public void stop(ServerLevel level, Frog frog) {
		if (prey != null) {
			tongue.doStop(level, frog, level.getGameTime());
			prey = null;
		}
	}

	/** 猎物已在舌头范围内且可见，跳过原版的 createPath，沿用原版拉取、伤害和掉落。 */
	private static final class StationaryTongue extends ShootTongue {
		StationaryTongue() {
			super(SoundEvents.FROG_TONGUE, SoundEvents.FROG_EAT);
		}

		@Override
		protected boolean checkExtraStartConditions(ServerLevel level, Frog frog) {
			return true;
		}
	}
}
