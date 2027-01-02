package io.canvasmc.amethyst.mod.common;

import io.canvasmc.amethyst.monitor.ConnectionTraffic;
import io.canvasmc.amethyst.monitor.NetworkModule;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import org.jspecify.annotations.Nullable;

public final class TrafficHandler extends ChannelDuplexHandler {

    private final Connection connection;

    @Nullable
    private ConnectionTraffic<Connection> traffic;

    public TrafficHandler(final Connection connection) {
        this.connection = connection;
    }

    public void packet(final Packet<?> packet, final boolean in) {
        if (packet instanceof BundlePacket<?> bundle) {
            bundle.subPackets().forEach((part) -> packet(part, in));
            return;
        }

        final NetworkModule<Connection, Packet<?>> network = NetworkModule.active();
        if (network != null) {
            traffic = network.traffic(connection, traffic);
            network.packet(traffic, packet, in);
        }
    }

    private void bytes(final Object message, final boolean in) {
        final NetworkModule<Connection, Packet<?>> network = NetworkModule.active();
        if (network != null && message instanceof ByteBuf bytes) {
            traffic = network.traffic(connection, traffic);
            traffic.bytes(bytes.readableBytes(), in);
        }
    }

    @Override
    public void write(final ChannelHandlerContext context, final Object message, final ChannelPromise promise) {
        bytes(message, false);
        context.write(message, promise);
    }

    @Override
    public void channelInactive(final ChannelHandlerContext context) {
        if (traffic != null) {
            traffic.close();
        }

        context.fireChannelInactive();
    }

    @Override
    public void channelRead(final ChannelHandlerContext context, final Object message) {
        bytes(message, true);
        context.fireChannelRead(message);
    }
}
