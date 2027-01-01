package com.ccu.addition.mixin.entity;

import com.ccu.addition.feature.FrogFarm;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 蛙明灯农场优化。只为已进入优化状态的青蛙跳过服务端 AI，其他生物照常运行。 */
@Mixin(Mob.class)
public abstract class MobMixin {
	// serverAiStep 是 final，青蛙不能重写。只拦截已进入农场的青蛙。
	@Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
	private void ccu$skipFarmAi(CallbackInfo ci) {
		if (this instanceof FrogFarm.Participant frog && frog.ccu$inFrogFarm()) ci.cancel();
	}
}
