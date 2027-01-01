package com.ccu.addition.mixin.compat;

import com.ccu.addition.feature.RejoinState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;

/** 保留载具。将 GCA 驻留恢复标记传递到异步召唤回调，普通召唤不受影响。 */
@Pseudo
@Mixin(targets = "dev.dubhe.gugle.carpet.util.BotSpawnUtil", remap = false)
public abstract class BotSpawnUtilMixin {
	// GCA 解析档案后异步调用 placeNewPlayer，届时 load 的调用栈已结束。
	@WrapOperation(method = "spawnBot", require = 0, remap = false,
			at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;whenCompleteAsync(Ljava/util/function/BiConsumer;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
	private static <T> CompletableFuture<T> ccu$forwardResident(CompletableFuture<T> future,
			BiConsumer<? super T, ? super Throwable> action, Executor executor, Operation<CompletableFuture<T>> original) {
		if (!RejoinState.isResident()) return original.call(future, action, executor);
		BiConsumer<T, Throwable> wrapped = (value, error) -> RejoinState.runResident(() -> action.accept(value, error));
		return original.call(future, wrapped, executor);
	}
}
