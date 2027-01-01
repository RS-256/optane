package net.rs256.optane.client.terrain.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.rs256.optane.client.terrain.OcclusionPass;
import net.rs256.optane.client.terrain.TerrainSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DefaultChunkRenderer.class, remap = false)
abstract class TerrainMixin {
    //? if >=26 {
    private static final String DRAW = "Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;draw(Lnet/caffeinemc/mods/sodium/client/gpu/device/context/DrawContext;)V";
    //?} else {
    /*private static final String DRAW = "Lnet/caffeinemc/mods/sodium/client/render/chunk/DefaultChunkRenderer;executeDrawBatch(Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;Lnet/caffeinemc/mods/sodium/client/gl/tessellation/GlTessellation;Lnet/caffeinemc/mods/sodium/client/gl/device/MultiDrawBatch;)V";
    *///?}

    @Unique private OcclusionPass optane$occlusion;
    @Unique private boolean optane$active;
    //? if >=26 {
    @Unique private net.rs256.optane.client.terrain.RegionBatch optane$batch;

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/commands/RenderPass;pushConstants(Ljava/nio/ByteBuffer;)V"), require = 0)
    private void optane$constants(com.mojang.renderpearl.api.commands.RenderPass target,
                                  java.nio.ByteBuffer bytes, Operation<Void> original,
                                  @Local(argsOnly = true) TerrainRenderPass pass, @Local RenderRegion region,
                                  @Local net.caffeinemc.mods.sodium.client.gpu.device.batch.MultiDrawBatch batch) {
        if (optane$batch != null && pass == DefaultTerrainRenderPasses.SOLID
                && optane$batch.enqueue(region.getResources().getGeometryBuffer(), batch, bytes)) return;
        original.call(target, bytes);
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/gpu/device/context/DrawContext;endDraw()V"))
    private void optane$flush(CallbackInfo ci) {
        if (optane$batch != null) optane$batch.flush();
    }
    //?}
    //? if <26 {
    /*@Unique private net.rs256.optane.client.terrain.IndexedBatch optane$batch;
    *///?}

    @Inject(method = "render", at = @At("HEAD"))
    private void optane$start(CallbackInfo ci, @Local(argsOnly = true) TerrainRenderPass pass) {
        optane$active = pass == DefaultTerrainRenderPasses.SOLID && TerrainSupport.enabled();
        if (pass == DefaultTerrainRenderPasses.SOLID) {
            if (TerrainSupport.batching()) {
                //? if >=26 {
                if (optane$batch == null) optane$batch = new net.rs256.optane.client.terrain.RegionBatch();
                //?} else {
                /*if (optane$batch == null) optane$batch = new net.rs256.optane.client.terrain.IndexedBatch();
                *///?}
                optane$batch.start();
            } else if (optane$batch != null) {
                optane$batch.close();
                optane$batch = null;
            }
        }
        if (optane$active) {
            if (optane$occlusion == null) optane$occlusion = new OcclusionPass();
            optane$occlusion.reset();
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = DRAW), require = 0)
    private void optane$draw(
            //? if >=26 {
            net.caffeinemc.mods.sodium.client.gpu.device.batch.MultiDrawBatch batch,
            net.caffeinemc.mods.sodium.client.gpu.device.context.DrawContext context,
            //?} else {
            /*net.caffeinemc.mods.sodium.client.gl.device.CommandList commands,
            net.caffeinemc.mods.sodium.client.gl.tessellation.GlTessellation tessellation,
            net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch batch,
            *///?}
            Operation<Void> original, @Local RenderRegion region,
            @Local(argsOnly = true) ChunkRenderMatrices matrices,
            @Local(argsOnly = true) CameraTransform camera,
            @Local(argsOnly = true) ChunkRenderListIterable lists,
            @Local(argsOnly = true) TerrainRenderPass pass) {
        //? if >=26 {
        if (optane$batch != null && pass == DefaultTerrainRenderPasses.SOLID && optane$batch.consumed()) return;
        //?} else {
        /*if (optane$batch != null && pass == DefaultTerrainRenderPasses.SOLID
                && optane$batch.draw(commands, tessellation, batch)) return;
        *///?}
        boolean conditional = optane$active && optane$occlusion.begin(matrices, camera, region, lists);
        try {
            //? if >=26 {
            original.call(batch, context);
            //?} else {
            /*original.call(commands, tessellation, batch);
            *///?}
        } finally {
            if (conditional) optane$occlusion.endConditional();
        }
    }

    @Inject(method = "delete", at = @At("HEAD"))
    private void optane$release(CallbackInfo ci) {
        if (optane$occlusion != null) optane$occlusion.close();
        if (optane$batch != null) {
            optane$batch.close();
            optane$batch = null;
        }
    }
}
