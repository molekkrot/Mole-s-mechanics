package com.example.examplemod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ToolEntityStrikePayload(int entityId, float charge) implements CustomPacketPayload {
    public static final Type<ToolEntityStrikePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "tool_entity_strike"));

    public static final StreamCodec<ByteBuf, ToolEntityStrikePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ToolEntityStrikePayload::entityId,
            ByteBufCodecs.FLOAT, ToolEntityStrikePayload::charge,
            ToolEntityStrikePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
