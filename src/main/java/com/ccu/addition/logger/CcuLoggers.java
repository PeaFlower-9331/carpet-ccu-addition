package com.ccu.addition.logger;

import carpet.logging.Logger;
import carpet.logging.LoggerRegistry;
import com.ccu.addition.CcuServer;

/**
 * 本模组的 Carpet logger 注册。
 *
 * <p>Carpet 的 logger 由「public static boolean 字段 + {@link LoggerRegistry}」组成：
 * 字段的 true/false 表示是否启用，Carpet 通过反射切换；{@link Logger} 负责订阅列表与输出。</p>
 */
public final class CcuLoggers {

	/**
	 * logger 名：{@code /log pistonMonitor}。
	 *
	 * <p>想改命令里的名字时只改这一处，再同步 README 与语言文件即可。</p>
	 */
	public static final String LOGGER_NAME = "pistonMonitor";

	/**
	 * 活塞监测器开关：{@code /log pistonMonitor} 订阅后，活塞的推出 / 拉回 / 收回与失败原因
	 * 会显示在订阅者的快捷栏上方。
	 */
	public static boolean piston = false;

	private CcuLoggers() {
	}

	/**
	 * 注册全部 logger，由 {@code CcuServer#registerLoggers()} 调用。
	 */
	public static void register() {
		try {
			LoggerRegistry.registerLogger(LOGGER_NAME,
					new Logger(CcuLoggers.class.getField("piston"), LOGGER_NAME, null, null, false));
		} catch (Throwable e) {
			// logger 是可选功能，注册失败只记日志，不要影响服务器启动
			CcuServer.LOGGER.error("注册活塞监测器失败", e);
		}
	}
}
