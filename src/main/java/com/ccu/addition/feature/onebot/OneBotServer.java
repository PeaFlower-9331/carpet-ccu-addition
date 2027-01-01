package com.ccu.addition.feature.onebot;

import com.ccu.addition.CcuRules;
import com.ccu.addition.CcuServer;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.QueryStringDecoder;
import net.fabricmc.loader.api.FabricLoader;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.buffer.Unpooled;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * OneBot v11 反向 WebSocket 服务端（最小实现）。
 *
 * <p>OneBot 框架（NapCat / LLOneBot / go-cqhttp）作为客户端连到这里，连接建立后：</p>
 * <ul>
 *     <li>我们从服务端发动作（如 {@code send_group_msg}），靠 {@code echo} 关联回包；</li>
 *     <li>对端推来的事件/回包统一打印到日志，暂不做业务处理。</li>
 * </ul>
 *
 * <p>线程模型：Netty 自己的 boss/worker 线程做 IO；向外发消息可以从任意线程调用
 * {@link #sendGroupMessage(long, String)}，Netty 的 channel 写是线程安全的。</p>
 */
public final class OneBotServer {

	private static final Gson GSON = new Gson();

	private static final Set<Channel> CHANNELS = ConcurrentHashMap.newKeySet();

	private record Pending(Channel channel, CompletableFuture<JsonObject> result) {}
	private static final Map<String, Pending> PENDING = new ConcurrentHashMap<>();

	private static final long ACTION_TIMEOUT_SECONDS = 10;

	private static EventLoopGroup bossGroup;
	private static EventLoopGroup workerGroup;
	private static Channel serverChannel;

	private static boolean running = false;
	private static int runningPort = -1;
	private static String configuredToken;

	private OneBotServer() {
	}

	// ---------------------------------------------------------------- 生命周期

	/** 凭据只在启用和 /reload 时读取，绝不能通过 Carpet 规则同步。 */
	private static String readToken() {
		String token = System.getenv("CCU_ONEBOT_TOKEN");
		if (token != null && !token.isBlank()) return token.strip();
		Path path = FabricLoader.getInstance().getConfigDir().resolve("carpet-ccu-addition/onebot-token.txt");
		try {
			if (Files.isRegularFile(path)) {
				String value = Files.readString(path, StandardCharsets.UTF_8).strip();
				if (!value.isBlank() && value.lines().count() == 1) return value;
			}
		} catch (IOException e) {
			CcuServer.LOGGER.warn("无法读取 OneBot 令牌文件 {}", path, e);
		}
		CcuServer.LOGGER.warn("OneBot 未启动。请配置 CCU_ONEBOT_TOKEN 或 {}，然后 /reload", path);
		return "";
	}

	public static void reload() {
		stop();
		tick();
	}

	public static void tick() {
		if (!CcuRules.oneBotWsEnabled) {
			if (running || configuredToken != null) stop();
			return;
		}
		int port = clampPort(CcuRules.oneBotWsPort);
		if (running && port == runningPort) return;
		if (running) stop();
		if (configuredToken == null) configuredToken = readToken();
		if (!configuredToken.isEmpty()) start(port, configuredToken);
	}

	private static int clampPort(int port) {
		return Math.max(1, Math.min(65535, port));
	}

	private static void start(int port, String token) {
		try {
			bossGroup = new NioEventLoopGroup(1);
			workerGroup = new NioEventLoopGroup(2);
			ServerBootstrap bootstrap = new ServerBootstrap();
			bootstrap.group(bossGroup, workerGroup)
					.channel(NioServerSocketChannel.class)
					.childOption(ChannelOption.TCP_NODELAY, true)
					.childHandler(new ChannelInitializer<SocketChannel>() {
						@Override
						protected void initChannel(SocketChannel ch) {
							ChannelPipeline pipeline = ch.pipeline();
							pipeline.addLast(new HttpServerCodec());
							pipeline.addLast(new HttpObjectAggregator(65536));
							pipeline.addLast(new AuthHandler(token));
							pipeline.addLast(new WebSocketServerProtocolHandler("/", null, true));
							pipeline.addLast(new FrameHandler());
						}
					});
			serverChannel = bootstrap.bind("0.0.0.0", port).sync().channel();
			running = true;
			runningPort = port;
			CcuServer.LOGGER.info("OneBot WebSocket 服务端已启动：0.0.0.0:{}（路径 /）", port);
		} catch (Throwable e) {
			CcuServer.LOGGER.error("OneBot WebSocket 服务端启动失败（端口 {}）", port, e);
			stop();
		}
	}

	/**
	 * 停止服务并断开所有连接。
	 */
	public static void stop() {
		running = false;
		runningPort = -1;
		configuredToken = null;
		PENDING.values().forEach(p -> p.result().completeExceptionally(new IllegalStateException("OneBot stopped")));
		for (Channel channel : CHANNELS) {
			try {
				channel.close();
			} catch (Throwable ignored) {
			}
		}
		CHANNELS.clear();
		if (serverChannel != null) {
			try {
				serverChannel.close().sync();
			} catch (Throwable ignored) {
			}
			serverChannel = null;
		}
		if (bossGroup != null) {
			bossGroup.shutdownGracefully();
			bossGroup = null;
		}
		if (workerGroup != null) {
			workerGroup.shutdownGracefully();
			workerGroup = null;
		}
	}

	public static boolean isRunning() {
		return running;
	}

	public static int connectionCount() {
		return CHANNELS.size();
	}

	// ---------------------------------------------------------------- 对外接口

	/**
	 * 向 QQ 群发一条文本消息。
	 *
	 * @return 回包里的 {@code data.message_id}；没有唯一连接或调用失败时异常完成
	 */
	public static CompletableFuture<Long> sendGroupMessage(long groupId, String message) {
		return sendGroupMessage(singleClient(), groupId, message);
	}

	private static CompletableFuture<Long> sendGroupMessage(Channel client, long groupId, String message) {
		JsonObject params = new JsonObject();
		params.addProperty("group_id", groupId);
		params.addProperty("message", message);
		return sendAction(client, "send_group_msg", params).thenApply(json -> {
			JsonObject data = json.has("data") && json.get("data").isJsonObject()
					? json.getAsJsonObject("data") : null;
			if (data == null || !data.has("message_id")) {
				return null;
			}
			return data.get("message_id").getAsLong();
		});
	}

	/**
	 * 把群里的一条消息设置为群待办（NapCat 扩展接口）。
	 */
	public static CompletableFuture<JsonObject> setGroupTodo(long groupId, long messageId) {
		return setGroupTodo(singleClient(), groupId, messageId);
	}

	private static CompletableFuture<JsonObject> setGroupTodo(Channel client, long groupId, long messageId) {
		JsonObject params = new JsonObject();
		params.addProperty("group_id", groupId);
		params.addProperty("message_id", messageId);
		return sendAction(client, "set_group_todo", params);
	}

	/**
	 * 完成群待办（NapCat 扩展接口）。
	 */
	public static CompletableFuture<JsonObject> completeGroupTodo(long groupId, long messageId) {
		JsonObject params = new JsonObject();
		params.addProperty("group_id", groupId);
		params.addProperty("message_id", messageId);
		return sendAction("complete_group_todo", params);
	}

	/**
	 * 取消群待办（NapCat 扩展接口）。
	 */
	public static CompletableFuture<JsonObject> cancelGroupTodo(long groupId, long messageId) {
		JsonObject params = new JsonObject();
		params.addProperty("group_id", groupId);
		params.addProperty("message_id", messageId);
		return sendAction("cancel_group_todo", params);
	}

	/**
	 * 发送任意 OneBot 动作；回包按 {@code echo} 关联到这个 future。
	 */
	public static CompletableFuture<JsonObject> sendAction(String action, JsonObject params) {
		return sendAction(singleClient(), action, params);
	}

	// 未指定目标的调用只有一个在线客户端时才发送，不能随机选账号或向所有账号广播。
	private static Channel singleClient() {
		Channel[] clients = CHANNELS.toArray(Channel[]::new);
		return clients.length == 1 ? clients[0] : null;
	}

	private static CompletableFuture<JsonObject> sendAction(Channel client, String action, JsonObject params) {
		if (client == null || !client.isActive() || !CHANNELS.contains(client)) {
			return CompletableFuture.failedFuture(new IllegalStateException("OneBot requires one active target"));
		}
		JsonObject payload = new JsonObject();
		payload.addProperty("action", action);
		if (params != null) {
			payload.add("params", params);
		}
		String echo = UUID.randomUUID().toString();
		payload.addProperty("echo", echo);

		CompletableFuture<JsonObject> future = new CompletableFuture<>();
		Pending pending = new Pending(client, future);
		PENDING.put(echo, pending);
		future.orTimeout(ACTION_TIMEOUT_SECONDS, TimeUnit.SECONDS)
				.whenComplete((json, error) -> PENDING.remove(echo, pending));
		client.writeAndFlush(new TextWebSocketFrame(GSON.toJson(payload))).addListener(write -> {
			if (!write.isSuccess()) future.completeExceptionally(write.cause());
		});
		CcuServer.debug("OneBot -> %s", action);
		return future;
	}

	// ---------------------------------------------------------------- 连接处理

	/**
	 * 握手前校验 token：支持 {@code Authorization: Bearer xxx} 与 {@code ?access_token=xxx}。
	 */
	private static final class AuthHandler extends SimpleChannelInboundHandler<FullHttpRequest> {
		private final String token;

		private AuthHandler(String token) {
			this.token = token;
		}

		@Override
		protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) {
			String header = request.headers().get(HttpHeaderNames.AUTHORIZATION);
			QueryStringDecoder uri = new QueryStringDecoder(request.uri());
			List<String> values = uri.parameters().get("access_token");
			boolean valid = ("Bearer " + token).equals(header)
					|| (values != null && values.size() == 1 && token.equals(values.getFirst()));
			if (token.isBlank() || !valid) {
				byte[] body = "unauthorized".getBytes(StandardCharsets.UTF_8);
				ctx.writeAndFlush(new DefaultFullHttpResponse(HttpVersion.HTTP_1_1,
						HttpResponseStatus.UNAUTHORIZED, Unpooled.wrappedBuffer(body)))
						.addListener(f -> ctx.close());
				return;
			}
			request.setUri(uri.rawPath());
			ctx.fireChannelRead(request.retain());
		}
	}

	/**
	 * 处理 WebSocket 文本帧：打印事件/回包；握手完成时发一条测试消息。
	 */
	static final class FrameHandler extends SimpleChannelInboundHandler<TextWebSocketFrame> {

		@Override
		public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
			if (evt instanceof WebSocketServerProtocolHandler.HandshakeComplete complete) {
				String selfId = complete.requestHeaders().get("X-Self-ID");
				String role = complete.requestHeaders().get("X-Client-Role");
				CHANNELS.add(ctx.channel());
				CcuServer.LOGGER.info("OneBot 客户端已连接：自报 QQ={} 角色={} 连接数={}",
						selfId, role, CHANNELS.size());
				long group = CcuRules.oneBotTestGroup;
				if (group > 0) {
					String message = CcuRules.oneBotTestMessage == null ? "Carpet CCU OneBot 测试"
							: CcuRules.oneBotTestMessage;
					sendGroupMessage(ctx.channel(), group, message).whenComplete((messageId, error) -> {
						if (error != null || messageId == null) {
							CcuServer.LOGGER.warn("OneBot：测试消息发送失败：{}", error == null ? "没有 message_id" : error.toString());
							return;
						}
						CcuServer.LOGGER.info("OneBot：测试消息已发送，message_id={}", messageId);
						if (CcuRules.oneBotTestTodo) {
							setGroupTodo(ctx.channel(), group, messageId).whenComplete((result, todoError) -> {
								if (todoError != null) {
									CcuServer.LOGGER.warn("OneBot：设置群待办失败：{}", todoError.toString());
								} else {
									CcuServer.LOGGER.info("OneBot：群待办设置成功：{}", result);
								}
							});
						}
					});
				}
			}
			super.userEventTriggered(ctx, evt);
		}

		@Override
		public void channelInactive(ChannelHandlerContext ctx) throws Exception {
			CHANNELS.remove(ctx.channel());
			PENDING.values().forEach(p -> {
				if (p.channel() == ctx.channel()) {
					p.result().completeExceptionally(new IllegalStateException("OneBot disconnected"));
				}
			});
			CcuServer.LOGGER.info("OneBot 客户端断开，剩余连接数={}", CHANNELS.size());
			super.channelInactive(ctx);
		}

		@Override
		protected void channelRead0(ChannelHandlerContext ctx, TextWebSocketFrame frame) {
			String text = frame.text();
			try {
				JsonObject json = JsonParser.parseString(text).getAsJsonObject();
				if (json.has("echo")) {
					String echo = json.get("echo").getAsString();
					Pending pending = PENDING.get(echo);
					if (pending == null || pending.channel() != ctx.channel()) return;
					String status = json.has("status") && json.get("status").isJsonPrimitive()
							? json.get("status").getAsString() : "";
					String code = json.has("retcode") && json.get("retcode").isJsonPrimitive()
							? json.get("retcode").getAsString() : "";
					if ("ok".equals(status) && "0".equals(code)) {
						pending.result().complete(json);
					} else {
						// async 仅表示受理，不能把它当成设置待办成功。
						pending.result().completeExceptionally(new IllegalStateException(
								"OneBot status=" + status + ", retcode=" + code));
					}
				} else if (json.has("post_type")) {
					// 暂时不处理事件，只打印，确认协议通了
					CcuServer.debug("OneBot 事件：%s", text);
				} else {
					CcuServer.debug("OneBot 未知消息：%s", text);
				}
			} catch (Throwable e) {
				CcuServer.LOGGER.warn("OneBot：无法解析的消息 {}", text, e);
			}
		}

		@Override
		public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
			CcuServer.LOGGER.warn("OneBot 连接异常：{}", cause.toString());
			ctx.close();
		}
	}
}
