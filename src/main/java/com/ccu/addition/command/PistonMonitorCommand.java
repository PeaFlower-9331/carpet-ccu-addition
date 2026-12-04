package com.ccu.addition.command;

import com.ccu.addition.feature.piston.PistonMonitor;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;

import java.util.List;

/**
 * {@code /pistonmonitor} 命令。
 *
 * <pre>
 * /pistonmonitor on|off|status
 * /pistonmonitor area add &lt;名字&gt; &lt;x1 y1 z1&gt; &lt;x2 y2 z2&gt; &lt;ew|ns&gt;
 * /pistonmonitor area remove &lt;名字&gt;
 * /pistonmonitor area list
 * /pistonmonitor area direction &lt;名字&gt; &lt;ew|ns&gt;
 * </pre>
 */
public final class PistonMonitorCommand {

	private static final List<String> AXES = List.of("ew", "ns");

	private PistonMonitorCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("pistonmonitor")
				.requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
				.executes(context -> status(context.getSource()))
				.then(Commands.literal("on").executes(context -> {
					PistonMonitor.setEnabled(true);
					context.getSource().sendSuccess(() -> Component.literal("活塞监测器：已开启")
							.withStyle(ChatFormatting.GREEN), true);
					return 1;
				}))
				.then(Commands.literal("off").executes(context -> {
					PistonMonitor.setEnabled(false);
					context.getSource().sendSuccess(() -> Component.literal("活塞监测器：已关闭")
							.withStyle(ChatFormatting.GRAY), true);
					return 1;
				}))
				.then(Commands.literal("status").executes(context -> status(context.getSource())))
				.then(Commands.literal("skipActivePiston")
						.executes(context -> {
							context.getSource().sendSuccess(() -> Component.literal("活塞监测器：屏蔽激活活塞/活塞头="
									+ PistonMonitor.skipActivePiston()), false);
							return 1;
						})
						.then(Commands.argument("value", BoolArgumentType.bool())
								.executes(context -> {
									boolean value = BoolArgumentType.getBool(context, "value");
									PistonMonitor.setSkipActivePiston(value);
									context.getSource().sendSuccess(() -> Component.literal(
											"活塞监测器：屏蔽激活活塞/活塞头=" + value), true);
									return 1;
								})))
				.then(Commands.literal("skipNearIronBars")
						.executes(context -> {
							context.getSource().sendSuccess(() -> Component.literal("活塞监测器：铁栏杆附近跳过="
									+ PistonMonitor.skipNearIronBars()), false);
							return 1;
						})
						.then(Commands.argument("value", BoolArgumentType.bool())
								.executes(context -> {
									boolean value = BoolArgumentType.getBool(context, "value");
									PistonMonitor.setSkipNearIronBars(value);
									context.getSource().sendSuccess(() -> Component.literal(
											"活塞监测器：铁栏杆附近跳过=" + value), true);
									return 1;
								})))
				.then(Commands.literal("threshold")
						.executes(context -> {
							context.getSource().sendSuccess(() -> Component.literal(
									"活塞监测器：1 刻内推出失败阈值=" + PistonMonitor.burstThreshold()
											+ (PistonMonitor.burstThreshold() > 0 ? "" : "（未启用）")), false);
							return 1;
						})
						.then(Commands.argument("value", IntegerArgumentType.integer(0, 10000))
								.executes(context -> {
									int value = IntegerArgumentType.getInteger(context, "value");
									PistonMonitor.setBurstThreshold(value);
									context.getSource().sendSuccess(() -> Component.literal(
											value > 0
													? "活塞监测器：1 刻内推出失败超过 " + value + " 次时跳过上报"
													: "活塞监测器：已关闭推出失败阈值"), true);
									return 1;
								})))
				.then(Commands.literal("area")
						.then(Commands.literal("list").executes(context -> list(context.getSource())))
						.then(Commands.literal("add")
								.then(Commands.argument("name", StringArgumentType.word())
										.then(Commands.argument("pos1", BlockPosArgument.blockPos())
												.then(Commands.argument("pos2", BlockPosArgument.blockPos())
														.then(Commands.argument("axis", StringArgumentType.word())
																.suggests((context, builder) ->
																		SharedSuggestionProvider.suggest(AXES, builder))
																.executes(PistonMonitorCommand::add))))))
						.then(Commands.literal("remove")
								.then(Commands.argument("name", StringArgumentType.word())
										.suggests((context, builder) -> SharedSuggestionProvider.suggest(
												PistonMonitor.regions().stream().map(PistonMonitor.Region::name).toList(), builder))
										.executes(context -> remove(context.getSource(), StringArgumentType.getString(context, "name")))))
						.then(Commands.literal("direction")
								.then(Commands.argument("name", StringArgumentType.word())
										.suggests((context, builder) -> SharedSuggestionProvider.suggest(
												PistonMonitor.regions().stream().map(PistonMonitor.Region::name).toList(), builder))
										.then(Commands.argument("axis", StringArgumentType.word())
												.suggests((context, builder) -> SharedSuggestionProvider.suggest(AXES, builder))
												.executes(PistonMonitorCommand::direction))))));
	}

	private static int status(CommandSourceStack source) {
		source.sendSuccess(() -> Component.literal("活塞监测器：")
				.append(Component.literal(PistonMonitor.isEnabled() ? "已开启" : "已关闭")
						.withStyle(PistonMonitor.isEnabled() ? ChatFormatting.GREEN : ChatFormatting.GRAY))
				.append(Component.literal("，选区 " + PistonMonitor.regions().size() + " 个"
						+ "，阈值 " + PistonMonitor.burstThreshold()
						+ "，屏蔽激活活塞=" + PistonMonitor.skipActivePiston()
						+ "，铁栏杆跳过=" + PistonMonitor.skipNearIronBars())), false);
		return 1;
	}

	private static int list(CommandSourceStack source) {
		if (PistonMonitor.regions().isEmpty()) {
			source.sendSuccess(() -> Component.literal("活塞监测器：还没有选区").withStyle(ChatFormatting.GRAY), false);
			return 0;
		}
		source.sendSuccess(() -> Component.literal("活塞监测器选区："), false);
		for (PistonMonitor.Region region : PistonMonitor.regions()) {
			source.sendSuccess(() -> Component.literal(" • " + region.name()
					+ " " + region.min().toShortString() + " → " + region.max().toShortString()
					+ " 方向=" + region.axis().id()), false);
		}
		return 1;
	}

	private static int add(CommandContext<CommandSourceStack> context) {
		String name = StringArgumentType.getString(context, "name");
		String axisText = StringArgumentType.getString(context, "axis");
		PistonMonitor.Axis axis = PistonMonitor.Axis.parse(axisText);
		if (axis == null) {
			context.getSource().sendFailure(Component.literal("方向只能是 ew 或 ns"));
			return 0;
		}
		BlockPos pos1 = BlockPosArgument.getBlockPos(context, "pos1");
		BlockPos pos2 = BlockPosArgument.getBlockPos(context, "pos2");
		if (!PistonMonitor.addRegion(name, pos1, pos2, axis)) {
			context.getSource().sendFailure(Component.literal("选区名已存在：" + name));
			return 0;
		}
		context.getSource().sendSuccess(() -> Component.literal("活塞监测器：已添加选区 " + name
				+ "，方向=" + axis.id()).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int remove(CommandSourceStack source, String name) {
		if (!PistonMonitor.removeRegion(name)) {
			source.sendFailure(Component.literal("没有这个选区：" + name));
			return 0;
		}
		source.sendSuccess(() -> Component.literal("活塞监测器：已删除选区 " + name).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int direction(CommandContext<CommandSourceStack> context) {
		String name = StringArgumentType.getString(context, "name");
		PistonMonitor.Axis axis = PistonMonitor.Axis.parse(StringArgumentType.getString(context, "axis"));
		if (axis == null) {
			context.getSource().sendFailure(Component.literal("方向只能是 ew 或 ns"));
			return 0;
		}
		if (!PistonMonitor.setRegionAxis(name, axis)) {
			context.getSource().sendFailure(Component.literal("没有这个选区：" + name));
			return 0;
		}
		context.getSource().sendSuccess(() -> Component.literal("活塞监测器：选区 " + name
				+ " 方向改为 " + axis.id()).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}
}
