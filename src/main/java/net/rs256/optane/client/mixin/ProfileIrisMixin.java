package net.rs256.optane.client.mixin;

import net.rs256.optane.client.profile.ShaderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// CompositeRenderer is reused by four independent passes. Identify each one by
// its caller, without parsing pack names, shaders or relying on invocation order.
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
abstract class ProfileIrisMixin {
    private static final String ALL = "Lnet/irisshaders/iris/pipeline/CompositeRenderer;renderAll()V";
    private static final String HAND = "Lnet/irisshaders/iris/targets/RenderTargets;copyPreHandDepth()V";
    private static final String TRANSLUCENT = "Lnet/irisshaders/iris/targets/RenderTargets;copyPreTranslucentDepth()V";
    private static final String FINAL = "Lnet/irisshaders/iris/pipeline/FinalPassRenderer;renderFinalPass()V";

    @Inject(method = "beginLevelRendering", at = @At(value = "INVOKE", target = ALL), require = 0)
    private void optane$startBegin(CallbackInfo ci) { ShaderPass.BEGIN.start(); }

    @Inject(method = "beginLevelRendering", at = @At(value = "INVOKE", target = ALL, shift = At.Shift.AFTER), require = 0)
    private void optane$endBegin(CallbackInfo ci) { ShaderPass.BEGIN.end(); }

    @Inject(method = "renderShadows", at = @At(value = "INVOKE", target = ALL), require = 0)
    private void optane$startPrepare(CallbackInfo ci) { ShaderPass.PREPARE.start(); }

    @Inject(method = "renderShadows", at = @At(value = "INVOKE", target = ALL, shift = At.Shift.AFTER), require = 0)
    private void optane$endPrepare(CallbackInfo ci) { ShaderPass.PREPARE.end(); }

    @Inject(method = "beginHand", at = @At(value = "INVOKE", target = HAND), require = 0)
    private void optane$startHandDepth(CallbackInfo ci) { ShaderPass.HAND_DEPTH.start(); }

    @Inject(method = "beginHand", at = @At(value = "INVOKE", target = HAND, shift = At.Shift.AFTER), require = 0)
    private void optane$endHandDepth(CallbackInfo ci) { ShaderPass.HAND_DEPTH.end(); }

    @Inject(method = "beginTranslucents", at = @At(value = "INVOKE", target = TRANSLUCENT), require = 0)
    private void optane$startTranslucentDepth(CallbackInfo ci) { ShaderPass.TRANSLUCENT_DEPTH.start(); }

    @Inject(method = "beginTranslucents", at = @At(value = "INVOKE", target = TRANSLUCENT, shift = At.Shift.AFTER), require = 0)
    private void optane$endTranslucentDepth(CallbackInfo ci) { ShaderPass.TRANSLUCENT_DEPTH.end(); }

    @Inject(method = "beginTranslucents", at = @At(value = "INVOKE", target = ALL), require = 0)
    private void optane$startDeferred(CallbackInfo ci) { ShaderPass.DEFERRED.start(); }

    @Inject(method = "beginTranslucents", at = @At(value = "INVOKE", target = ALL, shift = At.Shift.AFTER), require = 0)
    private void optane$endDeferred(CallbackInfo ci) { ShaderPass.DEFERRED.end(); }

    @Inject(method = "finalizeLevelRendering", at = @At(value = "INVOKE", target = ALL), require = 0)
    private void optane$startComposite(CallbackInfo ci) { ShaderPass.COMPOSITE.start(); }

    @Inject(method = "finalizeLevelRendering", at = @At(value = "INVOKE", target = ALL, shift = At.Shift.AFTER), require = 0)
    private void optane$endComposite(CallbackInfo ci) { ShaderPass.COMPOSITE.end(); }

    @Inject(method = "finalizeLevelRendering", at = @At(value = "INVOKE", target = FINAL), require = 0)
    private void optane$startFinal(CallbackInfo ci) { ShaderPass.FINAL.start(); }

    @Inject(method = "finalizeLevelRendering", at = @At(value = "INVOKE", target = FINAL, shift = At.Shift.AFTER), require = 0)
    private void optane$endFinal(CallbackInfo ci) { ShaderPass.FINAL.end(); }
}
