package fr.levelsfr.cobblemonpokesnackscontrols.fabric;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class FabricMetadataTest {
    @Test
    void fabricDeclaresTheJadeEntrypointAsAnOptionalIntegration() throws IOException {
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(FabricMetadataTest.class.getResourceAsStream("/fabric.mod.json")),
                StandardCharsets.UTF_8)) {
            var metadata = JsonParser.parseReader(reader).getAsJsonObject();
            var jade = metadata.getAsJsonObject("entrypoints").getAsJsonArray("jade");
            assertEquals(1, jade.size());
            assertEquals("fr.levelsfr.cobblemonpokesnackscontrols.compat.jade.PokeSnackJadePlugin",
                    jade.get(0).getAsString());
            assertFalse(metadata.getAsJsonObject("depends").has("jade"));
        }
    }
}
