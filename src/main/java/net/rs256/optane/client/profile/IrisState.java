package net.rs256.optane.client.profile;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Method;
import java.util.Optional;

// Resolve optional classes only when a capture is requested. A reload replaces
// the pack instance even if its display name stays the same.
record IrisState(int active, String name, Method current, Object pack) {
    static IrisState capture() {
        if (!FabricLoader.getInstance().isModLoaded("iris"))
            return new IrisState(0, "absent", null, null);
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Method current = iris.getMethod("getCurrentPack");
            Object pack = value(current);
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            boolean active = (boolean) api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
            if (!active) return new IrisState(0, "off", current, pack);
            String name = String.valueOf(iris.getMethod("getCurrentPackName").invoke(null));
            return new IrisState(1, name.replaceAll("\\p{Cntrl}", "_"), current, pack);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return new IrisState(-1, "unknown", null, null);
        }
    }

    private static Object value(Method current) throws ReflectiveOperationException {
        return ((Optional<?>) current.invoke(null)).orElse(null);
    }

    boolean changed() {
        try {
            return current != null && value(current) != pack;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return true;
        }
    }
}
