package net.rs256.optane.client.mixin;

import net.minecraft.client.Minecraft;
import net.rs256.optane.client.profile.DebugProfiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class ProfileFrameMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void optane$frame(CallbackInfo ci) {
        DebugProfiler.frame((Minecraft)(Object)this);
    }
}
