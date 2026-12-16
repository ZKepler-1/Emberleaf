package dev.emberleaf.neoforge;

import com.mojang.brigadier.Command;
import dev.emberleaf.EmberleafConstants;
import dev.emberleaf.client.EmberleafClient;
import dev.emberleaf.client.config.EmberleafPreset;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = EmberleafConstants.MOD_ID, dist = Dist.CLIENT)
public final class EmberleafNeoForgeClient {
    public EmberleafNeoForgeClient(IEventBus modBus, ModContainer container) {
        EmberleafClient.initialize(new NeoForgePlatform());

        container.registerExtensionPoint(
                IConfigScreenFactory.class,
                (modContainer, parent) -> EmberleafClient.createConfigScreen(parent)
        );

        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            KeyMapping.Category category = new KeyMapping.Category(EmberleafClient.KEY_CATEGORY_ID);
            event.registerCategory(category);
            for (KeyMapping mapping : EmberleafClient.createKeyMappings(category)) {
                event.register(mapping);
            }
        });

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) ->
                EmberleafClient.onClientTick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) ->
                EmberleafClient.onClientDisconnect());

        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) -> {
            var presetNode = Commands.literal("preset");
            for (EmberleafPreset preset : EmberleafPreset.values()) {
                presetNode.then(Commands.literal(preset.id).executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> EmberleafClient.applyPresetWithFeedback(preset), false);
                    return Command.SINGLE_SUCCESS;
                }));
            }

            event.getDispatcher().register(Commands.literal("emberleaf")
                    .executes(ctx -> {
                        EmberleafClient.scheduleOpenConfigScreen();
                        return Command.SINGLE_SUCCESS;
                    })
                    .then(Commands.literal("config").executes(ctx -> {
                        EmberleafClient.scheduleOpenConfigScreen();
                        return Command.SINGLE_SUCCESS;
                    }))
                    .then(Commands.literal("compare")
                            .executes(ctx -> {
                                ctx.getSource().sendSuccess(EmberleafClient::toggleCompareWithFeedback, false);
                                return Command.SINGLE_SUCCESS;
                            })
                            .then(Commands.literal("on").executes(ctx -> {
                                ctx.getSource().sendSuccess(() -> EmberleafClient.setCompareWithFeedback(false), false);
                                return Command.SINGLE_SUCCESS;
                            }))
                            .then(Commands.literal("off").executes(ctx -> {
                                ctx.getSource().sendSuccess(() -> EmberleafClient.setCompareWithFeedback(true), false);
                                return Command.SINGLE_SUCCESS;
                            })))
                    .then(presetNode)
                    .then(Commands.literal("status").executes(ctx -> {
                        ctx.getSource().sendSuccess(EmberleafClient::formatStatus, false);
                        return Command.SINGLE_SUCCESS;
                    }))
                    .then(Commands.literal("reset").executes(ctx -> {
                        ctx.getSource().sendSuccess(EmberleafClient::resetWithFeedback, false);
                        return Command.SINGLE_SUCCESS;
                    })));
        });
    }
}
