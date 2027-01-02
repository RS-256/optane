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
    private static final String COMP = "Lnet/irisshaders/iris/shadows/ShadowCompositeRenderer;renderAll()V";

    @Inject(method = "renderShadows", at = @At("HEAD"), require = 0)
    private void optane$startShadowMap(CallbackInfo ci) { ShaderPass.SHADOW_MAP.start(); }

    @Inject(method = "renderShadows", at = @At("RETURN"), require = 0)
    private void optane$endShadowMap(CallbackInfo ci) { ShaderPass.SHADOW_MAP.end(); }

    @Inject(method = "renderShadows", at = @At(value = "INVOKE", target = COMP), require = 0)
    private void optane$startShadowComp(CallbackInfo ci) { ShaderPass.SHADOW_COMP.start(); }

    @Inject(method = "renderShadows", at = @At(value = "INVOKE", target = COMP, shift = At.Shift.AFTER), require = 0)
    private void optane$endShadowComp(CallbackInfo ci) { ShaderPass.SHADOW_COMP.end(); }
}
