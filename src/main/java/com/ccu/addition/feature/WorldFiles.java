package com.ccu.addition.feature;

import com.ccu.addition.CcuServer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** 带坐标的记录只能由对应存档读写。旧的全局文件没有世界标识，不能自动认领。 */
final class WorldFiles {
	private WorldFiles() {}

	static Path resolve(MinecraftServer server, String name) {
		Path path = worldPath(server.getWorldPath(LevelResource.ROOT), name);
		Path legacy = FabricLoader.getInstance().getConfigDir().resolve("carpet-ccu-addition").resolve(name);
		if (!Files.exists(path) && Files.isRegularFile(legacy)) {
			CcuServer.LOGGER.warn("发现旧全局文件 {}，不会自动导入。请备份，确认所属存档后停服迁移至 {}", legacy, path);
		}
		return path;
	}

	static Path worldPath(Path root, String name) {
		return root.resolve("data/carpet-ccu-addition").resolve(name);
	}

	static void write(Path path, String json) throws IOException {
		Files.createDirectories(path.getParent());
		Path temp = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
		try {
			Files.writeString(temp, json, StandardCharsets.UTF_8);
			try {
				Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temp);
		}
	}
}
