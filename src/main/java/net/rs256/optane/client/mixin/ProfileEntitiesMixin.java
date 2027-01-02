package net.rs256.optane.client.mixin;

import net.rs256.optane.client.profile.ShaderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
abstract class ProfileEntitiesMixin {
    @Inject(method = "submitEntities", at = @At("HEAD"), require = 0)
    private void optane$startEntitySubmit(CallbackInfo ci) { ShaderPass.ENTITY_SUBMIT.start(); }

    @Inject(method = "submitEntities", at = @At("RETURN"), require = 0)
    private void optane$endEntitySubmit(CallbackInfo ci) { ShaderPass.ENTITY_SUBMIT.end(); }
}
