package net.rs256.optane.client.profile;

import java.util.Locale;

public enum ShaderPass {
    BEGIN, SHADOW_MAP, SHADOW_COMP, PREPARE,
    SOLID, CUTOUT, TRANSLUCENT, ENTITY_SUBMIT, FEATURES,
    HAND_DEPTH, TRANSLUCENT_DEPTH, DEFERRED, COMPOSITE, FINAL;

    static final ShaderPass[] ALL = values();
    final String column = "iris_" + name().toLowerCase(Locale.ROOT);

    public void start() {
        FrameMetrics row = FrameMetrics.current;
        if (row != null && row.shader != null) row.shader.start(this);
    }

    public void end() {
        FrameMetrics row = FrameMetrics.current;
        if (row != null && row.shader != null) row.shader.end(this);
    }
}
