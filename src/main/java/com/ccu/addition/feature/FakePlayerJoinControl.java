package com.ccu.addition.feature;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 记录 Carpet Org 批量子召唤的名字，登录时据此静音。 */
public final class FakePlayerJoinControl {

	private static final long EXPIRE_MS = 5 * 60_000L;

	private static final Map<String, Long> BATCH_NAMES = new ConcurrentHashMap<>();

	private FakePlayerJoinControl() {
	}

	public static void markBatch(String prefix, int start, int end) {
		markBatch(prefix, start, end, System.currentTimeMillis());
	}

	static void markBatch(String prefix, int start, int end, long now) {
		BATCH_NAMES.entrySet().removeIf(entry -> now - entry.getValue() > EXPIRE_MS);
		boolean underscore = prefix.endsWith("_");
		for (long i = start; i <= end; i++) {
			String name = prefix + (underscore ? "" : "_") + i;
			BATCH_NAMES.put(name.toLowerCase(Locale.ROOT), now);
		}
	}

	public static boolean consumeBatch(String name) {
		if (name == null) {
			return false;
		}
		Long marked = BATCH_NAMES.remove(name.toLowerCase(Locale.ROOT));
		return marked != null && System.currentTimeMillis() - marked < EXPIRE_MS;
	}

	public static void clear() {
		BATCH_NAMES.clear();
	}
}
