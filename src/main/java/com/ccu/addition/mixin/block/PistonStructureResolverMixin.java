package com.ccu.addition.mixin.block;

import carpet.CarpetSettings;
import com.ccu.addition.feature.piston.PistonMonitor;
import com.ccu.addition.feature.piston.PistonResolveContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 活塞监测器：从原版结构解析器里收集「为什么推不动」。
 *
 * <p>{@code resolve()} 只返回 boolean，这里在解析窗口内记录：</p>
 * <ul>
 *     <li>第一个 {@code isPushable == false} 的坐标（不可推方块）；</li>
 *     <li>{@code addBlockLine} 因 {@code toPush.size() >= pushLimit} 返回 false（超过上限）。</li>
 * </ul>
 */
@Mixin(PistonStructureResolver.class)
public abstract class PistonStructureResolverMixin {

	@Shadow
	@Final
	private List<BlockPos> toPush;

	/**
	 * 本次解析里第一个推不动的方块。ThreadLocal 保证并发/嵌套解析互不污染。
	 */
	@Unique
	private static final ThreadLocal<BlockPos> CCU_FIRST_FAILED = new ThreadLocal<>();

	/**
	 * 本次 resolve 里 {@code addBranchingBlocks} 是否失败过。
	 *
	 * <p>拉回超限时失败点常常在分支扩散里，而且此时 {@code toPush} 已经被清空，
	 * 单看列表长度抓不到，只能靠这个标记。</p>
	 */
	@Unique
	private static final ThreadLocal<Boolean> CCU_BRANCHING_FAILED = ThreadLocal.withInitial(() -> false);

	@WrapOperation(
			method = {"resolve", "addBlockLine", "addBranchingBlocks"},
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/block/piston/PistonBaseBlock;isPushable"
							+ "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;"
							+ "Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Z"
							+ "Lnet/minecraft/core/Direction;)Z"
			)
	)
	private boolean ccu$recordUnpushable(BlockState state, Level level, BlockPos pos,
	                                     Direction direction, boolean allowDestroy, Direction pistonDirection,
	                                     Operation<Boolean> original) {
		boolean result = original.call(state, level, pos, direction, allowDestroy, pistonDirection);
		if (!PistonMonitor.isEnabled()) {
			return result;
		}
		if (PistonResolveContext.isRecording() && !result && CCU_FIRST_FAILED.get() == null) {
			CCU_FIRST_FAILED.set(pos);
		}
		return result;
	}

	@Inject(method = "resolve", at = @At("RETURN"))
	private void ccu$finishRecording(CallbackInfoReturnable<Boolean> cir) {
		if (PistonMonitor.isEnabled() && PistonResolveContext.isRecording()) {
			if (!cir.getReturnValueZ() && PistonResolveContext.getFailureReason() == null) {
				BlockPos failed = CCU_FIRST_FAILED.get();
				if (failed != null) {
					PistonResolveContext.setFailureReason(new PistonResolveContext.FailureReason(
							PistonResolveContext.FailureType.UNPUSHABLE_BLOCK, failed));
				} else if (CCU_BRANCHING_FAILED.get() || this.toPush.size() >= CarpetSettings.pushLimit) {
					// 拉回超限时失败点常在 addBranchingBlocks 里，此时 toPush 可能已经清空；
					// 没有具体失败方块 + 分支失败，按超上限处理
					PistonResolveContext.setFailureReason(new PistonResolveContext.FailureReason(
							PistonResolveContext.FailureType.TOO_MANY_BLOCKS));
				}
			}
		}
		CCU_FIRST_FAILED.remove();
		CCU_BRANCHING_FAILED.remove();
	}

	/**
	 * 分支扩散（粘液块把相邻方块带进链条）也可能因为超限失败，这里补一个采集点。
	 */
	@Inject(method = "addBranchingBlocks", at = @At("RETURN"))
	private void ccu$recordBranchingTooMany(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (!PistonMonitor.isEnabled() || !PistonResolveContext.isRecording()) {
			return;
		}
		if (!cir.getReturnValueZ() && this.toPush.size() >= CarpetSettings.pushLimit) {
			PistonResolveContext.setFailureReason(new PistonResolveContext.FailureReason(
					PistonResolveContext.FailureType.TOO_MANY_BLOCKS));
		}
	}

	@Inject(method = "addBlockLine", at = @At("RETURN"))
	private void ccu$recordTooManyBlocks(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
		if (!PistonMonitor.isEnabled() || !PistonResolveContext.isRecording()) {
			return;
		}
		if (!cir.getReturnValueZ()) {
			CCU_BRANCHING_FAILED.set(true);
			if (this.toPush.size() >= CarpetSettings.pushLimit) {
				PistonResolveContext.setFailureReason(new PistonResolveContext.FailureReason(
						PistonResolveContext.FailureType.TOO_MANY_BLOCKS));
			}
		}
	}
}
