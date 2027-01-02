package net.rs256.optane.client.mixin;

import net.rs256.optane.client.profile.ShaderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderer", remap = false)
abstract class ProfileShadowMapMixin {
    @Inject(method = "renderShadows", at = @At("HEAD"), require = 0)
    private void optane$startShadowMap(CallbackInfo ci) { ShaderPass.SHADOW_MAP.start(); }

    @Inject(method = "renderShadows", at = @At("RETURN"), require = 0)
    private void optane$endShadowMap(CallbackInfo ci) { ShaderPass.SHADOW_MAP.end(); }

}

// The caller moved from renderShadows to renderShadowPass between Iris versions.
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowCompositeRenderer", remap = false)
abstract class ProfileShadowCompositeMixin {
    @Inject(method = "renderAll", at = @At("HEAD"), require = 0)
    private void optane$startShadowComp(CallbackInfo ci) { ShaderPass.SHADOW_COMP.start(); }

    @Inject(method = "renderAll", at = @At("RETURN"), require = 0)
    private void optane$endShadowComp(CallbackInfo ci) { ShaderPass.SHADOW_COMP.end(); }
}
