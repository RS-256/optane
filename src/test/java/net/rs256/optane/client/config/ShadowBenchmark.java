package net.rs256.optane.client.config;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.Heightmap;
import net.rs256.optane.client.OptaneClient;
import net.rs256.optane.client.testmixin.ShadowInvoker;

import java.util.List;
import java.util.Random;

public final class ShadowBenchmark implements FabricClientGameTest {
    public static final boolean COUNT_LOOKUPS = Boolean.getBoolean("optane.countLookups");
    public static int lookups;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            context.waitFor(client -> client.level != null && client.player != null
                    && client.level.hasChunkAt(new BlockPos(-1, 0, -1))
                    && client.level.hasChunkAt(new BlockPos(0, 0, 0)), 600);
            context.runOnClient(ShadowBenchmark::run);
        }
        System.out.println("Optane shadow benchmark passed (count=" + COUNT_LOOKUPS + ")");
    }

    private static void run(Minecraft client) {
        OptaneConfig config = OptaneClient.config();
        boolean master = config.isEnabled();
        boolean shadows = config.shadowChunks();
        boolean vanilla = client.options.entityShadows().get();
        try {
            config.setEnabled(true);
            client.options.entityShadows().set(true);
            for (Scene scene : Scene.values()) {
                Sample[] samples = samples(client, scene);
                verify(client, scene, samples, config);
                if (!COUNT_LOOKUPS) ShadowTiming.measure(client, scene, samples, config);
            }
        } finally {
            config.setEnabled(master);
            config.setShadowChunks(shadows);
            client.options.entityShadows().set(vanilla);
        }
    }

    enum Scene { MIXED, COW, CORNER, SINGLE }

    record Sample(ShadowInvoker renderer, EntityRenderState state) {
        void extract(Minecraft client) {
            renderer.optane$extractShadow(state, client, client.level);
        }
    }

    private static Sample[] samples(Minecraft client, Scene scene) {
        Random random = new Random(256);
        Sample[] samples = new Sample[256];
        for (int i = 0; i < samples.length; i++) {
            // Superflat test world. The two sides of zero exercise negative coordinates.
            boolean cow = scene == Scene.COW || (scene == Scene.MIXED && i % 2 == 0);
            EntityRenderState key = new EntityRenderState();
            key.entityType = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(cow ? "cow" : "item"));
            var renderer = client.getEntityRenderDispatcher().getRenderer(key);
            EntityRenderState state = renderer.createRenderState();
            state.entityType = key.entityType;
            double x = random.nextDouble(-9, 9);
            double z = random.nextDouble(-9, 9);
            if (scene == Scene.CORNER) {
                x = z = 0; // Four distinct chunks for a small item shadow.
            } else if (scene == Scene.SINGLE) {
                x = Math.floor(x) + 0.5;
                z = Math.floor(z) + 0.5;
            }
            state.x = x;
            state.z = z;
            state.y = client.level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            state.distanceToCameraSq = x * x + z * z + 4;
            if (scene == Scene.MIXED) {
                state.isInvisible = i % 17 == 0;
                if (i % 13 == 0) state.distanceToCameraSq = 400;
            }
            samples[i] = new Sample((ShadowInvoker) renderer, state);
        }
        return samples;
    }

    private static void verify(Minecraft client, Scene scene, Sample[] samples, OptaneConfig config) {
        int before = 0, after = 0, pieces = 0;
        for (Sample sample : samples) {
            config.setShadowChunks(false);
            lookups = 0;
            sample.extract(client);
            before += lookups;
            float radius = sample.state.shadowRadius;
            var expected = List.copyOf(sample.state.shadowPieces);
            pieces += expected.size();

            config.setShadowChunks(true);
            lookups = 0;
            sample.extract(client);
            after += lookups;
            // ShadowPiece is a record containing ordered offsets, shape and alpha.
            if (radius != sample.state.shadowRadius || !expected.equals(sample.state.shadowPieces)) {
                throw new AssertionError("Shadow output changed in " + scene + " at " + sample.state.x + ", " + sample.state.z);
            }
        }
        if (pieces == 0) throw new AssertionError("Empty shadow fixture: " + scene);
        if (COUNT_LOOKUPS) {
            boolean reuse = scene == Scene.MIXED || scene == Scene.COW;
            if (after <= 0 || (reuse ? after >= before : after != before)) {
                throw new AssertionError("Unexpected lookups for " + scene + ": " + before + " -> " + after);
            }
            System.out.printf("OPTANE_CHECK,%s,%d,%d,%d,%d%n", scene, samples.length, pieces, before, after);
        }
    }
}
