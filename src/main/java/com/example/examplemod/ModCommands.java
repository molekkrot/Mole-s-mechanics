package com.example.examplemod;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.math.BigInteger;

@EventBusSubscriber(modid = ExampleMod.MODID)
public final class ModCommands {
    private static final long MAX_LIFETIME_TICKS = 999_999L;
    private static final SimpleCommandExceptionType INVALID_LIFETIME =
            new SimpleCommandExceptionType(Component.literal(
                    "Lifetime must be a positive whole number or infinity."
            ));

    private ModCommands() {}

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal(ExampleMod.MODID)
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("blockCrackLifetime")
                                .then(Commands.argument("lifetime", StringArgumentType.word())
                                        .executes(context -> setLifetime(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "lifetime")
                                        ))))
        );
    }

    private static int setLifetime(CommandSourceStack source, String value) throws CommandSyntaxException {
        long ticks = parseLifetime(value);
        ToolEvents.setBlockCrackLifetime(ticks);

        String lifetimeText = ticks == Long.MAX_VALUE ? "infinity" : ticks + " ticks";
        source.sendSuccess(() -> Component.literal("Block crack lifetime set to " + lifetimeText + "."), true);
        return Command.SINGLE_SUCCESS;
    }

    private static long parseLifetime(String value) throws CommandSyntaxException {
        if (value.equalsIgnoreCase("inf") || value.equalsIgnoreCase("infinity")) {
            return Long.MAX_VALUE;
        }
        if (!value.matches("[0-9]+")) {
            throw INVALID_LIFETIME.create();
        }

        BigInteger number = new BigInteger(value);
        if (number.signum() <= 0) {
            throw INVALID_LIFETIME.create();
        }
        if (number.compareTo(BigInteger.valueOf(MAX_LIFETIME_TICKS)) > 0) {
            return Long.MAX_VALUE;
        }
        return number.longValueExact();
    }
}
