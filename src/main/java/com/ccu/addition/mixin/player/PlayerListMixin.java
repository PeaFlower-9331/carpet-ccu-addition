package com.ccu.addition.mixin.player;

import carpet.patches.EntityPlayerMPFake;
import com.ccu.addition.feature.FakePlayerJoinControl;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 假人上线提示：单只照常提示，批量召唤整批静音。
 *
 * <p>登录时先压住「joined the game」，交给 {@link FakePlayerJoinControl} 按 10 刻窗口判定：
 * 窗口内只有一只就补发，多只就当作批量丢掉。</p>
 */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {

	@WrapOperation(
			method = "placeNewPlayer",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V")
	)
	private void ccu$deferFakeJoinMessage(PlayerList instance, Component message, boolean overlay,
	                                      Operation<Void> original,
	                                      @Local(argsOnly = true) ServerPlayer player) {
		if (player instanceof EntityPlayerMPFake && FakePlayerJoinControl.consumeBatch(player.getScoreboardName())) {
			return;
		}
		original.call(instance, message, overlay);
	}
}
