package com.ccu.addition.mixin.ai;

import com.ccu.addition.feature.FrogFarm;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.frog.ShootTongue;
import net.minecraft.world.entity.monster.MagmaCube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 蛙明灯农场优化。在原版和定点捕食共用的吞食流程中记录成功吃掉小岩浆怪的时刻。 */
@Mixin(ShootTongue.class)
public abstract class ShootTongueMixin {
	// 原版和定点捕食共用此处。只有出舌前仍存活、被本次吞食击杀的目标才能走到 remove。
	@Inject(method = "eatEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"))
	private void ccu$recordMeal(ServerLevel level, Frog frog, CallbackInfo ci, @Local Entity prey) {
		if (prey instanceof MagmaCube cube && cube.getSize() == 1) {
			((FrogFarm.Participant) frog).ccu$recordMagmaMeal(level.getGameTime());
		}
	}
}
