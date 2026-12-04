package com.ccu.addition.mixin.block;

import com.ccu.addition.feature.piston.PistonMonitor;
import com.ccu.addition.feature.piston.PistonResolveContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 把活塞结构解析的失败结果交给 {@link PistonMonitor}。
 *
 * <p>推出在 {@code checkIfExtend} 的 resolve 里判断，拉回在 {@code moveBlocks} 的 resolve 里判断；
 * 记录失败原因需要 {@link PistonResolveContext} 处于 recording 状态。</p>
 */
@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMonitorMixin {

	@Shadow
	@Final
	private boolean isSticky;

	@WrapOperation(
			method = "checkIfExtend",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z")
	)
	private boolean ccu$onPushResolve(PistonStructureResolver resolver, Operation<Boolean> original,
	                                   @Local(argsOnly = true) Level level,
	                                   @Local(argsOnly = true) BlockPos pos,
	                                   @Local(argsOnly = true) BlockState state) {
		PistonResolveContext.startRecording();
		try {
			boolean result = original.call(resolver);
			if (!result && level instanceof ServerLevel serverLevel) {
				PistonMonitor.onFailure(serverLevel, pos, state.getValue(PistonBaseBlock.FACING), true, this.isSticky, resolver);
			}
			return result;
		} finally {
			PistonResolveContext.stopRecording();
		}
	}

	@WrapOperation(
			method = "moveBlocks",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z")
	)
	private boolean ccu$onPullResolve(PistonStructureResolver resolver, Operation<Boolean> original,
	                                  @Local(argsOnly = true) Level level,
	                                  @Local(argsOnly = true) BlockPos pos,
	                                  @Local(argsOnly = true) Direction direction,
	                                  @Local(argsOnly = true) boolean extend) {
		if (extend) {
			return original.call(resolver);
		}
		PistonResolveContext.startRecording();
		try {
			boolean result = original.call(resolver);
			if (!result && level instanceof ServerLevel serverLevel) {
				PistonMonitor.onFailure(serverLevel, pos, direction, false, this.isSticky, resolver);
			}
			return result;
		} finally {
			PistonResolveContext.stopRecording();
		}
	}
}
