package com.ccu.addition.mixin.entity;

import com.ccu.addition.CcuRules;
import com.ccu.addition.CcuRules.FrogFarmMode;
import com.ccu.addition.feature.FrogFarm;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 蛙明灯农场优化。按最近进食时间和邻蛙数量切换模式，保存进食时间，冻结档跳过常规实体刻。 */
@Mixin(Frog.class)
public abstract class FrogMixin implements FrogFarm.Participant {
	@Unique private static final String CCU_MEAL_KEY = "ccu:last_small_magma_cube_meal";
	@Unique private long ccu$lastMeal = -1L;
	@Unique private FrogFarm ccu$farm;

	@Override
	public boolean ccu$inFrogFarm() {
		return ccu$farm != null;
	}

	@Override
	public void ccu$recordMagmaMeal(long gameTime) {
		ccu$lastMeal = gameTime;
	}

	@Unique
	private boolean ccu$recentMeal(long now) {
		return ccu$lastMeal >= 0 && now >= ccu$lastMeal && now - ccu$lastMeal < FrogFarm.MEAL_WINDOW;
	}

	// 用世界游戏刻，区块卸载期间照常计时，冻结实体也不会暂停倒计时。
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void ccu$saveMeal(ValueOutput output, CallbackInfo ci) {
		Frog frog = (Frog) (Object) this;
		if (ccu$recentMeal(frog.level().getGameTime())) output.putLong(CCU_MEAL_KEY, ccu$lastMeal);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void ccu$loadMeal(ValueInput input, CallbackInfo ci) {
		ccu$lastMeal = input.getLongOr(CCU_MEAL_KEY, -1L);
	}

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void ccu$tickFarm(CallbackInfo ci) {
		FrogFarmMode mode = CcuRules.frogFarmOptimization;
		if (mode == FrogFarmMode.OFF && ccu$farm == null) return;
		Frog frog = (Frog) (Object) this;
		if (!(frog.level() instanceof ServerLevel level)) return;

		long now = level.getGameTime();
		boolean eligible = mode != FrogFarmMode.OFF && ccu$recentMeal(now) && frog.isAlive() && !frog.isNoAi();
		// 首次吞食后的下一刻立即检查，此后每 20 刻错峰复查密度。过期不等复查。
		if (eligible && (FrogFarm.shouldCheck(frog) || (ccu$farm == null && now - ccu$lastMeal == 1))) {
			eligible = FrogFarm.crowded(level, frog);
			if (eligible && ccu$farm == null) ccu$farm = new FrogFarm(level, frog);
		}
		if (ccu$farm == null) return;
		if (!eligible) {
			ccu$farm.stop(level, frog);
			ccu$farm = null;
			return;
		}
		boolean freeze = mode == FrogFarmMode.FREEZE;
		ccu$farm.tick(level, frog, freeze);
		if (freeze) ci.cancel();
	}
}
