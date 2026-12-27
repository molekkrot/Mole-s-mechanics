package com.example.examplemod;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ToolInstantBreakPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<ToolInstantBreakPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "tool_instant_break"));

    public static final StreamCodec<ByteBuf, ToolInstantBreakPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ToolInstantBreakPayload::pos,
            ToolInstantBreakPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
