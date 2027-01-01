package net.rs256.optane.client.terrain.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.rs256.optane.client.terrain.BatchTrial;
import net.rs256.optane.client.terrain.TerrainTrial;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer", remap = false)
abstract class CompareTerrain {
    //? if >=26 {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Ljava/lang/System;currentTimeMillis()J"))
    private long optane$time(long actual) {
    //?} else {
    /*@ModifyExpressionValue(method = "setModelMatrixUniforms", at = @At(value = "INVOKE", target = "Ljava/lang/System;currentTimeMillis()J"))
    private static long optane$time(long actual) {
    *///?}
        return BatchTrial.time == 0 ? actual : BatchTrial.time;
    }

    @WrapMethod(method = "render")
    private void optane$compare(ChunkRenderMatrices matrices,
            //? if <26 {
            /*net.caffeinemc.mods.sodium.client.gl.device.CommandList commands,
            *///?}
            ChunkRenderListIterable lists, TerrainRenderPass pass, CameraTransform camera, FogParameters fog, boolean sort,
            //? if >=26 {
            com.mojang.renderpearl.api.commands.RenderPass rp, com.mojang.renderpearl.api.buffers.GpuBufferSlice globals,
            com.mojang.renderpearl.api.buffers.GpuBuffer times, net.minecraft.client.renderer.oit.OitStage stage, boolean flag,
            //?} else {
            /*com.mojang.blaze3d.textures.GpuSampler sampler,
            *///?}
            Operation<Void> original) {
        boolean verify = BatchTrial.ENABLED && TerrainTrial.verifying && pass == DefaultTerrainRenderPasses.SOLID;
        //? if >=26 {
        if (verify) BatchTrial.verify(() -> original.call(matrices, lists, pass, camera, fog, sort, rp, globals, times, stage, flag));
        original.call(matrices, lists, pass, camera, fog, sort, rp, globals, times, stage, flag);
        //?} else {
        /*if (verify) BatchTrial.verify(() -> original.call(matrices, commands, lists, pass, camera, fog, sort, sampler));
        original.call(matrices, commands, lists, pass, camera, fog, sort, sampler);
        *///?}
    }
}
