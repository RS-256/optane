package net.rs256.optane.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.rs256.optane.client.profile.DebugProfiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class ProfileWorldMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"), require = 0)
    private void optane$start(CallbackInfo ci) { DebugProfiler.stamp(0); }

    @Inject(method = "renderLevel", at = @At("RETURN"), require = 0)
    private void optane$end(CallbackInfo ci) { DebugProfiler.stamp(1); }
}
