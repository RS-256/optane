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
import net.rs256.optane.client.profile.FrameMetrics;
import net.rs256.optane.client.profile.ShaderPass;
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
        FrameMetrics row = pass == DefaultTerrainRenderPasses.SOLID ? FrameMetrics.current : null;
        if (optane$batch != null && pass == DefaultTerrainRenderPasses.SOLID) {
            long t = row == null ? 0 : row.prepStart();
            boolean queued = optane$batch.enqueue(region.getResources().getGeometryBuffer(), batch, bytes);
            if (row != null) row.prepared(t);
            if (queued) return;
        }
        long t = row == null ? 0 : System.nanoTime();
        original.call(target, bytes);
        if (row != null) row.uploaded(t, 20);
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

    @Unique
    private static void optane$shaderTerrain(TerrainRenderPass pass, boolean begin) {
        if (FrameMetrics.current == null) return;
        ShaderPass stage;
        if (pass == DefaultTerrainRenderPasses.SOLID) stage = ShaderPass.SOLID;
        else if (pass == DefaultTerrainRenderPasses.CUTOUT) stage = ShaderPass.CUTOUT;
        else if (pass == DefaultTerrainRenderPasses.TRANSLUCENT) stage = ShaderPass.TRANSLUCENT;
        else return;
        if (begin) stage.start();
        else stage.end();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void optane$start(CallbackInfo ci, @Local(argsOnly = true) TerrainRenderPass pass) {
        optane$shaderTerrain(pass, true);
        FrameMetrics row = pass == DefaultTerrainRenderPasses.SOLID ? FrameMetrics.current : null;
        if (row != null) row.startSolid(TerrainSupport.standardPass());
        optane$active = pass == DefaultTerrainRenderPasses.SOLID && TerrainSupport.enabled();
        long t = row == null ? 0 : row.prepStart();
        boolean overhead = optane$active || optane$batch != null;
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
        if (row != null && (overhead || optane$batch != null)) row.prepared(t);
        if (row != null) row.setupStart = System.nanoTime();
    }

    // The first and last iterator checks delimit pipeline setup and teardown.
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;hasNext()Z"), require = 0)
    private void optane$iteration(CallbackInfo ci) {
        FrameMetrics row = FrameMetrics.current;
        if (row != null && row.solidStart != 0) {
            long now = System.nanoTime();
            if (row.loopEnd == 0) row.edgeNs += now - row.setupStart;
            row.loopEnd = now;
            row.loopSubmit = row.submitNs;
        }
    }

    @Inject(method = "render", at = @At("RETURN"), require = 0)
    private void optane$end(CallbackInfo ci, @Local(argsOnly = true) TerrainRenderPass pass) {
        FrameMetrics row = FrameMetrics.current;
        if (row != null && pass == DefaultTerrainRenderPasses.SOLID) row.endSolid();
        optane$shaderTerrain(pass, false);
    }

    @Inject(method = "fillCommandBuffer", at = @At("HEAD"), require = 0)
    private static void optane$fillStart(CallbackInfo ci, @Local(argsOnly = true) TerrainRenderPass pass) {
        FrameMetrics row = FrameMetrics.current;
        if (row != null && pass == DefaultTerrainRenderPasses.SOLID) row.fillStart = System.nanoTime();
    }

    @Inject(method = "fillCommandBuffer", at = @At("RETURN"), require = 0)
    private static void optane$fillEnd(CallbackInfo ci, @Local(argsOnly = true) TerrainRenderPass pass) {
        FrameMetrics row = FrameMetrics.current;
        if (row != null && pass == DefaultTerrainRenderPasses.SOLID) {
            row.fillNs += System.nanoTime() - row.fillStart;
            row.fills++;
        }
    }

    //? if >=26 {
    @Inject(method = "prepare", at = @At("HEAD"), require = 0)
    private void optane$prepareStart(CallbackInfo ci) {
        if (FrameMetrics.current != null) FrameMetrics.current.prepareStart = System.nanoTime();
    }

    @Inject(method = "prepare", at = @At("RETURN"), require = 0)
    private void optane$prepareEnd(CallbackInfo ci) {
        FrameMetrics row = FrameMetrics.current;
        if (row != null) row.allPrepareNs += System.nanoTime() - row.prepareStart;
    }
    //?} else {
    /*@Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion$DeviceResources;prepareChunkData(Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;)Lnet/caffeinemc/mods/sodium/client/gl/buffer/GlBuffer;"), require = 0)
    private void optane$fade(CallbackInfo ci) {
        FrameMetrics row = FrameMetrics.current;
        if (row != null && row.solidStart != 0) row.fadeStart = System.nanoTime();
    }

    @Inject(method = "setModelMatrixUniforms", at = @At("HEAD"), require = 0)
    private static void optane$uniformStart(CallbackInfo ci) {
        FrameMetrics row = FrameMetrics.current;
        if (row != null && row.solidStart != 0) {
            row.constantsStart = System.nanoTime();
            if (row.fadeStart != 0) row.fadeNs += row.constantsStart - row.fadeStart;
            row.fadeStart = 0;
        }
    }

    @Inject(method = "setModelMatrixUniforms", at = @At("RETURN"), require = 0)
    private static void optane$uniformEnd(CallbackInfo ci) {
        FrameMetrics row = FrameMetrics.current;
        if (row != null && row.solidStart != 0) row.uploaded(row.constantsStart, 0);
    }
    *///?}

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
        FrameMetrics row = pass == DefaultTerrainRenderPasses.SOLID ? FrameMetrics.current : null;
        if (row != null) row.regions++;
        //? if >=26 {
        if (optane$batch != null && pass == DefaultTerrainRenderPasses.SOLID && optane$batch.consumed()) return;
        //?} else {
        /*if (optane$batch != null && pass == DefaultTerrainRenderPasses.SOLID) {
            long t = row == null ? 0 : row.prepStart();
            boolean handled = optane$batch.draw(commands, tessellation, batch);
            if (row != null) row.prepared(t);
            if (handled) return;
        }
        *///?}
        long prep = row != null && optane$active ? row.prepStart() : 0;
        boolean conditional = optane$active && optane$occlusion.begin(matrices, camera, region, lists);
        if (row != null && optane$active) row.prepared(prep);
        long t = row == null ? 0 : System.nanoTime();
        try {
            //? if >=26 {
            original.call(batch, context);
            //?} else {
            /*original.call(commands, tessellation, batch);
            *///?}
        } finally {
            if (conditional) {
                long end = FrameMetrics.begin();
                optane$occlusion.endConditional();
                if (row != null) row.probeNs += System.nanoTime() - end;
            }
            if (row != null) row.submitted(t, batch.size);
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
