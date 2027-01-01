package com.ccu.addition.feature;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.ccu.addition.feature.FakePlayerSpawnPreloader.Decision.*;

class FakePlayerTest {
	@AfterEach void cleanup() {
		FakePlayerJoinControl.clear();
		FakePlayerSpawnPreloader.clear();
	}

	@Test void expiredAndConsumedNamesDoNotMuteLaterLogins() {
		FakePlayerJoinControl.markBatch("bot", 1, 1, System.currentTimeMillis() - 3600000);
		assertFalse(FakePlayerJoinControl.consumeBatch("Bot_1"));
		FakePlayerJoinControl.markBatch("a_b", Integer.MAX_VALUE, Integer.MAX_VALUE);
		assertTrue(FakePlayerJoinControl.consumeBatch("a_b_2147483647"));
		assertFalse(FakePlayerJoinControl.consumeBatch("a_b_2147483647"));
	}

	@Test void repeatedRequestsCannotSkipPreloading() {
		assertEquals(PASS, FakePlayerSpawnPreloader.request("bot", false));
		assertEquals(START, FakePlayerSpawnPreloader.request("bot", true));
		assertEquals(WAITING, FakePlayerSpawnPreloader.request("BOT", true));
		assertEquals(WAITING, FakePlayerSpawnPreloader.request("bot", false));
		FakePlayerSpawnPreloader.clear();
		assertFalse(FakePlayerSpawnPreloader.isLoading("bot"));
	}

	@Test void residentFlagIsScopedEvenOnFailure() {
		assertFalse(RejoinState.isResident());
		assertThrows(IllegalStateException.class, () -> RejoinState.runResident(() -> {
			RejoinState.runResident(() -> assertTrue(RejoinState.isResident()));
			assertTrue(RejoinState.isResident());
			throw new IllegalStateException();
		}));
		assertFalse(RejoinState.isResident());
	}
}
