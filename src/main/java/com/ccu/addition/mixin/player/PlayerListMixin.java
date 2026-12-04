package com.ccu.addition.mixin.player;

import carpet.patches.EntityPlayerMPFake;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 假人上线时不广播「joined the game」。
 *
 * <p>Carpet Org 本来有隐藏登录消息的机制，但它批量子任务只在创建前把
 * {@code batchSpawnHiddenMessage} 置位，真正的 {@code placeNewPlayer} 是稍后（档案查询完）才执行，
 * 那时标记已经清掉了；它广播拦截里查的 {@code internalBatchSpawnHiddenMessage} 在 v1.41.5 里也没有人置位，
 * 所以批量召唤仍然会刷屏。</p>
 *
 * <p>这里直接对假人静音：真人进服提示不变，单只 /player spawn 和批量 spawn 都不再广播。</p>
 */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {

	@WrapOperation(
			method = "placeNewPlayer",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V")
	)
	private void ccu$skipFakeJoinMessage(PlayerList instance, Component message, boolean overlay,
	                                     Operation<Void> original,
	                                     @Local(argsOnly = true) ServerPlayer player) {
		if (player instanceof EntityPlayerMPFake) {
			return;
		}
		original.call(instance, message, overlay);
	}
}
