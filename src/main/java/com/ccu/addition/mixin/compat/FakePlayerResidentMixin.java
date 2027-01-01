package com.ccu.addition.mixin.compat;

import com.ccu.addition.feature.RejoinState;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** 只标记 GCA 从 residents.json 恢复的这一批，普通 /bot 召唤不参与。 */
@Pseudo
@Mixin(targets = "dev.dubhe.gugle.carpet.tools.player.FakePlayerResident", remap = false)
public abstract class FakePlayerResidentMixin {
	@WrapMethod(method = "load", require = 0, remap = false)
	private void ccu$loadResidents(Operation<Void> original) {
		RejoinState.runResident(() -> original.call());
	}
}
