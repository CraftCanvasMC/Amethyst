package io.canvasmc.amethyst.mod.common.mixin;

import io.canvasmc.amethyst.mod.common.TrafficHandler;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
abstract class ConnectionMixin {

    @Shadow
    @Final
    private PacketFlow receiving;

    @Unique
    @Nullable
    private TrafficHandler amethyst$traffic;

    @Inject(method = "channelActive", at = @At("HEAD"))
    private void amethyst$open(final ChannelHandlerContext context, final CallbackInfo ci) {
        if (receiving == PacketFlow.SERVERBOUND) {
            amethyst$traffic = new TrafficHandler((Connection) (Object) this);
            context.pipeline().addFirst("amethyst", amethyst$traffic);
        }
    }

    @Inject(
        method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
        at = @At("HEAD")
    )
    private void amethyst$packetIn(final ChannelHandlerContext context, final Packet<?> packet, final CallbackInfo ci) {
        if (amethyst$traffic != null) {
            amethyst$traffic.packet(packet, true);
        }
    }

    @Inject(method = "doSendPacket", at = @At("HEAD"))
    private void amethyst$packetOut(
        final Packet<?> packet,
        @Nullable
        final ChannelFutureListener listener,
        final boolean flush,
        final CallbackInfo ci
    ) {
        if (amethyst$traffic != null) {
            amethyst$traffic.packet(packet, false);
        }
    }
}
