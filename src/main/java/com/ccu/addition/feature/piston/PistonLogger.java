package com.ccu.addition.feature.piston;

import carpet.logging.Logger;
import carpet.utils.Messenger;
import carpet.utils.Translations;
import com.ccu.addition.CcuServer;
import com.ccu.addition.feature.DimensionIds;
import com.ccu.addition.logger.CcuLoggers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 活塞监测器的日志组装。
 *
 * <p>mixin 只负责在正确的时机调用这里，所有文本、hover、颜色都集中在这个类，
 * 方便和 {@link PistonResolveContext} 的失败原因对接。</p>
 */
public final class PistonLogger {

	/**
	 * 同一活塞的同类失败在这个刻数内只记录一次。
	 *
	 * <p>原版每收到一次邻居更新就调一次 {@code checkIfExtend}，机器里同一个活塞在一刻内被
	 * 更新两次很常见（红石线、多个电源、方块更新链），不去重就会把同一次失败记成两条。</p>
	 */
	private static final int FAILURE_DEDUPE_TICKS = 10;

	private static final Map<String, Burst> RECENT_FAILURES = new HashMap<>();

	/**
	 * 最近一次已记录的失败，用于「同一刻重复」判定。
	 */
	private static final class Burst {
		private long tick;
		private int suppressed;

		private Burst(long tick) {
			this.tick = tick;
		}
	}

	private PistonLogger() {
	}

	/**
	 * @return true 表示这个活塞刚记过同类失败，本次应跳过
	 */
	private static boolean isDuplicateFailure(Level level, BlockPos pistonPos, String kind) {
		long now = level.getGameTime();
		String key = DimensionIds.of(level.dimension()) + "|" + pistonPos.asLong() + "|" + kind;
		Burst burst = RECENT_FAILURES.get(key);
		if (burst != null && now - burst.tick < FAILURE_DEDUPE_TICKS) {
			burst.suppressed++;
			return true;
		}
		RECENT_FAILURES.put(key, new Burst(now));
		if (RECENT_FAILURES.size() > 512) {
			RECENT_FAILURES.entrySet().removeIf(entry -> now - entry.getValue().tick >= FAILURE_DEDUPE_TICKS);
		}
		return false;
	}

	/**
	 * @return logger 已启用且至少有一个在线订阅者
	 */
	public static boolean isActive() {
		if (!CcuLoggers.piston) {
			return false;
		}
		Logger logger = getLogger();
		return logger != null && logger.hasOnlineSubscribers();
	}

	public static Logger getLogger() {
		return carpet.logging.LoggerRegistry.getLogger(CcuLoggers.LOGGER_NAME);
	}

	/**
	 * 记录一次「收回 / 拉回」。
	 *
	 * @param sticky 是否粘性活塞
	 * @param pulled 实际拉回的方块坐标；null 表示没有拉到东西
	 */
	public static void logRetract(Logger logger, Level level, BlockPos pistonPos, Direction direction,
	                              boolean sticky, List<BlockPos> pulled) {
		Block block = sticky ? Blocks.STICKY_PISTON : Blocks.PISTON;
		boolean hasPulled = pulled != null && !pulled.isEmpty();
		Component actionPart;

		if (sticky && hasPulled) {
			MutableComponent hover = Component.empty();
			hover.append(Component.literal(tr("ccu.logger.piston.pulled.blocks", pulled.size())));
			for (BlockPos original : pulled) {
				String name = blockName(level.getBlockState(original));
				BlockPos newPos = original.relative(direction.getOpposite());
				hover.append(Component.literal("\n• " + name + " @ " + original.toShortString()
						+ " → " + newPos.toShortString()));
			}
			actionPart = trComponent("ccu.logger.piston.pull").withStyle(s -> s
					.withColor(ChatFormatting.LIGHT_PURPLE)
					.withHoverEvent(new HoverEvent.ShowText(hover)));
		} else {
			Component hover = trComponent("ccu.logger.piston.no.blocks.moved");
			actionPart = trComponent(sticky ? "ccu.logger.piston.pull" : "ccu.logger.piston.retract")
					.withStyle(s -> s
							.withColor(ChatFormatting.GRAY)
							.withHoverEvent(new HoverEvent.ShowText(hover)));
		}

		logFinal(logger, level, pistonPos, block, actionPart, true);
	}

	/**
	 * 记录一次推出 / 拉回（来自 {@code moveBlocks} 的解析结果）。
	 */
	public static void logMove(Logger logger, Level level, BlockPos pistonPos, Direction direction,
	                           boolean extend, boolean sticky, List<BlockPos> toPush, List<BlockPos> toDestroy) {
		if (!extend) {
			logRetract(logger, level, pistonPos, direction, sticky, toPush);
			return;
		}

		Block block = level.getBlockState(pistonPos).getBlock();
		Component actionPart;
		if (!toPush.isEmpty() || !toDestroy.isEmpty()) {
			MutableComponent hover = Component.empty();
			if (!toPush.isEmpty()) {
				hover.append(Component.literal(tr("ccu.logger.piston.pushed.blocks", toPush.size())));
				for (BlockPos original : toPush) {
					String name = blockName(level.getBlockState(original));
					BlockPos newPos = original.relative(direction);
					hover.append(Component.literal("\n• " + name + " @ " + original.toShortString()
							+ " → " + newPos.toShortString()));
				}
			}
			if (!toDestroy.isEmpty()) {
				if (!toPush.isEmpty()) {
					hover.append("\n");
				}
				hover.append(Component.literal(tr("ccu.logger.piston.destroyed.blocks", toDestroy.size())));
				for (BlockPos original : toDestroy) {
					String name = blockName(level.getBlockState(original));
					hover.append(Component.literal("\n• " + name + " @ " + original.toShortString()));
				}
			}
			actionPart = trComponent("ccu.logger.piston.push").withStyle(s -> s
					.withColor(ChatFormatting.AQUA)
					.withHoverEvent(new HoverEvent.ShowText(hover)));
		} else {
			Component hover = trComponent("ccu.logger.piston.no.blocks.moved");
			actionPart = trComponent("ccu.logger.piston.push").withStyle(s -> s
					.withColor(ChatFormatting.GRAY)
					.withHoverEvent(new HoverEvent.ShowText(hover)));
		}

		logFinal(logger, level, pistonPos, block, actionPart, true);
	}

	/**
	 * 记录一次解析失败。
	 *
	 * @param extend true = 推出失败，false = 拉回失败
	 */
	public static void logFailure(Logger logger, Level level, BlockPos pistonPos, boolean extend, boolean sticky) {
		if (isDuplicateFailure(level, pistonPos, extend ? "push_failed" : "pull_failed")) {
			CcuServer.debug("活塞监测器：%s @ %s 的同类失败在 %d 刻内重复，已合并",
					extend ? "推出" : "拉回", pistonPos.toShortString(), FAILURE_DEDUPE_TICKS);
			return;
		}
		PistonResolveContext.FailureReason reason = PistonResolveContext.getFailureReason();
		MutableComponent hover = Component.empty();
		if (reason != null) {
			if (reason.type == PistonResolveContext.FailureType.TOO_MANY_BLOCKS) {
				String action = Translations.tr(extend ? "ccu.logger.piston.push" : "ccu.logger.piston.pull",
						extend ? "推出" : "拉回");
				hover.append(Component.literal(tr("ccu.logger.piston.failure.too_many_blocks",
						action, carpet.CarpetSettings.pushLimit)));
			} else if (reason.type == PistonResolveContext.FailureType.UNPUSHABLE_BLOCK && reason.blockPos != null) {
				BlockState state = level.getBlockState(reason.blockPos);
				if (state.is(Blocks.MOVING_PISTON)) {
					// 活塞动画中的临时方块，不报
					return;
				}
				hover.append(trComponent("ccu.logger.piston.failure.unpushable_block"))
						.append(Component.literal("\n• " + blockName(state) + " @ " + reason.blockPos.toShortString()));
			} else {
				hover.append(trComponent("ccu.logger.piston.failure.unknown"));
			}
		} else {
			hover.append(trComponent("ccu.logger.piston.failure.unknown"));
		}

		CcuServer.debug("活塞监测器：失败原因=%s pos=%s", reason == null ? "null" : reason.type,
				reason == null || reason.blockPos == null ? "-" : reason.blockPos.toShortString());

		Block block = extend
				? level.getBlockState(pistonPos).getBlock()
				: (sticky ? Blocks.STICKY_PISTON : Blocks.PISTON);
		Component failPart = trComponent(extend ? "ccu.logger.piston.push.failed" : "ccu.logger.piston.pull.failed")
				.withStyle(s -> s
						.withColor(ChatFormatting.RED)
						.withHoverEvent(new HoverEvent.ShowText(hover)));

		logFinal(logger, level, pistonPos, block, failPart, false);
	}

	private static void logFinal(Logger logger, Level level, BlockPos pistonPos, Block block,
	                             Component actionPart, boolean success) {
		Component pistonPart = pistonPart(level, pistonPos, block);
		String punctuation = Translations.tr("ccu.logger.piston.action.punctuation", "。");
		Component line;
		if (success) {
			// "w " 本身已经带一个空格，这里只补结尾的空格，避免出现两个空格
			String verb = Translations.tr("ccu.logger.piston.action.performed", "执行了") + " ";
			line = Messenger.c("w ", pistonPart, "w " + verb, actionPart, "w " + punctuation);
		} else {
			line = Messenger.c("w ", pistonPart, " ", actionPart, "w " + punctuation);
		}
		CcuServer.debug("活塞监测器：%s", line.getString());
		logger.log(() -> new Component[]{line});
	}

	/**
	 * {@code [活塞名]}，hover 显示维度/坐标，点击复制坐标。
	 */
	private static Component pistonPart(Level level, BlockPos pos, Block block) {
		String dimension = DimensionIds.of(level.dimension());
		Component hover = Component.literal(tr("ccu.logger.piston.hover.dimension", dimension))
				.append("\n")
				.append(Component.literal(tr("ccu.logger.piston.hover.position", pos.toShortString())));

		return Component.literal("[")
				.append(block.getName())
				.append("] ")
				.withStyle(s -> s
						.withHoverEvent(new HoverEvent.ShowText(hover))
						.withClickEvent(new ClickEvent.CopyToClipboard(
								pos.getX() + " " + pos.getY() + " " + pos.getZ())));
	}

	private static String blockName(BlockState state) {
		try {
			return state.getBlock().getName().getString();
		} catch (Throwable e) {
			return state.getBlock().getDescriptionId();
		}
	}

	private static MutableComponent trComponent(String key) {
		String value = Translations.tr(key, key);
		return Component.literal(value == null ? key : value);
	}

	private static String tr(String key, Object... args) {
		String pattern = Translations.tr(key, key);
		if (pattern == null) {
			return key;
		}
		try {
			return String.format(pattern, args);
		} catch (Exception e) {
			return pattern;
		}
	}
}
