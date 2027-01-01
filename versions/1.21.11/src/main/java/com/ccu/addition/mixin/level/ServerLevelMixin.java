package com.ccu.addition.mixin.level;

import com.ccu.addition.feature.FrogFarmTargets;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 蛙明灯农场优化。让同一维度的青蛙共用本刻的猎物查询结果，维度刻结束时清空。 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin implements FrogFarmTargets.Provider {
	@Unique private FrogFarmTargets ccu$targets;

	@Override
	public FrogFarmTargets ccu$targets() {
		if (ccu$targets == null) ccu$targets = new FrogFarmTargets();
		return ccu$targets;
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void ccu$clearTargets(CallbackInfo ci) {
		if (ccu$targets != null) ccu$targets.clear();
	}
}
