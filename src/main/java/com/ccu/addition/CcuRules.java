package com.ccu.addition;

import carpet.api.settings.Rule;
import carpet.api.settings.RuleCategory;
import net.minecraft.SharedConstants;

/**
 * 全部规则集中在这里。
 *
 * <p>加一条规则的步骤：</p>
 * <ol>
 *     <li>在下面加一个 {@code public static} 字段，带上 {@link Rule} 注解；</li>
 *     <li>在 {@code assets/carpet-ccu-addition/lang/en_us.json} 与 {@code zh_cn.json} 里补
 *     {@code carpet.rule.<字段名>.name} 与 {@code .desc}；</li>
 *     <li>在功能代码里直接读这个字段。</li>
 * </ol>
 *
 * <p>字段必须是 public static 且非 final；可选类型与 Carpet 原生规则一致
 * （boolean / int / double / String / 枚举 等）。</p>
 *
 * <p>规则挂在主 {@code /carpet} 命名空间下，字段名与其它附属重名会让 Carpet 在启动时直接报错，
 * 新增规则时取一个带本模组特征的名字即可（现有规则沿用不加前缀的写法）。</p>
 */
public final class CcuRules {

	/**
	 * 本模组的规则分类名。自定义分类是允许的，Carpet 会自动收进设置管理器，
	 * {@code /carpet list CCU} 即可筛出本模组的规则。
	 */
	public static final String CCU = "CCU";

	/**
	 * 假人相关规则的子分类，{@code /carpet list CCU_fake_player} 可单独筛选。
	 */
	public static final String CCU_FAKE_PLAYER = "CCU_fake_player";

	/**
	 * 矿车加载器规则的子分类，{@code /carpet list CCU_minecart} 可单独筛选。
	 */
	public static final String CCU_MINECART = "CCU_minecart";

	private CcuRules() {
	}

	@Rule(
			categories = {CCU, RuleCategory.CREATIVE, RuleCategory.FEATURE},
			options = {"false", "true"},
			strict = true
	)
	public static boolean debugLog = false;

	@Rule(categories = {CCU, RuleCategory.OPTIMIZATION}, conditions = Minecraft12111.class)
	public static FrogFarmMode frogFarmOptimization = FrogFarmMode.OFF;

	public enum FrogFarmMode {
		OFF, AI, FREEZE
	}

	public static final class Minecraft12111 implements Rule.Condition {
		@Override
		public boolean shouldRegister() {
			return "1.21.11".equals(SharedConstants.getCurrentVersion().id());
		}
	}

	/**
	 * 用 {@code /player <名字> spawn} 召唤假人时，先把档案（UUID + 皮肤）异步预加载好，再真正召唤，
	 * 避免召唤瞬间因查询档案而卡顿。
	 */
	@Rule(categories = {CCU, CCU_FAKE_PLAYER, RuleCategory.SURVIVAL, RuleCategory.FEATURE})
	public static boolean fakePlayerSpawnPreload = true;

	/**
	 * 假人重新上线时回到原来乘坐的载具。
	 *
	 * <p>覆盖两条路径：Carpet TIS Addition 的 {@code /player <名字> rejoin}，以及
	 * GugleCarpetAddition 的 {@code fakePlayerResident}（关服时记住假人、开服自动拉起来）。
	 * Carpet 加载 playerdata 后可能因为下车和传送而丢失骑乘，因此要给这两条路径补恢复。</p>
	 *
	 * <p>实现见 {@code FakePlayerRideRestore}：登录时读 playerdata 里记录的载具 UUID，
	 * 等载具区块加载出来后重新上座；只上座、不生成实体，并且要求载具离假人 8 格以内。</p>
	 */
	@Rule(categories = {CCU, CCU_FAKE_PLAYER, RuleCategory.SURVIVAL, RuleCategory.FEATURE})
	public static boolean fakePlayerRejoinKeepRiding = true;

	/**
	 * 控制批量假人动作命令的可用级别，取值与 Carpet 的 {@code commandPlayer} 一致：
	 * false / true / ops / 0 / 1 / 2 / 3 / 4。
	 */
	@Rule(categories = {CCU, CCU_FAKE_PLAYER, RuleCategory.COMMAND})
	public static String commandBatchPlayerAction = "ops";

	/**
	 * 控制 {@code /player <名字> load} 命令的可用级别，取值同 {@code commandPlayer}。
	 */
	@Rule(categories = {CCU, CCU_FAKE_PLAYER, RuleCategory.COMMAND})
	public static String commandPlayerLoadRange = "ops";

	// ---------------------------------------------------------------- 矿车加载器

	@Rule(categories = {CCU, CCU_MINECART, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static boolean minecartChunkLoader = false;

	@Rule(categories = {CCU, CCU_MINECART, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static CartPreset minecartLoaderTypes = CartPreset.MINECART;

	@Rule(categories = {CCU, CCU_MINECART, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static RailPreset minecartLoaderRails = RailPreset.DETECTOR_RAIL;

	@Rule(categories = {CCU, CCU_MINECART, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static int minecartLoaderRange = 3;

	/**
	 * 扫描间隔（刻）。默认 100 刻（5 秒），已知锚点另外每 100 刻检查一次。
	 *
	 * <p>调小可以让判定更及时（矿车整个推进周期里可能只有 2 刻停在目标铁轨上），
	 * 代价是每轮都要遍历一次实体、并按半径给命中矿车挂票；调大则相反。</p>
	 */
	@Rule(categories = {CCU, CCU_MINECART, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static int minecartScanInterval = 100;

	/**
	 * 掉落物区块加载器：重命名过的掉落物会充当加载器，每 5 秒给周围 3×3 区块挂强加载票。
	 *
	 * <p>只认带自定义名字的掉落物，避免农场刷出来的普通掉落物把服务器铺满加载区。
	 * 掉落物 5 分钟（6000 刻）后自然消失，票不再续期，15 秒后自动过期。</p>
	 */
	@Rule(categories = {CCU, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static boolean namedItemChunkLoader = false;

	// ---------------------------------------------------------------- OneBot

	/**
	 * 开启 OneBot v11 反向 WebSocket 服务端：OneBot 框架（NapCat 等）连上来后，
	 * 可以通过 {@code OneBotServer.sendGroupMessage} 向 QQ 群发消息。
	 */
	@Rule(categories = {CCU, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static boolean oneBotWsEnabled = false;

	@Rule(categories = {CCU, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static int oneBotWsPort = 8765;

	/**
	 * 测试用群号：客户端连上时自动往这个群发一条测试消息，设 0 关闭。
	 */
	@Rule(categories = {CCU, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static long oneBotTestGroup = 0L;

	@Rule(categories = {CCU, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static String oneBotTestMessage = "【Carpet CCU】OneBot WebSocket 服务端已连接 ✔";

	/**
	 * 测试用：客户端连上并发完测试消息后，把那条消息设成群待办（NapCat 扩展接口）。
	 */
	@Rule(categories = {CCU, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static boolean oneBotTestTodo = false;

	/**
	 * 掉落物要重命名成什么才算加载器（完全匹配，默认「区块加载器」）。
	 */
	@Rule(categories = {CCU, RuleCategory.FEATURE, RuleCategory.CREATIVE})
	public static String namedItemChunkLoaderName = "区块加载器";

	// ---------------------------------------------------------------- 试炼方块

	/**
	 * 透明试炼方块（beta）：把宝库 / 试炼刷怪笼 / 紫水晶母岩变成「幽灵方块」。
	 *
	 * <p>抗爆、不可破坏、不导电、非玩家实体可穿过；活塞推过时会先被移除，等位置变空气且周围
	 * 稳定后按原状态复原（含不祥宝库的 {@code ominous} 属性）。只要不是 {@code false}，
	 * 紫水晶芽就停止生长。</p>
	 */
	@Rule(categories = {CCU, RuleCategory.FEATURE, RuleCategory.SURVIVAL})
	public static NightmarishMode betaTransparentNightmarishBlock = NightmarishMode.FALSE;

	// ---------------------------------------------------------------- 试炼方块模式

	/**
	 * {@code betaTransparentNightmarishBlock} 的取值。
	 */
	public enum NightmarishMode {
		FALSE(false, false),
		TRIAL(true, false),
		AMETHYST(false, true),
		BOTH(true, true);

		private final boolean trial;
		private final boolean amethyst;

		NightmarishMode(boolean trial, boolean amethyst) {
			this.trial = trial;
			this.amethyst = amethyst;
		}

		public boolean trial() {
			return trial;
		}

		public boolean amethyst() {
			return amethyst;
		}
	}

	// ---------------------------------------------------------------- 预设

	/**
	 * 铁轨预设：只列原版四种铁轨，省得记 id。
	 *
	 * <p>枚举常量名必须与注册表 id 一致（小写后 = {@code rail}、{@code powered_rail} …），
	 * Carpet 会把枚举常量小写后当作可选值，并在 {@code /carpet} 里直接列出来。</p>
	 */
	public enum RailPreset {
		RAIL,
		POWERED_RAIL,
		DETECTOR_RAIL,
		ACTIVATOR_RAIL;

		public String id() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/**
	 * 矿车预设：原版七种矿车，默认普通矿车。
	 */
	public enum CartPreset {
		MINECART,
		CHEST_MINECART,
		HOPPER_MINECART,
		TNT_MINECART,
		SPAWNER_MINECART,
		COMMAND_BLOCK_MINECART,
		FURNACE_MINECART;

		public String id() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}
}
