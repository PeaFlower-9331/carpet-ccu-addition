package com.ccu.addition.mixin.block;

import com.ccu.addition.feature.piston.PistonLogger;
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
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 活塞监测器：拦截活塞的收回 / 推出 / 拉回与解析失败。
 *
 * <p>日志文本与 hover 在 {@link PistonLogger} 里组装；这里只负责在正确的时机调用。</p>
 *
 * <p>与 {@code Nightmarish} 的 {@code PistonBaseBlockMixin} 是两个独立的 mixin，
 * 都混入 {@link PistonBaseBlock}，互不影响。</p>
 */
@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockLogMixin {

	@Shadow
	@Final
	private boolean isSticky;

	/**
	 * 普通活塞收回：不会走 {@code moveBlocks}，在事件入口直接补一条。
	 * 事件 id 0 = 伸出，1/2 = 收回。
	 */
	@Inject(method = "triggerEvent", at = @At("HEAD"))
	private void ccu$logNonStickyRetract(BlockState state, Level level, BlockPos pos, int eventId, int eventParam,
	                                    CallbackInfoReturnable<Boolean> cir) {
		if (level.isClientSide() || eventId == 0 || this.isSticky || !PistonLogger.isActive()) {
			return;
		}
		Direction direction = state.getValue(PistonBaseBlock.FACING);
		PistonLogger.logRetract(PistonLogger.getLogger(), level, pos, direction, false, null);
	}

	/**
	 * 粘性活塞收回但前方没有可拉回的方块时，原版走 {@code removeBlock} 分支，
	 * 不会调用 {@code moveBlocks}；在这里补一条「拉回但没有方块移动」。
	 */
	@Inject(
			method = "triggerEvent",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z")
	)
	private void ccu$logStickyRetract(BlockState state, Level level, BlockPos pos, int eventId, int eventParam,
	                                  CallbackInfoReturnable<Boolean> cir, @Local Direction direction) {
		if (level.isClientSide() || !this.isSticky || !PistonLogger.isActive()) {
			return;
		}
		PistonLogger.logRetract(PistonLogger.getLogger(), level, pos, direction, true, null);
	}

	/**
	 * 推出 / 拉回成功后的日志。原版在 {@code moveBlocks} 里先 resolve、再取列表，
	 * 这里在第一次 {@code List.size()} 时介入，此时列表已经算好。
	 */
	@Inject(
			method = "moveBlocks",
			at = @At(value = "INVOKE", target = "Ljava/util/List;size()I", ordinal = 0)
	)
	private void ccu$logMove(Level level, BlockPos pos, Direction direction, boolean extend,
	                         CallbackInfoReturnable<Boolean> cir, @Local PistonStructureResolver resolver) {
		if (!(level instanceof ServerLevel) || !PistonLogger.isActive()) {
			return;
		}
		PistonLogger.logMove(PistonLogger.getLogger(), level, pos, direction, extend, this.isSticky,
				resolver.getToPush(), resolver.getToDestroy());
	}

	/**
	 * 推出前的可行性检查失败（被不可推方块挡住 / 超过推动上限）。
	 */
	@WrapOperation(
			method = "checkIfExtend",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z")
	)
	private boolean ccu$logPushFailure(PistonStructureResolver resolver, Operation<Boolean> original,
	                                  @Local(argsOnly = true) Level level,
	                                  @Local(argsOnly = true) BlockPos pos) {
		PistonResolveContext.startRecording();
		try {
			boolean result = original.call(resolver);
			if (!result && !level.isClientSide() && PistonLogger.isActive()) {
				PistonLogger.logFailure(PistonLogger.getLogger(), level, pos, true, this.isSticky);
			}
			return result;
		} finally {
			PistonResolveContext.stopRecording();
		}
	}

	/**
	 * 拉回时的解析失败（{@code moveBlocks(..., false)} 内部的 resolve）。
	 */
	@WrapOperation(
			method = "moveBlocks",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z")
	)
	private boolean ccu$logPullFailure(PistonStructureResolver resolver, Operation<Boolean> original,
	                                  @Local(argsOnly = true) Level level,
	                                  @Local(argsOnly = true) BlockPos pos,
	                                  @Local(argsOnly = true) boolean extend) {
		if (extend || level.isClientSide() || !PistonLogger.isActive()) {
			return original.call(resolver);
		}
		PistonResolveContext.startRecording();
		try {
			boolean result = original.call(resolver);
			if (!result) {
				PistonLogger.logFailure(PistonLogger.getLogger(), level, pos, false, this.isSticky);
			}
			return result;
		} finally {
			PistonResolveContext.stopRecording();
		}
	}
}
