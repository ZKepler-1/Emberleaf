package dev.emberleaf.mixin;

import dev.emberleaf.client.EmberleafClient;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minimal, non-destructive hook into Minecraft 26.3's ParticleEngine lifecycle and RenderPearl extraction.
 * Does not cancel or replace any vanilla, Sodium, or Iris code paths.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Shadow
    protected ClientLevel level;

    @Inject(method = "tick", at = @At("TAIL"))
    private void emberleaf$onTick(CallbackInfo ci) {
        EmberleafClient.onParticleTick(this.level);
    }

    @Inject(method = "extract", at = @At("TAIL"))
    private void emberleaf$onExtract(
            ParticlesRenderState renderState,
            Frustum frustum,
            Camera camera,
            float partialTick,
            CallbackInfo ci
    ) {
        EmberleafClient.onParticleExtract(renderState, frustum, camera, partialTick);
    }

    @Inject(method = "clearParticles", at = @At("TAIL"))
    private void emberleaf$onClearParticles(CallbackInfo ci) {
        EmberleafClient.onClearParticles();
    }

    @Inject(method = "setLevel", at = @At("TAIL"))
    private void emberleaf$onSetLevel(ClientLevel newLevel, CallbackInfo ci) {
        EmberleafClient.onLevelChanged(newLevel);
    }
}
