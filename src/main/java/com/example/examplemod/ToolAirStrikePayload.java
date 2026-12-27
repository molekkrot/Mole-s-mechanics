package com.example.examplemod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ToolAirStrikePayload(float charge) implements CustomPacketPayload {
    public static final Type<ToolAirStrikePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "tool_air_strike"));

    public static final StreamCodec<ByteBuf, ToolAirStrikePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, ToolAirStrikePayload::charge,
            ToolAirStrikePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
