package org.carpetorgaddition.periodic.task.batch;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.UserNameToIdResolver;
import org.carpetorgaddition.wheel.FakePlayerCreateContext;

/** 编译期占位，不会打进 jar。 */
public class BatchSpawnFakePlayerTask {
	public BatchSpawnFakePlayerTask(MinecraftServer server, CommandSourceStack source,
	                                UserNameToIdResolver resolver, FakePlayerCreateContext context,
	                                String prefix, int start, int end) {
	}
}
