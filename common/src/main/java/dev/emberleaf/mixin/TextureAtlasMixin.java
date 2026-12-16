package dev.emberleaf.mixin;

import dev.emberleaf.client.render.EmberleafSpriteRegistry;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Refreshes Emberleaf's primitive sprite UV cache whenever the vanilla particles TextureAtlas reloads.
 */
@Mixin(TextureAtlas.class)
public abstract class TextureAtlasMixin {
    @Shadow
    public abstract Identifier location();

    @Inject(method = "upload", at = @At("TAIL"))
    private void emberleaf$onAtlasUpload(SpriteLoader.Preparations preparations, CallbackInfo ci) {
        if (TextureAtlas.LOCATION_PARTICLES.equals(this.location())) {
            EmberleafSpriteRegistry.reloadFromAtlas((TextureAtlas) (Object) this);
        }
    }
}
