package net.rs256.optane.client.terrain.mixin;

import net.rs256.optane.client.terrain.BatchTrial;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26 {
@Mixin(value = net.rs256.optane.client.terrain.RegionBatch.class, remap = false)
//?} else {
/*@Mixin(value = net.rs256.optane.client.terrain.IndexedBatch.class, remap = false)
*///?}
abstract class CheckBatch {
    //? if >=26 {
    @Shadow private int regions;

    @Inject(method = "flush", at = @At("HEAD"))
    private void optane$count(CallbackInfo ci) {
        if (regions > 0) BatchTrial.merged(regions);
    }
    //?} else {
    /*@Inject(method = "submit", at = @At("HEAD"))
    private void optane$count(CallbackInfo ci,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true)
            net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch batch) {
        BatchTrial.merged(batch.size);
    }
    *///?}
}
