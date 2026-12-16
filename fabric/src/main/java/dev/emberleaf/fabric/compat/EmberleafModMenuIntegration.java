package dev.emberleaf.fabric.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.emberleaf.client.EmberleafClient;

/**
 * Optional Mod Menu integration (never loaded unless Mod Menu is installed).
 */
public final class EmberleafModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return EmberleafClient::createConfigScreen;
    }
}
