package dev.emberleaf.fabric;

import com.mojang.brigadier.Command;
import dev.emberleaf.client.EmberleafClient;
import dev.emberleaf.client.config.EmberleafPreset;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;

public final class EmberleafFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EmberleafClient.initialize(new FabricPlatform());

        KeyMapping.Category category = KeyMapping.Category.register(EmberleafClient.KEY_CATEGORY_ID);
        for (KeyMapping mapping : EmberleafClient.createKeyMappings(category)) {
            KeyMappingHelper.registerKeyMapping(mapping);
        }

        ClientTickEvents.END_CLIENT_TICK.register(EmberleafClient::onClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> EmberleafClient.onClientDisconnect());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            var presetNode = ClientCommands.literal("preset");
            for (EmberleafPreset preset : EmberleafPreset.values()) {
                presetNode.then(ClientCommands.literal(preset.id).executes(ctx -> {
                    ctx.getSource().sendFeedback(EmberleafClient.applyPresetWithFeedback(preset));
                    return Command.SINGLE_SUCCESS;
                }));
            }

            dispatcher.register(ClientCommands.literal("emberleaf")
                    .executes(ctx -> {
                        EmberleafClient.scheduleOpenConfigScreen();
                        return Command.SINGLE_SUCCESS;
                    })
                    .then(ClientCommands.literal("config").executes(ctx -> {
                        EmberleafClient.scheduleOpenConfigScreen();
                        return Command.SINGLE_SUCCESS;
                    }))
                    .then(ClientCommands.literal("compare")
                            .executes(ctx -> {
                                ctx.getSource().sendFeedback(EmberleafClient.toggleCompareWithFeedback());
                                return Command.SINGLE_SUCCESS;
                            })
                            .then(ClientCommands.literal("on").executes(ctx -> {
                                ctx.getSource().sendFeedback(EmberleafClient.setCompareWithFeedback(false));
                                return Command.SINGLE_SUCCESS;
                            }))
                            .then(ClientCommands.literal("off").executes(ctx -> {
                                ctx.getSource().sendFeedback(EmberleafClient.setCompareWithFeedback(true));
                                return Command.SINGLE_SUCCESS;
                            })))
                    .then(presetNode)
                    .then(ClientCommands.literal("status").executes(ctx -> {
                        ctx.getSource().sendFeedback(EmberleafClient.formatStatus());
                        return Command.SINGLE_SUCCESS;
                    }))
                    .then(ClientCommands.literal("reset").executes(ctx -> {
                        ctx.getSource().sendFeedback(EmberleafClient.resetWithFeedback());
                        return Command.SINGLE_SUCCESS;
                    })));
        });
    }
}
