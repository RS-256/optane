package net.rs256.optane.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.level.Level;
import net.rs256.optane.client.profile.FrameMetrics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class ProfileShadowMixin {
    @Inject(method = "extractShadow", at = @At("HEAD"), require = 0)
    private void optane$start(CallbackInfo ci) {
        FrameMetrics row = FrameMetrics.current;
        if (row != null) row.shadowStart = System.nanoTime();
    }

    @Inject(method = "extractShadow", at = @At("RETURN"), require = 0)
    private void optane$finish(EntityRenderState state, Minecraft mc, Level level, CallbackInfo ci) {
        FrameMetrics row = FrameMetrics.current;
        if (row == null) return;
        row.shadowNs += System.nanoTime() - row.shadowStart;
        row.shadowCalls++;
        row.pieces += state.shadowPieces.size();
    }
}
