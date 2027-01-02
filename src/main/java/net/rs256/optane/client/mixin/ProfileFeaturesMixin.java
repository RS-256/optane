package net.rs256.optane.client.mixin;

import net.rs256.optane.client.profile.ShaderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.renderer.feature.FeatureRenderDispatcher.class)
abstract class ProfileFeaturesMixin {
    //? if >=26 {
    @Inject(method = "renderAllFeatures", at = @At("HEAD"), require = 0)
    private static void optane$startFeatures(CallbackInfo ci) { ShaderPass.FEATURES.start(); }

    @Inject(method = "renderAllFeatures", at = @At("RETURN"), require = 0)
    private static void optane$endFeatures(CallbackInfo ci) { ShaderPass.FEATURES.end(); }
    //?} else {
    /*@Inject(method = "renderAllFeatures", at = @At("HEAD"), require = 0)
    private void optane$startFeatures(CallbackInfo ci) { ShaderPass.FEATURES.start(); }

    @Inject(method = "renderAllFeatures", at = @At("RETURN"), require = 0)
    private void optane$endFeatures(CallbackInfo ci) { ShaderPass.FEATURES.end(); }
    *///?}
}
