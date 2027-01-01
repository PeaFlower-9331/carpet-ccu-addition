package com.ccu.addition.mixin.compat;

import com.ccu.addition.feature.FakePlayerJoinControl;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.UserNameToIdResolver;
import org.carpetorgaddition.periodic.task.batch.BatchSpawnFakePlayerTask;
import org.carpetorgaddition.wheel.FakePlayerCreateContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 记录 Carpet Org 批量子任务要召唤的名字（软兼容）。 */
@Mixin(value = BatchSpawnFakePlayerTask.class, remap = false)
public abstract class BatchSpawnFakePlayerTaskMixin {

	@Inject(method = "<init>", at = @At("TAIL"), remap = false)
	private void ccu$recordNames(MinecraftServer server, CommandSourceStack source,
	                             UserNameToIdResolver resolver, FakePlayerCreateContext context,
	                             String prefix, int start, int end, CallbackInfo ci) {
		FakePlayerJoinControl.markBatch(prefix, start, end);
	}
}
