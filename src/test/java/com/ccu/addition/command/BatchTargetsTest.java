package com.ccu.addition.command;

import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BatchTargetsTest {
	@Test void upperBoundaryAndReversedRange() {
		assertEquals(Set.of("bot_2147483647", "bot2147483647"),
				BatchPlayerActionCommand.numberedNames("Bot", Integer.MAX_VALUE, Integer.MAX_VALUE));
		assertEquals(Set.of("bot_1", "bot_2"), BatchPlayerActionCommand.numberedNames("bot_", 2, 1));
	}
}
