package com.example.examplemod;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import org.slf4j.Logger;

@Mod(ExampleMod.MODID)
public class ExampleMod {
    public static final String MODID = "moles_mechanics";
    private static final Logger LOGGER = LogUtils.getLogger();

    public ExampleMod(IEventBus modEventBus) {
        ModLoadingContext.get().getActiveContainer().registerConfig(
                net.neoforged.fml.config.ModConfig.Type.SERVER,
                ModConfig.SERVER_SPEC
        );
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerPayloads);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("HELLO FROM PREINIT");
    }
    private void registerPayloads(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                ToolChargePayload.TYPE,
                ToolChargePayload.STREAM_CODEC,
                ToolEvents::handleCharge
        );
        registrar.playToServer(
                ToolStrikePayload.TYPE,
                ToolStrikePayload.STREAM_CODEC,
                ToolEvents::handleToolStrike
        );
        registrar.playToServer(
                ToolEntityStrikePayload.TYPE,
                ToolEntityStrikePayload.STREAM_CODEC,
                ToolEvents::handleEntityStrike
        );
        registrar.playToServer(
                ToolAirStrikePayload.TYPE,
                ToolAirStrikePayload.STREAM_CODEC,
                ToolEvents::handleAirStrike
        );
        registrar.playToServer(
                ToolInstantBreakPayload.TYPE,
                ToolInstantBreakPayload.STREAM_CODEC,
                ToolEvents::handleInstantBreak
        );
    }
}