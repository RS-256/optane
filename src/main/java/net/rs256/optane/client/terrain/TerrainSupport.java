package net.rs256.optane.client.terrain;

import net.fabricmc.loader.api.FabricLoader;
import net.rs256.optane.client.OptaneClient;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

public final class TerrainSupport {
    private static final BooleanSupplier STANDARD_PASS = irisGuard();

    private TerrainSupport() {}

    public static boolean enabled() {
        var config = OptaneClient.config();
        return config != null && config.useTerrainOcclusion() && standardPass();
    }

    public static boolean batching() {
        var config = OptaneClient.config();
        return config != null && config.useTerrainBatching() && standardPass();
    }

    private static boolean standardPass() {
        //? if >=26 {
        if (net.caffeinemc.mods.sodium.client.gpu.device.backend.DrawBackend.BACKEND
                != net.caffeinemc.mods.sodium.client.gpu.device.backend.DrawBackend.OPENGL) return false;
        //?}
        return STANDARD_PASS.getAsBoolean();
    }

    private static BooleanSupplier irisGuard() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) return () -> true;
        try {
            Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object api = type.getMethod("getInstance").invoke(null);
            Method shaders = type.getMethod("isShaderPackInUse");
            Method shadows = type.getMethod("isRenderingShadowPass");
            return () -> {
                try {
                    return Boolean.FALSE.equals(shaders.invoke(api)) && Boolean.FALSE.equals(shadows.invoke(api));
                } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
                    return false;
                }
            };
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            LoggerFactory.getLogger("Optane").warn("Cannot verify Iris render pass, disabling terrain occlusion", error);
            return () -> false;
        }
    }
}
