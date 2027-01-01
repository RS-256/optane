package net.rs256.optane.client.terrain.mixin;

import net.rs256.optane.client.terrain.OcclusionPass;
import net.rs256.optane.client.terrain.TerrainTrial;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = OcclusionPass.class, remap = false)
abstract class CheckOcclusion {
    @Inject(method = "startConditional", at = @At("HEAD"), cancellable = true)
    private void optane$verify(int id, CallbackInfo ci) {
        if (TerrainTrial.verifying) {
            TerrainTrial.checkProxy(id);
            ci.cancel();
        }
    }

    @Inject(method = "endConditional", at = @At("HEAD"), cancellable = true)
    private void optane$finish(CallbackInfo ci) {
        if (TerrainTrial.verifying) {
            TerrainTrial.checkReference();
            ci.cancel();
        }
    }
}
