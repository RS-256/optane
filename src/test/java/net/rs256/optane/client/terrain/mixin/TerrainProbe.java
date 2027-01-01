package net.rs256.optane.client.terrain.mixin;

import net.rs256.optane.client.terrain.TerrainTrial;
import net.rs256.optane.client.terrain.BatchTrial;

import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer", remap = false, priority = 1100)
abstract class TerrainProbe {
    //? if >=26 {
    private static final String DRAW = "Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;draw(Lnet/caffeinemc/mods/sodium/client/gpu/device/context/DrawContext;)V";
    //?} else {
    /*private static final String DRAW = "Lnet/caffeinemc/mods/sodium/client/render/chunk/DefaultChunkRenderer;executeDrawBatch(Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;Lnet/caffeinemc/mods/sodium/client/gl/tessellation/GlTessellation;Lnet/caffeinemc/mods/sodium/client/gl/device/MultiDrawBatch;)V";
    *///?}

    @Inject(method = "render", at = @At(value = "INVOKE", target = DRAW))
    private void optane$begin(CallbackInfo ci, @Local RenderRegion region, @Local(argsOnly = true) TerrainRenderPass pass) {
        BatchTrial.bindTarget();
        if (BatchTrial.collecting && pass == DefaultTerrainRenderPasses.SOLID)
            BatchTrial.countOriginal(region.getCachedBatch(pass).size);
        if (TerrainTrial.probing && pass == DefaultTerrainRenderPasses.SOLID) {
            TerrainTrial.before(region, region.getResources().getGeometryBuffer(), region.getCachedBatch(pass).size);
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = DRAW, shift = At.Shift.AFTER))
    private void optane$end(CallbackInfo ci) {
        BatchTrial.checkTarget();
        TerrainTrial.after();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void optane$endPass(CallbackInfo ci, @Local(argsOnly = true) TerrainRenderPass pass) {
        if (pass == DefaultTerrainRenderPasses.SOLID) TerrainTrial.solidPass();
    }
}
