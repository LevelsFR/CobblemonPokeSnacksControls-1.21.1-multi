package fr.levelsfr.cobblemonpokesnackscontrols.snack;

import com.ourstory.oscobblemon.pokemon.PokemonSnapshot;
import fr.levelsfr.cobblemonpokesnackscontrols.config.SnackControlConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SnackSpawnHistoryTest {
    @Test
    void finalBiteAndLateRemovalDoNotRecreateOrEraseAnotherSnacksHistory() {
        SnackActivityManager manager = new SnackActivityManager(SnackControlConfig::new);
        SnackSpawnHistory history = new SnackSpawnHistory();
        BlockPos position = new BlockPos(32, 64, -16);
        Object original = new Object();
        Object replacement = new Object();
        var firstSpawn = spawn("pikachu");
        var secondSpawn = spawn("eevee");

        manager.registerResolved(Level.OVERWORLD, position, null, 1, original);
        history.rememberIfTracked(manager, Level.OVERWORLD, position, original, firstSpawn);
        assertSame(firstSpawn, history.lastSpawn(Level.OVERWORLD, position).orElseThrow());

        manager.unregister(Level.OVERWORLD, position, original);
        history.remove(Level.OVERWORLD, position, original);
        history.rememberIfTracked(manager, Level.OVERWORLD, position, original, firstSpawn);
        assertTrue(history.lastSpawn(Level.OVERWORLD, position).isEmpty());

        manager.registerResolved(Level.OVERWORLD, position, null, 2, replacement);
        history.rememberIfTracked(manager, Level.OVERWORLD, position, replacement, secondSpawn);
        history.remove(Level.OVERWORLD, position, original);
        history.rememberIfTracked(manager, Level.OVERWORLD, position, original, firstSpawn);
        assertSame(secondSpawn, history.lastSpawn(Level.OVERWORLD, position).orElseThrow());

        history.stopTracking();
        assertTrue(history.lastSpawn(Level.OVERWORLD, position).isEmpty());
    }

    @Test
    void rareAlertClassificationRecognizesShinyAlphaAndMarksIndependently() {
        assertFalse(spawn("pikachu").isRare());
        assertTrue(spawn("pikachu", true, false, List.of()).isRare());
        assertTrue(spawn("pikachu", false, true, List.of()).isRare());
        assertTrue(spawn("pikachu", false, false, List.of("cobblemon:mark_time_lunchtime")).isRare());
    }

    private static SnackSpawnHistory.RecentSpawn spawn(String species) {
        return spawn(species, false, false, List.of());
    }

    private static SnackSpawnHistory.RecentSpawn spawn(String species, boolean shiny, boolean alpha, List<String> marks) {
        var snapshot = new PokemonSnapshot(UUID.randomUUID(), ResourceLocation.fromNamespaceAndPath("cobblemon", species),
                "", Set.of(), Component.literal(species), ResourceLocation.fromNamespaceAndPath("cobblemon", "poke_ball"),
                shiny, alpha, 5, 10, 10, null);
        return new SnackSpawnHistory.RecentSpawn(snapshot, marks);
    }
}
