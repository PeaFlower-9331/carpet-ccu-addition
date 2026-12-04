package com.ccu.addition.feature.piston;

import com.ccu.addition.CcuServer;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 活塞监测器（命令版）。
 *
 * <p>监测范围内两类失败：</p>
 * <ul>
 *     <li>选区内、朝向为 {@code ew} 或 {@code ns} 的粘性活塞，推出 / 拉回失败；</li>
 *     <li>选区内、向下（{@code facing=down}）的粘性活塞，推出失败且下方方块是含水方块。</li>
 * </ul>
 *
 * <p>开关与选区由 {@code /pistonmonitor} 管理，配置落盘到
 * {@code config/carpet-ccu-addition/piston-monitor.json}。</p>
 */
public final class PistonMonitor {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir()
			.resolve("carpet-ccu-addition")
			.resolve("piston-monitor.json");

	/** 同一活塞的同类失败在这个刻数内只报一次。 */
	private static final int DEDUPE_TICKS = 10;

	private static final Map<String, Region> REGIONS = new LinkedHashMap<>();
	private static final Map<String, Long> LAST_REPORT = new LinkedHashMap<>();

	private static boolean enabled = false;

	/**
	 * 1 tick 内推出失败超过这个数量就跳过上报；0 表示不启用阈值。
	 */
	private static int burstThreshold = 0;

	/** 屏蔽由已激活活塞 / 活塞头造成的失败。 */
	private static boolean skipActivePiston = false;

	/** 失败方块 5×5×5 范围内有铁栏杆时跳过上报。 */
	private static boolean skipNearIronBars = false;

	private static long pendingTick = Long.MIN_VALUE;
	private static int pendingPushFailures = 0;
	private static MinecraftServer pendingServer;
	private static final List<Component> PENDING = new ArrayList<>();

	private PistonMonitor() {
	}

	// ---------------------------------------------------------------- 方向

	public enum Axis {
		EW, NS;

		public boolean matches(Direction direction) {
			return switch (this) {
				case EW -> direction == Direction.EAST || direction == Direction.WEST;
				case NS -> direction == Direction.NORTH || direction == Direction.SOUTH;
			};
		}

		public static Axis parse(String value) {
			return "ns".equalsIgnoreCase(value) ? NS : "ew".equalsIgnoreCase(value) ? EW : null;
		}

		public String id() {
			return name().toLowerCase();
		}
	}

	// ---------------------------------------------------------------- 选区

	public record Region(String name, BlockPos min, BlockPos max, Axis axis) {
		public boolean contains(BlockPos pos) {
			return pos.getX() >= min.getX() && pos.getX() <= max.getX()
					&& pos.getY() >= min.getY() && pos.getY() <= max.getY()
					&& pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
		}
	}

	public static boolean isEnabled() {
		return enabled;
	}

	public static int burstThreshold() {
		return burstThreshold;
	}

	public static void setBurstThreshold(int value) {
		burstThreshold = Math.max(0, value);
		save();
	}

	public static boolean skipActivePiston() {
		return skipActivePiston;
	}

	public static void setSkipActivePiston(boolean value) {
		skipActivePiston = value;
		save();
	}

	public static boolean skipNearIronBars() {
		return skipNearIronBars;
	}

	public static void setSkipNearIronBars(boolean value) {
		skipNearIronBars = value;
		save();
	}

	/**
	 * 每个游戏刻开头调用：把上一刻攒下的上报发出去（或按阈值丢弃）。
	 */
	public static void onTick() {
		flushPending();
	}

	private static void bufferFailure(Level level, Component message) {
		long tick = level.getGameTime();
		if (tick != pendingTick) {
			flushPending();
			pendingTick = tick;
			pendingPushFailures = 0;
			PENDING.clear();
		}
		pendingPushFailures++;
		pendingServer = level.getServer();
		PENDING.add(message);
	}

	private static void flushPending() {
		if (PENDING.isEmpty()) {
			pendingTick = Long.MIN_VALUE;
			return;
		}
		if (burstThreshold > 0 && pendingPushFailures > burstThreshold) {
			CcuServer.debug("活塞监测：1 刻内 %d 次推出失败，超过阈值 %d，跳过 %d 条上报",
					pendingPushFailures, burstThreshold, PENDING.size());
		} else {
			for (Component message : PENDING) {
				deliver(message, pendingServer);
			}
		}
		PENDING.clear();
		pendingPushFailures = 0;
		pendingTick = Long.MIN_VALUE;
	}

	public static void setEnabled(boolean value) {
		enabled = value;
		save();
	}

	public static Collection<Region> regions() {
		return REGIONS.values();
	}

	public static Region regionAt(BlockPos pos) {
		for (Region region : REGIONS.values()) {
			if (region.contains(pos)) {
				return region;
			}
		}
		return null;
	}

	public static boolean addRegion(String name, BlockPos a, BlockPos b, Axis axis) {
		if (REGIONS.containsKey(name)) {
			return false;
		}
		BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
		BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
		REGIONS.put(name, new Region(name, min, max, axis));
		save();
		return true;
	}

	public static boolean removeRegion(String name) {
		if (REGIONS.remove(name) == null) {
			return false;
		}
		save();
		return true;
	}

	public static boolean setRegionAxis(String name, Axis axis) {
		Region region = REGIONS.get(name);
		if (region == null) {
			return false;
		}
		REGIONS.put(name, new Region(region.name(), region.min(), region.max(), axis));
		save();
		return true;
	}

	// ---------------------------------------------------------------- 失

	/**
	 * 活塞结构解析失败时调用（由 mixin 在 resolve 返回 false 后触发）。
	 *
	 * @param extend true = 推出失败，false = 拉回失败
	 */
	public static void onFailure(ServerLevel level, BlockPos pistonPos, Direction facing, boolean extend, boolean sticky,
	                            PistonStructureResolver resolver) {
		if (!enabled || !sticky) {
			return;
		}
		Region region = regionAt(pistonPos);
		if (region == null) {
			return;
		}
		boolean upsideDownWater = facing == Direction.DOWN && extend && isWaterloggedBelow(level, pistonPos);
		boolean axisHit = region.axis().matches(facing);
		if (!upsideDownWater && !axisHit) {
			return;
		}

		PistonResolveContext.FailureReason reason = PistonResolveContext.getFailureReason();
		// 粘液块结构解析时，相邻的 moving_piston 会被当成不可推方块，
		// 这是动画期间的正常现象，不是真失败（与 Igny 的处理一致）
		// 只对推出失败忽略 moving_piston：推粘液块时相邻动画方块是误报；
		// 收回失败如果卡在活塞头/移动方块上，是真正收不回来，要继续上报
		if (extend && reason != null && reason.type == PistonResolveContext.FailureType.UNPUSHABLE_BLOCK
				&& reason.blockPos != null
				&& level.getBlockState(reason.blockPos).is(Blocks.MOVING_PISTON)) {
			return;
		}
		BlockPos failurePos = reason != null && reason.blockPos != null
				? reason.blockPos
				: pistonPos.relative(facing);
		if (extend && skipActivePiston
				&& (isActivePiston(level, failurePos)
				|| (reason != null && reason.type == PistonResolveContext.FailureType.TOO_MANY_BLOCKS
				&& structureHasActivePiston(level, resolver)))) {
			return;
		}
		if (skipNearIronBars && hasIronBarsNear(level, failurePos)) {
			return;
		}
		String kind = (extend ? "push" : "pull") + (upsideDownWater ? "|water" : "");
		if (isDuplicate(level, pistonPos, kind)) {
			return;
		}

		String action = extend ? "推出失败" : "拉回失败";
		Component message = Component.literal("[活塞监测] ")
				.withStyle(ChatFormatting.GRAY)
				.append(Component.literal(action).withStyle(ChatFormatting.RED))
				.append(Component.literal(" @ " + pistonPos.toShortString() + " 朝向=" + facing.getName()
						+ " 原因：" + describe(reason, level)
						+ (upsideDownWater ? "（下方是含水方块）" : "")).withStyle(ChatFormatting.WHITE));
		if (extend) {
			bufferFailure(level, message);
		} else {
			deliver(message, level.getServer());
		}
	}

	/**
	 * 推动结构里是否包含激活的活塞 / 活塞头（例如两个活塞同时被触发）。
	 */
	private static boolean structureHasActivePiston(ServerLevel level, PistonStructureResolver resolver) {
		if (resolver == null) {
			return false;
		}
		for (BlockPos pos : resolver.getToPush()) {
			if (isActivePiston(level, pos)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isActivePiston(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.is(Blocks.MOVING_PISTON) || state.is(Blocks.PISTON_HEAD)) {
			return true;
		}
		return (state.is(Blocks.PISTON) || state.is(Blocks.STICKY_PISTON))
				&& state.hasProperty(BlockStateProperties.EXTENDED)
				&& state.getValue(BlockStateProperties.EXTENDED);
	}

	private static boolean hasIronBarsNear(ServerLevel level, BlockPos center) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dy = -2; dy <= 2; dy++) {
				for (int dz = -2; dz <= 2; dz++) {
					if (level.getBlockState(center.offset(dx, dy, dz)).is(Blocks.IRON_BARS)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean isWaterloggedBelow(ServerLevel level, BlockPos pistonPos) {
		BlockState below = level.getBlockState(pistonPos.below());
		return below.hasProperty(BlockStateProperties.WATERLOGGED)
				&& below.getValue(BlockStateProperties.WATERLOGGED);
	}

	private static String describe(PistonResolveContext.FailureReason reason, ServerLevel level) {
		if (reason == null) {
			return "未知原因";
		}
		return switch (reason.type) {
			case TOO_MANY_BLOCKS -> "超出推动上限";
			case UNPUSHABLE_BLOCK -> {
				if (reason.blockPos == null) {
					yield "有方块无法推动";
				}
				BlockState state = level.getBlockState(reason.blockPos);
				yield "有方块无法推动（" + state.getBlock().getName().getString() + " @ "
						+ reason.blockPos.toShortString() + "）";
			}
			case UNKNOWN -> "未知原因";
		};
	}

	private static boolean isDuplicate(Level level, BlockPos pos, String kind) {
		String key = level.dimension().identifier() + "|" + pos.asLong() + "|" + kind;
		long now = level.getGameTime();
		Long last = LAST_REPORT.get(key);
		if (last != null && now - last < DEDUPE_TICKS) {
			return true;
		}
		LAST_REPORT.put(key, now);
		if (LAST_REPORT.size() > 512) {
			LAST_REPORT.entrySet().removeIf(entry -> now - entry.getValue() >= DEDUPE_TICKS);
		}
		return false;
	}

	private static void deliver(Component message, MinecraftServer server) {
		CcuServer.LOGGER.info(message.getString());
		if (server == null) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
				player.sendSystemMessage(message);
			}
		}
	}

	// ---------------------------------------------------------------- 落盘

	public static void load() {
		REGIONS.clear();
		enabled = false;
		if (!Files.isRegularFile(CONFIG_PATH)) {
			return;
		}
		try {
			JsonObject root = GSON.fromJson(Files.readString(CONFIG_PATH, StandardCharsets.UTF_8), JsonObject.class);
			if (root == null) {
				return;
			}
			enabled = root.has("enabled") && root.get("enabled").getAsBoolean();
			burstThreshold = root.has("burstThreshold") ? Math.max(0, root.get("burstThreshold").getAsInt()) : 0;
			skipActivePiston = root.has("skipActivePiston") && root.get("skipActivePiston").getAsBoolean();
			skipNearIronBars = root.has("skipNearIronBars") && root.get("skipNearIronBars").getAsBoolean();
			JsonArray regions = root.getAsJsonArray("regions");
			if (regions != null) {
				for (JsonElement element : regions) {
					JsonObject object = element.getAsJsonObject();
					String name = object.get("name").getAsString();
					Axis axis = Axis.parse(object.get("axis").getAsString());
					BlockPos min = readPos(object.getAsJsonArray("min"));
					BlockPos max = readPos(object.getAsJsonArray("max"));
					if (axis != null && min != null && max != null) {
						REGIONS.put(name, new Region(name, min, max, axis));
					}
				}
			}
			CcuServer.LOGGER.info("活塞监测器：已读取 {} 个选区，开关={}", REGIONS.size(), enabled);
		} catch (Throwable e) {
			CcuServer.LOGGER.error("活塞监测器：读取配置失败", e);
		}
	}

	public static void save() {
		JsonObject root = new JsonObject();
		root.addProperty("enabled", enabled);
		root.addProperty("burstThreshold", burstThreshold);
		root.addProperty("skipActivePiston", skipActivePiston);
		root.addProperty("skipNearIronBars", skipNearIronBars);
		JsonArray regions = new JsonArray();
		for (Region region : REGIONS.values()) {
			JsonObject object = new JsonObject();
			object.addProperty("name", region.name());
			object.add("min", writePos(region.min()));
			object.add("max", writePos(region.max()));
			object.addProperty("axis", region.axis().id());
			regions.add(object);
		}
		root.add("regions", regions);
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			Files.writeString(CONFIG_PATH, GSON.toJson(root), StandardCharsets.UTF_8);
		} catch (IOException e) {
			CcuServer.LOGGER.error("活塞监测器：保存配置失败", e);
		}
	}

	private static BlockPos readPos(JsonArray array) {
		if (array == null || array.size() != 3) {
			return null;
		}
		return new BlockPos(array.get(0).getAsInt(), array.get(1).getAsInt(), array.get(2).getAsInt());
	}

	private static JsonArray writePos(BlockPos pos) {
		JsonArray array = new JsonArray();
		array.add(pos.getX());
		array.add(pos.getY());
		array.add(pos.getZ());
		return array;
	}
}
