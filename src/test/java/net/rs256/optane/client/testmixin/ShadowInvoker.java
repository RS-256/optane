package net.rs256.optane.client.testmixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityRenderer.class)
public interface ShadowInvoker {
    @Invoker("extractShadow")
    void optane$extractShadow(EntityRenderState state, Minecraft client, Level level);
}
