package net.rs256.optane.client.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.Heightmap;
import net.rs256.optane.client.OptaneClient;
import net.rs256.optane.client.testmixin.ShadowInvoker;

import java.util.List;
import java.util.Random;

public final class ProfileFixtures {
    private ProfileFixtures() {}

    // Extract render states only. No entities are added to the level.
    public static void measure(Minecraft mc) {
        OptaneConfig config = OptaneClient.config();
        var random = new Random(256);
        var samples = new ShadowBenchmark.Sample[256];
        int pieces = 0;
        for (int i = 0; i < samples.length; i++) {
            var key = new EntityRenderState();
            key.entityType = BuiltInRegistries.ENTITY_TYPE.getValue(
                    Identifier.withDefaultNamespace(i % 2 == 0 ? "cow" : "item"));
            var renderer = mc.getEntityRenderDispatcher().getRenderer(key);
            var state = renderer.createRenderState();
            state.entityType = key.entityType;
            double x = random.nextDouble(-8, 8);
            double z = random.nextDouble(-8, 8);
            state.x = mc.player.getX() + x;
            state.z = mc.player.getZ() + z;
            state.y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING,
                    (int) Math.floor(state.x), (int) Math.floor(state.z));
            state.distanceToCameraSq = x * x + z * z + 4;
            samples[i] = new ShadowBenchmark.Sample((ShadowInvoker) renderer, state);
            config.setShadowChunks(false);
            samples[i].extract(mc);
            var expected = List.copyOf(state.shadowPieces);
            pieces += expected.size();
            config.setShadowChunks(true);
            samples[i].extract(mc);
            if (!expected.equals(state.shadowPieces)) throw new AssertionError("Shadow output differs");
        }
        if (pieces == 0) throw new AssertionError("No shadow fixture output");
        System.out.println("PROFILE_SHADOW_PIECES," + pieces);
        ShadowTiming.measure(mc, ShadowBenchmark.Scene.MIXED, samples, config);
        config.setShadowChunks(false);
    }
}
