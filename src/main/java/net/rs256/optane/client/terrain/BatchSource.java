package net.rs256.optane.client.terrain;

final class BatchSource {
    // Two uniform vectors per draw at most, even on drivers without scalar packing.
    static final int LIMIT = 112;
    private static final String PREFIX = "_push_constants_instance.";

    private BatchSource() {}

    static String adapt(String source) {
        if (!source.startsWith("#version 330") || source.contains("gl_DrawID")
                || source.contains("gl_BaseInstance") || !source.contains("void main()")) return null;
        String body = source;
        for (String key : new String[] {"u_RegionOffset", "u_CurrentTime", "u_RegionID"}) {
            if (!source.contains(PREFIX + key)) return null;
        }
        body = body.replace(PREFIX + "u_RegionOffset", "intBitsToFloat(optaneData[gl_DrawIDARB].xyz)")
                .replace(PREFIX + "u_CurrentTime", "optaneData[gl_DrawIDARB].w")
                .replace(PREFIX + "u_RegionID", "uint(optaneIds[gl_DrawIDARB])");
        if (body.contains(PREFIX)) return null;
        int start = body.indexOf('\n') + 1;
        if (start == 0) return null;
        return (body.substring(0, start) + "#extension GL_ARB_shader_draw_parameters : require\n"
                + body.substring(start)).replace("void main()", "uniform ivec4 optaneData[" + LIMIT
                + "];\nuniform int optaneIds[" + LIMIT + "];\nvoid main()");
    }
}
