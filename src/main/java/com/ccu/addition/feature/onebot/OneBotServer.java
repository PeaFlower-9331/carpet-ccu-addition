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
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.buffer.Unpooled;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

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

	private static EventLoopGroup bossGroup;
	private static EventLoopGroup workerGroup;
	private static Channel serverChannel;

	private static boolean running = false;
	private static int runningPort = -1;
	private static String runningToken = "";

	private OneBotServer() {
	}

	// ---------------------------------------------------------------- 生命周期

	/**
	 * 每 20 刻对账一次：规则开关/端口/token 变了就重启服务。
	 */
	public static void tick() {
		if (!CcuRules.oneBotWsEnabled) {
			if (running) {
				stop();
			}
			return;
		}
		int port = clampPort(CcuRules.oneBotWsPort);
		String token = CcuRules.oneBotWsToken == null ? "" : CcuRules.oneBotWsToken;
		if (running && port == runningPort && token.equals(runningToken)) {
			return;
		}
		if (running) {
			stop();
		}
		start(port, token);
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
			runningToken = token;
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
		runningToken = "";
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
	 * @return 是否有已连接的 OneBot 客户端接收这次调用
	 */
	public static boolean sendGroupMessage(long groupId, String message) {
		JsonObject params = new JsonObject();
		params.addProperty("group_id", groupId);
		params.addProperty("message", message);
		return sendAction("send_group_msg", params);
	}

	/**
	 * 发送任意 OneBot 动作，回包会打印在日志里。
	 */
	public static boolean sendAction(String action, JsonObject params) {
		if (CHANNELS.isEmpty()) {
			CcuServer.LOGGER.warn("OneBot：没有已连接的客户端，动作 {} 未发送", action);
			return false;
		}
		JsonObject payload = new JsonObject();
		payload.addProperty("action", action);
		if (params != null) {
			payload.add("params", params);
		}
		String echo = UUID.randomUUID().toString();
		payload.addProperty("echo", echo);
		TextWebSocketFrame frame = new TextWebSocketFrame(GSON.toJson(payload));
		for (Channel channel : CHANNELS) {
			channel.writeAndFlush(frame.retainedDuplicate());
		}
		frame.release();
		CcuServer.LOGGER.info("OneBot -> {}", payload);
		return true;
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
			if (!token.isEmpty()) {
				String header = request.headers().get(HttpHeaderNames.AUTHORIZATION);
				String expected = "Bearer " + token;
				String uri = request.uri();
				boolean queryOk = uri.contains("access_token=" + token);
				if (!expected.equals(header) && !queryOk) {
					byte[] body = "unauthorized".getBytes(StandardCharsets.UTF_8);
					ctx.writeAndFlush(new DefaultFullHttpResponse(HttpVersion.HTTP_1_1,
							HttpResponseStatus.UNAUTHORIZED, Unpooled.wrappedBuffer(body)))
							.addListener(f -> ctx.close());
					return;
				}
			}
			ctx.fireChannelRead(request.retain());
		}
	}

	/**
	 * 处理 WebSocket 文本帧：打印事件/回包；握手完成时发一条测试消息。
	 */
	private static final class FrameHandler extends SimpleChannelInboundHandler<TextWebSocketFrame> {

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
					sendGroupMessage(group, message);
				}
			}
			super.userEventTriggered(ctx, evt);
		}

		@Override
		public void channelInactive(ChannelHandlerContext ctx) throws Exception {
			CHANNELS.remove(ctx.channel());
			CcuServer.LOGGER.info("OneBot 客户端断开，剩余连接数={}", CHANNELS.size());
			super.channelInactive(ctx);
		}

		@Override
		protected void channelRead0(ChannelHandlerContext ctx, TextWebSocketFrame frame) {
			String text = frame.text();
			try {
				JsonObject json = JsonParser.parseString(text).getAsJsonObject();
				if (json.has("echo")) {
					CcuServer.LOGGER.info("OneBot 回包：status={} retcode={} echo={} data={}",
							json.has("status") ? json.get("status") : null,
							json.has("retcode") ? json.get("retcode") : null,
							json.get("echo"),
							json.has("data") ? json.get("data") : null);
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
