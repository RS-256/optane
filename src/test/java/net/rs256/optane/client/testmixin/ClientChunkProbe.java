package net.rs256.optane.client.testmixin;

import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import net.rs256.optane.client.config.ShadowBenchmark;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientChunkCache.class)
abstract class ClientChunkProbe {
    // Counting is a separate JVM run. The constant is false throughout the timing run.
    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/LevelChunk;",
            at = @At("HEAD"))
    private void optane$countLookups(CallbackInfoReturnable<LevelChunk> ci) {
        if (ShadowBenchmark.COUNT_LOOKUPS) ShadowBenchmark.lookups++;
    }
}
