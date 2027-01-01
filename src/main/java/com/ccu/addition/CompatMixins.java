package com.ccu.addition;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 可选附属未安装时，不让 Mixin 尝试解析其目标类。 */
public final class CompatMixins implements IMixinConfigPlugin {
	@Override
	public List<String> getMixins() {
		FabricLoader loader = FabricLoader.getInstance();
		List<String> result = new ArrayList<>();
		if (loader.isModLoaded("gca")) {
			result.add("compat.FakePlayerResidentMixin");
			result.add("compat.BotSpawnUtilMixin");
		}
		if (loader.isModLoaded("carpet-org-addition")) {
			result.add("compat.BatchSpawnFakePlayerTaskMixin");
		}
		return result;
	}

	@Override public void onLoad(String mixinPackage) {}
	@Override public String getRefMapperConfig() { return null; }
	@Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
	@Override public void acceptTargets(Set<String> mine, Set<String> others) {}
	@Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
	@Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
