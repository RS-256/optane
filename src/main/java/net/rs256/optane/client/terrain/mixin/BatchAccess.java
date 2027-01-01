package net.rs256.optane.client.terrain.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//? if >=26 {
@Mixin(value = net.caffeinemc.mods.sodium.client.gpu.device.batch.GLDrawBatch.class, remap = false)
//?} else {
/*@Mixin(value = net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch.class, remap = false)
*///?}
public interface BatchAccess {
    @Accessor("pElementPointer") long optane$offsets();
    @Accessor("pElementCount") long optane$counts();
    @Accessor("pBaseVertex") long optane$bases();
}
