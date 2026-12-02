package com.ccu.addition.feature.piston;

import net.minecraft.core.BlockPos;

/**
 * 活塞结构解析的失败上下文。
 *
 * <p>原版 {@code PistonStructureResolver.resolve()} 只返回 true/false，不告诉调用方「为什么失败」。
 * 这里用 ThreadLocal 在一次 resolve 的窗口内记录原因，供日志侧读取：</p>
 *
 * <ul>
 *     <li>{@link #startRecording()} 在 resolve 前打开窗口；</li>
 *     <li>解析器 mixin 在窗口内把「第一个推不动的方块」或「超过推动上限」写进来；</li>
 *     <li>{@link #stopRecording()} 在 finally 里清理，避免污染下一次解析。</li>
 * </ul>
 */
public final class PistonResolveContext {

	private static final ThreadLocal<Boolean> RECORDING = ThreadLocal.withInitial(() -> false);
	private static final ThreadLocal<FailureReason> FAILURE_REASON = new ThreadLocal<>();

	private PistonResolveContext() {
	}

	public static void startRecording() {
		RECORDING.set(true);
	}

	public static void stopRecording() {
		RECORDING.set(false);
		FAILURE_REASON.remove();
	}

	public static boolean isRecording() {
		return RECORDING.get();
	}

	public static void setFailureReason(FailureReason reason) {
		if (isRecording()) {
			FAILURE_REASON.set(reason);
		}
	}

	public static FailureReason getFailureReason() {
		return FAILURE_REASON.get();
	}

	public enum FailureType {
		TOO_MANY_BLOCKS,
		UNPUSHABLE_BLOCK,
		UNKNOWN
	}

	public static final class FailureReason {
		public final FailureType type;
		public final BlockPos blockPos;

		public FailureReason(FailureType type) {
			this(type, null);
		}

		public FailureReason(FailureType type, BlockPos blockPos) {
			this.type = type;
			this.blockPos = blockPos;
		}
	}
}
