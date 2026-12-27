package com.example.examplemod;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ToolStrikePayload(BlockPos pos, int face, float charge) implements CustomPacketPayload {

    public static final Type<ToolStrikePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "tool_strike"));

    public static final StreamCodec<ByteBuf, ToolStrikePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ToolStrikePayload::pos,
            ByteBufCodecs.VAR_INT, ToolStrikePayload::face,
            ByteBufCodecs.FLOAT, ToolStrikePayload::charge,
            ToolStrikePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
