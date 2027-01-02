package net.rs256.optane.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.jar.JarFile;

import static org.junit.jupiter.api.Assertions.*;

class ClientJarTest {
    @Test
    void shipsOnlyClientCodeWithOptionalSettingsUi() throws IOException {
        try (JarFile jar = new JarFile(System.getProperty("optane.test.jar"))) {
            String metadata = new String(jar.getInputStream(jar.getJarEntry("fabric.mod.json")).readAllBytes(),
                    StandardCharsets.UTF_8);
            JsonObject mod = JsonParser.parseString(metadata).getAsJsonObject();
            assertEquals("optane", mod.get("id").getAsString());
            assertEquals("client", mod.get("environment").getAsString());
            for (String locale : new String[] { "en_us", "ja_jp" }) {
                var entry = jar.getJarEntry("assets/optane/lang/" + locale + ".json");
                assertNotNull(entry);
                var messages = JsonParser.parseString(new String(jar.getInputStream(entry).readAllBytes(),
                        StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(messages.has("key.optane.record"));
                assertTrue(messages.has("optane.profile.saved"));
            }
            var mixin = mod.getAsJsonArray("mixins").get(0).getAsJsonObject();
            assertEquals("client", mixin.get("environment").getAsString());
            assertNotNull(jar.getJarEntry(mixin.get("config").getAsString()));
            assertNotNull(jar.getJarEntry("net/rs256/optane/client/mixin/EntityShadowMixin.class"));
            assertNull(jar.getJarEntry("optane.test.mixins.json"));
            assertEquals(System.getProperty("optane.test.minecraft"),
                    mod.getAsJsonObject("depends").get("minecraft").getAsString());
            JsonObject entrypoints = mod.getAsJsonObject("entrypoints");
            assertFalse(entrypoints.has("main"));
            for (String key : new String[] { "modmenu", "client" }) {
                String name = entrypoints.getAsJsonArray(key).get(0).getAsString();
                assertNotNull(jar.getJarEntry(name.replace('.', '/') + ".class"));
            }
            for (String id : new String[] { "modmenu", "yet_another_config_lib_v3" }) {
                assertTrue(mod.getAsJsonObject("suggests").has(id));
                assertFalse(mod.getAsJsonObject("depends").has(id));
            }
            for (var entry : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                assertTrue(entry.getName().startsWith("net/rs256/optane/client/"), entry.getName());
                String bytes = new String(jar.getInputStream(entry).readAllBytes(), StandardCharsets.ISO_8859_1);
                assertFalse(bytes.contains("net/minecraft/server/"), entry.getName());
                assertFalse(bytes.contains("net/fabricmc/fabric/api/networking/"), entry.getName());
            }
        }
    }
}
