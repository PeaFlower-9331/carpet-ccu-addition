package com.ccu.addition;

import carpet.CarpetExtension;
import carpet.CarpetServer;
import carpet.utils.Translations;
import carpet.patches.EntityPlayerMPFake;
import com.ccu.addition.command.Attachment;
import com.ccu.addition.command.BatchPlayerActionCommand;
import com.ccu.addition.command.LoadRangeCommand;
import com.ccu.addition.feature.FakePlayerChunkLoader;
import com.ccu.addition.feature.FakePlayerJoinControl;
import com.ccu.addition.feature.FakePlayerRideRestore;
import com.ccu.addition.feature.FakePlayerSpawnPreloader;
import com.ccu.addition.feature.PreloadStatus;
import com.ccu.addition.feature.ItemChunkLoader;
import com.ccu.addition.feature.MinecartChunkLoader;
import com.ccu.addition.feature.NightmarishBlockStore;
import com.ccu.addition.feature.onebot.OneBotServer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * Carpet 扩展实现。
 *
 * <p>实现 {@link CarpetExtension} 并调用 {@link CarpetServer#manageExtension(CarpetExtension)}
 * 之后，Carpet 会在服务器生命周期的相应节点回调下面这些方法。</p>
 *
 * <p>注意：1.21.11 分支里 Carpet 的扩展接口位于 {@code carpet.CarpetExtension}
 * （更早的版本是 {@code carpet.api.CarpetExtension}），移植到旧版本时这里的 import 需要跟着改。</p>
 */
public class CcuServer implements CarpetExtension {

	public static final Logger LOGGER = LoggerFactory.getLogger("CarpetCCU");

	private static final CcuServer INSTANCE = new CcuServer();

	/**
	 * 批量动作是否已成功并入 Carpet Org 的批量命令（避免每刻重复尝试）。
	 */
	private boolean commandsAttached = false;

	/**
	 * 加载范围是否已并入 Carpet 的 /player 命令。
	 */
	private boolean loadRangeAttached = false;


	/**
	 * 挂载重试间隔（刻）与次数上限：命令树可能比 onServerLoaded 晚建好，
	 * 每 10 刻重试一次，最多 40 次（约 20 秒），避免没装 Carpet Org 时一直扫命令树。
	 */
	private static final int ATTACH_RETRY_INTERVAL = 10;
	private static final int MAX_ATTACH_ATTEMPTS = 40;

	private int attachAttempts = 0;

	private CcuServer() {
	}

	public static void init() {
		CarpetServer.manageExtension(INSTANCE);
		debug("扩展已注册到 Carpet");
	}

	// ---------------------------------------------------------------- 生命周期

	@Override
	public void onGameStarted() {
		// 把本模组的规则解析进 /carpet
		CcuRuleRegistrar.init();
		LOGGER.info("Carpet CCU Addition {}：已注册 {} 条规则", CcuMod.getVersion(), countRules());
	}

	@Override
	public void onServerLoaded(MinecraftServer server) {
		debug("服务器已加载");
		attachAttempts = 0;
		// 先挂 /player <名字> load，再把 /player 的动作整棵复制到 Carpet Org 的批量命令下：
		// 顺序反了会漏掉 load 这个动作
		attachCommands(server);
		// 读取假人加载范围配置（按名字保存，重新召唤后依然生效）
		FakePlayerChunkLoader.load();
		// 读取上次没复原完的透明试炼方块
		NightmarishBlockStore.load(server);
		// OneBot WebSocket 服务端（规则开启时启动）
		OneBotServer.tick();
		// 读取矿车锚点：重启后先把这些矿车所在区块加载起来，否则扫不到实体、加载器会一直空转
		MinecartChunkLoader.loadAnchors(server);
	}

	@Override
	public void onServerLoadedWorlds(MinecraftServer server) {
		debug("世界已加载");
		// 世界都加载完了命令树肯定已建好，没挂上的话再兜底一次
		if (!commandsAttached || !loadRangeAttached) {
			attachCommands(server);
		}
	}

	@Override
	public void onTick(MinecraftServer server) {
		// 每游戏刻最先执行一次。后续按刻处理的功能写在这里，
		// 注意它每 tick 都会跑，不要在这里做重活。
		if ((!commandsAttached || !loadRangeAttached)
				&& attachAttempts < MAX_ATTACH_ATTEMPTS
				&& server.getTickCount() % ATTACH_RETRY_INTERVAL == 0) {
			// 命令树可能晚于 onServerLoaded 建好，每 10 刻兜底重试一次
			attachAttempts++;
			attachCommands(server);
		}
		// 假人加载范围：按配置给假人所在区块强制补票（内部每 20 刻一次）
		FakePlayerChunkLoader.tick(server);
		PreloadStatus.tick(server);
		// 假人重新上线后回到原来的载具（GCA 假人驻留 / TIS rejoin）
		FakePlayerRideRestore.tick(server);
		// 透明试炼方块：等活塞走开后把方块放回去
		NightmarishBlockStore.tick(server);
		// OneBot 服务端：每 20 刻检查开关与端口
		if (server.getTickCount() % 20 == 0) {
			OneBotServer.tick();
		}
		// 矿车加载器：每 5 秒给符合条件的矿车续一次加载票
		MinecartChunkLoader.tick(server);
		// 掉落物加载器：重命名过的掉落物每 5 秒给周围 3×3 区块挂票
		ItemChunkLoader.tick(server);
	}

	@Override
	public void onPlayerLoggedIn(ServerPlayer player) {
		debug("玩家登录：%s", player.getScoreboardName());
		// 假人重新上线（GCA 假人驻留 / TIS rejoin）后回到原来的载具
		FakePlayerRideRestore.onLogin(player);
		// 有些附属会在开服后重建 /playerManager 命令树，把批量动作覆盖掉；
		// 真人登录时复查一次并单独给他重发命令树，保证 Tab 补全里能看到 use 这些动作
		if (!(player instanceof EntityPlayerMPFake) && player.level().getServer() != null) {
			refreshCommandsFor(player.level().getServer(), player);
		}
	}

	/**
	 * 登录时复查挂载并只给该玩家重发命令树（不打扰其他在线玩家）。
	 */
	private void refreshCommandsFor(MinecraftServer server, ServerPlayer player) {
		if (!updateCommands(server)) {
			return;
		}
		try {
			server.getCommands().sendCommands(player);
		} catch (Throwable e) {
			LOGGER.warn("给 {} 重发命令树失败", player.getScoreboardName(), e);
		}
	}

	@Override
	public void onPlayerLoggedOut(ServerPlayer player) {
		debug("玩家登出：%s", player.getScoreboardName());
		// 只清记录，票等它自己过期：撤票会连带删掉别的假人共享的那条
		FakePlayerChunkLoader.forget(player.getUUID());
		FakePlayerRideRestore.forget(player.getUUID());
		PreloadStatus.forget(player);
	}

	@Override
	public void onServerClosed(MinecraftServer server) {
		debug("服务器关闭");
		// 关服前把矿车锚点落盘，避免最后几轮的变更丢失
		MinecartChunkLoader.saveAnchors();
		// 关服前把没复原完的透明方块登记落盘
		NightmarishBlockStore.save();
		// 关掉 OneBot WebSocket 服务端
		OneBotServer.stop();
		PreloadStatus.clear();
		FakePlayerSpawnPreloader.clear();
		FakePlayerRideRestore.clear();
		FakePlayerJoinControl.clear();
	}

	@Override
	public void onReload(MinecraftServer server) {
		debug("服务器 /reload");
		OneBotServer.reload();
		// 资源重载会重建命令树，需要重新挂载（顺序同 onServerLoaded）
		commandsAttached = false;
		loadRangeAttached = false;
		attachAttempts = 0;
		attachCommands(server);
	}

	/**
	 * 挂载 {@code /player <名字> load} 与批量动作，成功后把新的命令树发给在线玩家。
	 *
	 * <p>命令树只在登录时下发一次；{@code /reload} 后服务端重建了树，但客户端 Tab 补全
	 * 还是旧的，看起来就是「没有子命令」。所以挂载成功后主动 {@code sendCommands} 一次。</p>
	 */
	private void attachCommands(MinecraftServer server) {
		if (updateCommands(server)) {
			resendCommandTree(server);
		}
	}

	private boolean updateCommands(MinecraftServer server) {
		Attachment load = LoadRangeCommand.attachToPlayerCommand(server);
		Attachment batch = FabricLoader.getInstance().isModLoaded("carpet-org-addition")
				? BatchPlayerActionCommand.attachToBatchCommand(server) : Attachment.PRESENT;
		loadRangeAttached = load != Attachment.MISSING;
		commandsAttached = batch != Attachment.MISSING;
		return load == Attachment.ADDED || batch == Attachment.ADDED;
	}

	private static void resendCommandTree(MinecraftServer server) {
		if (server.getPlayerList().getPlayers().isEmpty()) {
			return;
		}
		try {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				server.getCommands().sendCommands(player);
			}
		} catch (Throwable e) {
			LOGGER.warn("重新下发命令树失败（客户端 Tab 补全可能仍是旧的）", e);
		}
	}

	// ---------------------------------------------------------------- 元信息

	@Override
	public String version() {
		return CcuMod.getVersion();
	}

	@Override
	public Map<String, String> canHasTranslations(String lang) {
		return Translations.getTranslationFromResourcePath("assets/carpet-ccu-addition/lang/%s.json".formatted(lang));
	}

	// ---------------------------------------------------------------- 工具

	/**
	 * 仅在规则 debugLog 打开时输出的日志。
	 *
	 * <p>占位符用 {@link String#formatted} 的 printf 风格（{@code %s}、{@code %d}），
	 * 与调用处保持一致。注意不能直接把 format + args 交给 slf4j：slf4j 认的是
	 * {@code {}}，printf 占位符会被当成字面量原样打印出来。</p>
	 */
	public static void debug(String format, Object... args) {
		if (CcuRules.debugLog) {
			LOGGER.info(args.length == 0 ? format : format.formatted(args));
		}
	}

	/**
	 * 只统计当前版本实际注册的 CCU 规则。
	 */
	private static long countRules() {
		return CarpetServer.settingsManager.getCarpetRules().stream()
				.filter(rule -> rule.categories().contains(CcuRules.CCU)).count();
	}
}
