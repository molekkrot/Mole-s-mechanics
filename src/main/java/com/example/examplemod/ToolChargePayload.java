package com.example.examplemod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ToolChargePayload(boolean charging) implements CustomPacketPayload {
    public static final Type<ToolChargePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "tool_charge"));

    public static final StreamCodec<ByteBuf, ToolChargePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ToolChargePayload::charging,
            ToolChargePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
