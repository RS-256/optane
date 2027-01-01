package net.rs256.optane.client.terrain;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Keep Sodium signatures out of class loading on other client configurations. */
public final class TerrainPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        //? if >=26 {
        String supported = "0.9.4+mc26.4";
        //?} else {
        /*String supported = "0.8.12+mc1.21.11";
        *///?}
        var loader = FabricLoader.getInstance();
        var version = loader.getModContainer("sodium")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("absent");
        boolean supportedVersion = version.equals(supported);
        LoggerFactory.getLogger("Optane").info("Sodium {} – terrain hook eligible: {}", version, supportedVersion);
        return supportedVersion;
    }

    @Override public void onLoad(String pkg) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
