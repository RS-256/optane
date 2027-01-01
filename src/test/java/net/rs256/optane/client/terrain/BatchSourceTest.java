package net.rs256.optane.client.terrain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BatchSourceTest {
    private static final String PREFIX = "_push_constants_instance.";
    private static final String SOURCE = "#version 330\nvoid main(){\n"
            + "vec3 pos=" + PREFIX + "u_RegionOffset;\n"
            + "int time=" + PREFIX + "u_CurrentTime;\n"
            + "uint id=" + PREFIX + "u_RegionID;\n}";

    @Test
    void convertsAllThreePerDrawInputs() {
        String result = BatchSource.adapt(SOURCE);
        assertTrue(result.contains("intBitsToFloat(optaneData[gl_DrawIDARB].xyz)"));
        assertTrue(result.contains("optaneData[gl_DrawIDARB].w"));
        assertTrue(result.contains("uint(optaneIds[gl_DrawIDARB])"));
        assertFalse(result.contains(PREFIX));
    }

    @Test
    void refusesUnsupportedLayouts() {
        assertNull(BatchSource.adapt(SOURCE.replace("330", "430")));
        assertNull(BatchSource.adapt(SOURCE.replace("u_RegionID", "other")));
        assertNull(BatchSource.adapt(SOURCE + PREFIX + "extra"));
        assertNull(BatchSource.adapt(SOURCE + "gl_DrawIDARB"));
    }
}
