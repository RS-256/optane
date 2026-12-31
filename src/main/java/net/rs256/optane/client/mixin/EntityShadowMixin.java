package net.rs256.optane.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.rs256.optane.client.OptaneClient;
import net.rs256.optane.client.config.OptaneConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
abstract class EntityShadowMixin {
    // @Share is local to this invocation, even across nested renders and exceptional exits.
    @WrapOperation(method = "extractShadow", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getChunk(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/chunk/ChunkAccess;"))
    private ChunkAccess optane$shadowChunk(Level level, BlockPos pos, Operation<ChunkAccess> lookup,
                                          @Share("lastChunk") LocalRef<LevelChunk> last) {
        // Only an enabled lookup on this extraction's client level can populate last.
        LevelChunk previous = last.get();
        if (previous != null) {
            var origin = previous.getPos();
            // Clearing the low four bits rounds down to the chunk origin, including for negative X/Z.
            if (origin.getMinBlockX() == (pos.getX() & ~15) && origin.getMinBlockZ() == (pos.getZ() & ~15)) {
                return previous;
            }
        } else {
            OptaneConfig config = OptaneClient.config();
            if (config == null || !config.useShadowChunks() || level.getClass() != ClientLevel.class) {
                return lookup.call(level, pos);
            }
        }

        ChunkAccess chunk = lookup.call(level, pos);
        // Exclude missing-chunk sentinels, custom chunks and alternate levels.
        last.set(chunk != null && chunk.getClass() == LevelChunk.class && ((LevelChunk) chunk).getLevel() == level
                ? (LevelChunk) chunk : null);
        return chunk;
    }
}
