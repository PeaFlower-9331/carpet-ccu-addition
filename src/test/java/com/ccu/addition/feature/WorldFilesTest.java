package com.ccu.addition.feature;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class WorldFilesTest {
	@Test void recordsAreIsolatedAndCanBeReplaced(@TempDir Path dir) throws IOException {
		for (String file : new String[]{"nightmarish-blocks.json", "minecart-anchors.json"}) {
			Path first = WorldFiles.worldPath(dir.resolve("a"), file);
			Path other = WorldFiles.worldPath(dir.resolve("b"), file);
			WorldFiles.write(first, "first");
			assertFalse(Files.exists(other));
			WorldFiles.write(other, "other");
			WorldFiles.write(first, "updated");
			assertEquals("updated", Files.readString(first));
			assertEquals("other", Files.readString(other));
		}
	}
}
