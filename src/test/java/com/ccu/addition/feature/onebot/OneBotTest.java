package com.ccu.addition.feature.onebot;

import com.ccu.addition.CcuRules;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OneBotTest {
	@AfterEach void cleanup() {
		CcuRules.oneBotTestGroup = 0;
		CcuRules.oneBotTestTodo = false;
		OneBotServer.stop();
	}

	private static EmbeddedChannel connect() {
		EmbeddedChannel channel = new EmbeddedChannel(new OneBotServer.FrameHandler());
		channel.pipeline().fireUserEventTriggered(
				new WebSocketServerProtocolHandler.HandshakeComplete("/", new DefaultHttpHeaders(), null));
		channel.checkException();
		return channel;
	}

	private static String readEcho(EmbeddedChannel channel, String action) {
		TextWebSocketFrame frame = channel.readOutbound();
		assertNotNull(frame);
		try {
			JsonObject sent = JsonParser.parseString(frame.text()).getAsJsonObject();
			assertEquals(action, sent.get("action").getAsString());
			return sent.get("echo").getAsString();
		} finally {
			frame.release();
		}
	}

	private static void reply(EmbeddedChannel channel, String echo, boolean success) {
		JsonObject response = new JsonObject();
		response.addProperty("echo", echo);
		response.addProperty("status", success ? "ok" : "failed");
		response.addProperty("retcode", success ? 0 : 100);
		JsonObject data = new JsonObject();
		data.addProperty("message_id", 42);
		response.add("data", data);
		channel.writeInbound(new TextWebSocketFrame(response.toString()));
	}

	@Test void actionAndTodoStayOnTheirOriginatingChannel() {
		EmbeddedChannel first = connect();
		CcuRules.oneBotTestGroup = 1;
		CcuRules.oneBotTestTodo = true;
		EmbeddedChannel second = connect();
		try {
			String echo = readEcho(second, "send_group_msg");
			assertNull(first.readOutbound());
			reply(first, echo, true);
			assertNull(second.readOutbound());
			reply(second, echo, true);
			reply(second, readEcho(second, "set_group_todo"), true);
			assertTrue(OneBotServer.setGroupTodo(1, 42).isCompletedExceptionally());
			assertNull(first.readOutbound());
			assertNull(second.readOutbound());
		} finally {
			first.finishAndReleaseAll();
			second.finishAndReleaseAll();
		}
	}

	@Test void failureAndDisconnectCompleteExceptionally() {
		EmbeddedChannel channel = connect();
		try {
			var todo = OneBotServer.setGroupTodo(1, 42);
			reply(channel, readEcho(channel, "set_group_todo"), false);
			assertTrue(todo.isCompletedExceptionally());
			var pending = OneBotServer.sendGroupMessage(1, "local");
			readEcho(channel, "send_group_msg");
			channel.close();
			assertTrue(pending.isCompletedExceptionally());
		} finally {
			channel.finishAndReleaseAll();
		}
	}

	@Test void secretIsNotACarpetRule() {
		assertThrows(NoSuchFieldException.class, () -> CcuRules.class.getDeclaredField("oneBotWsToken"));
	}
}
