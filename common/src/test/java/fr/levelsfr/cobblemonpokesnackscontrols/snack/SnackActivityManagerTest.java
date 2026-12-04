package fr.levelsfr.cobblemonpokesnackscontrols.snack;

import fr.levelsfr.cobblemonpokesnackscontrols.config.SnackControlConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SnackActivityManagerTest {
    @Test
    void nativeAreasOverlapAtExactlySixteenBlocks() {
        assertTrue(NativeSnackArea.forPokeSnack(new BlockPos(0, 64, 0))
                .overlaps(NativeSnackArea.forPokeSnack(new BlockPos(16, 64, 0))));
    }

    @Test
    void nativeAreasDoNotOverlapAtSeventeenBlocks() {
        assertFalse(NativeSnackArea.forPokeSnack(new BlockPos(0, 64, 0))
                .overlaps(NativeSnackArea.forPokeSnack(new BlockPos(17, 64, 0))));
    }

    @Test
    void nativeAreasOverlapVertically() {
        assertTrue(NativeSnackArea.forPokeSnack(new BlockPos(0, 64, 0))
                .overlaps(NativeSnackArea.forPokeSnack(new BlockPos(0, 80, 0))));
    }

    @Test
    void overlappingAreasFormATransitiveClusterAndUseOldestFirst() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        manager.register(Level.OVERWORLD, new BlockPos(0, 64, 0), null);
        manager.register(Level.OVERWORLD, new BlockPos(16, 64, 0), null);
        manager.register(Level.OVERWORLD, new BlockPos(32, 64, 0), null);

        assertTrue(manager.state(Level.OVERWORLD, new BlockPos(0, 64, 0)).orElseThrow().active());
        assertTrue(manager.state(Level.OVERWORLD, new BlockPos(16, 64, 0)).orElseThrow().active());

        SnackRuntimeState standby = manager.state(Level.OVERWORLD, new BlockPos(32, 64, 0)).orElseThrow();
        assertFalse(standby.active());
        assertEquals(1, standby.queuePosition());
        assertEquals(3, standby.clusterSize());
    }

    @Test
    void nativePokeSnackRadiusIsEightBlocks() {
        assertEquals(8, NativeSnackArea.NATIVE_POKE_SNACK_HORIZONTAL_RADIUS);
        assertEquals(8, NativeSnackArea.NATIVE_POKE_SNACK_VERTICAL_RADIUS);
    }

    @Test
    void nearestQueueReturnsOrderedClusterEntries() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.maxActiveSnacksPerCluster = 1;
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        BlockPos first = new BlockPos(0, 64, 0);
        BlockPos second = new BlockPos(16, 64, 0);
        BlockPos distant = new BlockPos(100, 64, 0);

        manager.register(Level.OVERWORLD, first, null, 1);
        manager.register(Level.OVERWORLD, second, null, 2);
        manager.register(Level.OVERWORLD, distant, null, 3);

        SnackActivityManager.QueueView queue = manager.nearestQueue(Level.OVERWORLD, new BlockPos(3, 64, 0)).orElseThrow();

        assertEquals(2, queue.clusterSize());
        assertEquals(1, queue.activeSnacks());
        assertEquals(1, queue.standbySnacks());
        assertEquals(first, queue.states().get(0).key().position());
        assertEquals(second, queue.states().get(1).key().position());
    }

    @Test
    void nearestStateReturnsClosestTrackedSnackInDimension() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        BlockPos overworldFar = new BlockPos(100, 64, 0);
        BlockPos overworldNear = new BlockPos(8, 64, 0);
        BlockPos netherCloser = new BlockPos(1, 64, 0);

        manager.register(Level.OVERWORLD, overworldFar, null, 1);
        manager.register(Level.OVERWORLD, overworldNear, null, 2);
        manager.register(Level.NETHER, netherCloser, null, 3);

        SnackRuntimeState nearest = manager.nearestState(Level.OVERWORLD, new BlockPos(0, 64, 0)).orElseThrow();

        assertEquals(overworldNear, nearest.key().position());
    }

    @Test
    void statsExposeTrackedClustersDimensionsAndLargestCluster() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.maxActiveSnacksPerCluster = 1;
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        manager.register(Level.OVERWORLD, new BlockPos(0, 64, 0), null, 1);
        manager.register(Level.OVERWORLD, new BlockPos(16, 64, 0), null, 2);
        manager.register(Level.OVERWORLD, new BlockPos(100, 64, 0), null, 3);
        manager.register(Level.NETHER, new BlockPos(0, 64, 0), null, 4);

        SnackActivityManager.Stats stats = manager.stats();

        assertEquals(4, stats.trackedSnacks());
        assertEquals(3, stats.activeSnacks());
        assertEquals(1, stats.standbySnacks());
        assertEquals(3, stats.clusters());
        assertEquals(2, stats.dimensions());
        assertEquals(2, stats.largestCluster());
        assertTrue(stats.recomputes() > 0);
    }

    @Test
    void firstStandbySnackTakesOverWhenAnActiveSnackDisappears() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        BlockPos first = new BlockPos(0, 64, 0);
        BlockPos second = new BlockPos(16, 64, 0);
        BlockPos third = new BlockPos(32, 64, 0);

        manager.register(Level.OVERWORLD, first, null);
        manager.register(Level.OVERWORLD, second, null);
        manager.register(Level.OVERWORLD, third, null);
        manager.unregister(Level.OVERWORLD, first);

        assertTrue(manager.state(Level.OVERWORLD, third).orElseThrow().active());
        assertEquals(2, manager.state(Level.OVERWORLD, third).orElseThrow().activeInCluster());
    }

    @Test
    void newestFirstUsesNewestSnacksAsActiveCapacity() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.activationOrder = SnackControlConfig.ActivationOrder.NEWEST_FIRST;
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        BlockPos first = new BlockPos(0, 64, 0);
        BlockPos second = new BlockPos(16, 64, 0);
        BlockPos third = new BlockPos(32, 64, 0);

        manager.register(Level.OVERWORLD, first, null, 1);
        manager.register(Level.OVERWORLD, second, null, 2);
        manager.register(Level.OVERWORLD, third, null, 3);

        assertFalse(manager.state(Level.OVERWORLD, first).orElseThrow().active());
        assertTrue(manager.state(Level.OVERWORLD, second).orElseThrow().active());
        assertTrue(manager.state(Level.OVERWORLD, third).orElseThrow().active());
        assertEquals(
                List.of(third, second),
                manager.activeConsumptionCandidates(Level.OVERWORLD, first, third).stream()
                        .map(state -> state.key().position())
                        .toList()
        );
    }

    @Test
    void newestFirstWithOneSlotKeepsTheOlderSnackIneligible() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.maxActiveSnacksPerCluster = 1;
        config.activity.activationOrder = SnackControlConfig.ActivationOrder.NEWEST_FIRST;
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        BlockPos first = new BlockPos(0, 64, 0);
        BlockPos second = new BlockPos(8, 64, 0);

        manager.register(Level.OVERWORLD, first, null, 1);
        manager.register(Level.OVERWORLD, second, null, 2);

        assertFalse(manager.state(Level.OVERWORLD, first).orElseThrow().active());
        assertTrue(manager.state(Level.OVERWORLD, second).orElseThrow().active());
        assertEquals(
                List.of(second),
                manager.activeConsumptionCandidates(Level.OVERWORLD, first, first).stream()
                        .map(state -> state.key().position())
                        .toList()
        );
    }

    @Test
    void dimensionsAreSeparateEvenAtSamePosition() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.maxActiveSnacksPerCluster = 1;
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos position = new BlockPos(0, 64, 0);

        manager.register(Level.OVERWORLD, position, null, 1);
        manager.register(Level.NETHER, position, null, 2);

        assertTrue(manager.state(Level.OVERWORLD, position).orElseThrow().active());
        assertTrue(manager.state(Level.NETHER, position).orElseThrow().active());
    }

    @Test
    void registrationIsIdempotentAndCanRestoreSequence() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos position = new BlockPos(0, 64, 0);

        manager.register(Level.OVERWORLD, position, null, 42);
        SnackRuntimeState firstState = manager.state(Level.OVERWORLD, position).orElseThrow();
        long recomputes = manager.diagnosticRecomputeCount();
        SnackRuntimeState repeatedState = manager.register(Level.OVERWORLD, position, null, 42);

        assertEquals(1, manager.snapshot().size());
        assertSame(firstState, repeatedState);
        assertEquals(recomputes, manager.diagnosticRecomputeCount());
        assertEquals(42, manager.state(Level.OVERWORLD, position).orElseThrow().placementSequence());
    }

    @Test
    void duplicatedPersistedSequenceIsRepairedForDifferentSnacks() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos original = new BlockPos(0, 64, 0);
        BlockPos clone = new BlockPos(16, 64, 0);

        SnackActivityManager.RegistrationResult first = manager.registerResolved(Level.OVERWORLD, original, null, 42);
        SnackActivityManager.RegistrationResult second = manager.registerResolved(Level.OVERWORLD, clone, null, 42);

        assertFalse(first.sequenceChanged());
        assertTrue(second.sequenceChanged());
        assertEquals(43, second.placementSequence());
        assertEquals(42, manager.state(Level.OVERWORLD, original).orElseThrow().placementSequence());
        assertEquals(43, manager.state(Level.OVERWORLD, clone).orElseThrow().placementSequence());
    }

    @Test
    void duplicatedSequenceRepairKeepsOldestFirstOnOriginalOwner() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.maxActiveSnacksPerCluster = 1;
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos higher = new BlockPos(16, 64, 0);
        BlockPos lower = new BlockPos(0, 64, 0);

        manager.register(Level.OVERWORLD, higher, null, 7);
        manager.register(Level.OVERWORLD, lower, null, 7);

        assertTrue(manager.state(Level.OVERWORLD, higher).orElseThrow().active());
        assertFalse(manager.state(Level.OVERWORLD, lower).orElseThrow().active());
    }

    @Test
    void independentClustersDoNotShareIdsWhenMinimumSequencesMatch() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos first = new BlockPos(0, 64, 0);
        BlockPos second = new BlockPos(100, 64, 0);

        manager.register(Level.OVERWORLD, first, null, 10);
        manager.register(Level.NETHER, second, null, 10);

        long firstCluster = manager.state(Level.OVERWORLD, first).orElseThrow().clusterId();
        long secondCluster = manager.state(Level.NETHER, second).orElseThrow().clusterId();

        assertTrue(firstCluster != secondCluster);
    }

    @Test
    void changedRegistrationDataRecomputesClusters() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos position = new BlockPos(0, 64, 0);

        manager.register(Level.OVERWORLD, position, null, 42);
        manager.flushDirtyDimensions();
        long recomputes = manager.diagnosticRecomputeCount();
        manager.register(Level.OVERWORLD, position, null, 43);

        assertEquals(recomputes, manager.diagnosticRecomputeCount());
        manager.state(Level.OVERWORLD, position);
        assertEquals(recomputes + 1, manager.diagnosticRecomputeCount());
        assertEquals(43, manager.state(Level.OVERWORLD, position).orElseThrow().placementSequence());
    }

    @Test
    void identicalResolvedRegistrationDoesNotRecompute() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos position = new BlockPos(0, 64, 0);

        manager.registerResolved(Level.OVERWORLD, position, null, 42);
        manager.flushDirtyDimensions();
        SnackRuntimeState firstState = manager.state(Level.OVERWORLD, position).orElseThrow();
        long recomputes = manager.diagnosticRecomputeCount();

        SnackActivityManager.RegistrationResult repeated =
                manager.registerResolved(Level.OVERWORLD, position, null, 42);
        manager.flushDirtyDimensions();

        assertSame(firstState, repeated.state());
        assertFalse(repeated.sequenceChanged());
        assertEquals(recomputes, manager.diagnosticRecomputeCount());
    }

    @Test
    void hundredsOfRegistrationsRecomputeDimensionOnlyOnceOnFlush() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        for (int index = 0; index < 500; index++) {
            manager.registerResolved(Level.OVERWORLD, new BlockPos(index * 20, 64, 0), null, index + 1L);
        }

        assertEquals(0, manager.diagnosticRecomputeCount());
        manager.flushDirtyDimensions();
        assertEquals(1, manager.diagnosticRecomputeCount());
        manager.flushDirtyDimensions();
        assertEquals(1, manager.diagnosticRecomputeCount());
    }

    @Test
    void hundredsOfUnregistrationsRecomputeDimensionOnlyOnceOnFlush() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        for (int index = 0; index < 400; index++) {
            manager.registerResolved(Level.OVERWORLD, new BlockPos(index * 20, 64, 0), null, index + 1L);
        }
        manager.flushDirtyDimensions();
        long recomputes = manager.diagnosticRecomputeCount();

        for (int index = 0; index < 300; index++) {
            manager.unregister(Level.OVERWORLD, new BlockPos(index * 20, 64, 0));
        }

        assertEquals(recomputes, manager.diagnosticRecomputeCount());
        manager.flushDirtyDimensions();
        assertEquals(recomputes + 1, manager.diagnosticRecomputeCount());
    }

    @Test
    void flushPreservesActiveAndStandbyClusterQueue() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.maxActiveSnacksPerCluster = 2;
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos first = new BlockPos(0, 64, 0);
        BlockPos second = new BlockPos(16, 64, 0);
        BlockPos third = new BlockPos(32, 64, 0);

        manager.registerResolved(Level.OVERWORLD, first, null, 1);
        manager.registerResolved(Level.OVERWORLD, second, null, 2);
        manager.registerResolved(Level.OVERWORLD, third, null, 3);
        manager.flushDirtyDimensions();

        List<SnackRuntimeState> states = manager.nearestQueue(Level.OVERWORLD, first).orElseThrow().states();
        assertEquals(List.of(first, second, third), states.stream().map(state -> state.key().position()).toList());
        assertTrue(states.get(0).active());
        assertTrue(states.get(1).active());
        assertFalse(states.get(2).active());
        assertEquals(1, states.get(2).queuePosition());
        assertEquals(3, states.get(2).clusterSize());
    }

    @Test
    void dimensionReadFlushesOnlyItsRequiredState() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos position = new BlockPos(0, 64, 0);

        manager.registerResolved(Level.OVERWORLD, position, null, 1);
        manager.registerResolved(Level.NETHER, position, null, 2);

        assertEquals(0, manager.diagnosticRecomputeCount());
        assertTrue(manager.isActive(Level.OVERWORLD, position));
        assertEquals(1, manager.diagnosticRecomputeCount());
        assertTrue(manager.state(Level.NETHER, position).orElseThrow().active());
        assertEquals(2, manager.diagnosticRecomputeCount());
    }

    @Test
    void clearResetsDirtyDimensionsSequenceIndexAndAllocator() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos original = new BlockPos(0, 64, 0);
        BlockPos replacement = new BlockPos(16, 64, 0);
        BlockPos allocated = new BlockPos(32, 64, 0);

        manager.registerResolved(Level.OVERWORLD, original, null, 100);
        manager.clear();
        manager.flushDirtyDimensions();

        assertEquals(0, manager.diagnosticRecomputeCount());
        SnackActivityManager.RegistrationResult reset =
                manager.registerResolved(Level.OVERWORLD, allocated, null, 0);
        SnackActivityManager.RegistrationResult reused =
                manager.registerResolved(Level.OVERWORLD, replacement, null, 100);
        assertFalse(reused.sequenceChanged());
        assertEquals(1, reset.placementSequence());
    }

    @Test
    void twoDirtyDimensionsAreRecomputedExactlyOnceEach() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        for (int index = 0; index < 200; index++) {
            manager.registerResolved(Level.OVERWORLD, new BlockPos(index * 20, 64, 0), null, index + 1L);
            manager.registerResolved(Level.NETHER, new BlockPos(index * 20, 64, 0), null, index + 201L);
        }

        manager.flushDirtyDimensions();
        assertEquals(2, manager.diagnosticRecomputeCount());
        manager.flushDirtyDimensions();
        assertEquals(2, manager.diagnosticRecomputeCount());
    }

    @Test
    void replacedAndRemovedSequencesBecomeAvailableAgain() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos first = new BlockPos(0, 64, 0);
        BlockPos second = new BlockPos(16, 64, 0);
        BlockPos third = new BlockPos(32, 64, 0);

        manager.registerResolved(Level.OVERWORLD, first, null, 42);
        manager.registerResolved(Level.OVERWORLD, first, null, 43);
        SnackActivityManager.RegistrationResult afterReplacement =
                manager.registerResolved(Level.OVERWORLD, second, null, 42);
        manager.unregister(Level.OVERWORLD, first);
        SnackActivityManager.RegistrationResult afterRemoval =
                manager.registerResolved(Level.OVERWORLD, third, null, 43);

        assertFalse(afterReplacement.sequenceChanged());
        assertFalse(afterRemoval.sequenceChanged());
    }

    @Test
    void clusterSplitsAfterBridgeSnackIsRemoved() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.maxActiveSnacksPerCluster = 1;
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        BlockPos left = new BlockPos(0, 64, 0);
        BlockPos bridge = new BlockPos(16, 64, 0);
        BlockPos right = new BlockPos(32, 64, 0);

        manager.register(Level.OVERWORLD, left, null, 1);
        manager.register(Level.OVERWORLD, bridge, null, 2);
        manager.register(Level.OVERWORLD, right, null, 3);
        assertFalse(manager.state(Level.OVERWORLD, right).orElseThrow().active());

        manager.unregister(Level.OVERWORLD, bridge);

        assertTrue(manager.state(Level.OVERWORLD, left).orElseThrow().active());
        assertTrue(manager.state(Level.OVERWORLD, right).orElseThrow().active());
    }

    @Test
    void distantSnackUsesItsOwnClusterCapacity() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);

        BlockPos firstCluster = new BlockPos(0, 64, 0);
        BlockPos secondCluster = new BlockPos(100, 64, 0);

        manager.register(Level.OVERWORLD, firstCluster, null);
        manager.register(Level.OVERWORLD, secondCluster, null);

        assertTrue(manager.state(Level.OVERWORLD, firstCluster).orElseThrow().active());
        assertTrue(manager.state(Level.OVERWORLD, secondCluster).orElseThrow().active());
        assertEquals(1, manager.state(Level.OVERWORLD, secondCluster).orElseThrow().clusterSize());
    }

    @Test
    void lateRemovalOfReplacedBlockEntityPreservesTheNewOwnerEvenWithIdenticalNbt() {
        SnackActivityManager manager = new SnackActivityManager(SnackControlConfig::new);
        BlockPos position = new BlockPos(-16, 64, 15);
        Object oldOwner = new Object();
        Object newOwner = new Object();

        manager.registerResolved(Level.OVERWORLD, position, null, 42, oldOwner);
        manager.registerResolved(Level.OVERWORLD, position, null, 42, newOwner);
        assertFalse(manager.unregister(Level.OVERWORLD, position, oldOwner));
        assertTrue(manager.isRegisteredOwner(Level.OVERWORLD, position, newOwner));
        assertEquals(42, manager.state(Level.OVERWORLD, position).orElseThrow().placementSequence());

        assertTrue(manager.unregister(Level.OVERWORLD, position, newOwner));
        assertTrue(manager.state(Level.OVERWORLD, position).isEmpty());
        assertEquals(0, manager.stats().dimensions());
    }

    @Test
    void stateListenersCanReadBothDimensionsDuringFlush() {
        SnackActivityManager manager = new SnackActivityManager(SnackControlConfig::new);
        BlockPos position = new BlockPos(0, 64, 0);
        manager.register(Level.OVERWORLD, position, null, 1L);
        manager.register(Level.NETHER, position, null, 2L);
        List<SnackActivityManager.Stats> observed = new ArrayList<>();
        manager.addListener((previous, current) -> observed.add(manager.stats()));

        manager.flushDirtyDimensions();
        assertEquals(2, observed.size());
        for (var stats : observed) {
            assertEquals(2, stats.activeSnacks());
            assertEquals(2, stats.clusters());
            assertEquals(2, stats.recomputes());
        }
    }

    @Test
    void copyingNbtIntoAnAlreadyRegisteredSnackRepairsTheSequenceOnThatOwner() {
        SnackActivityManager manager = new SnackActivityManager(SnackControlConfig::new);
        BlockPos original = new BlockPos(0, 64, 0);
        BlockPos copy = new BlockPos(1, 64, 0);
        Object owner = new Object();
        manager.register(Level.OVERWORLD, original, null, 10);
        manager.registerResolved(Level.OVERWORLD, copy, null, 11, owner);

        var repaired = manager.registerResolved(Level.OVERWORLD, copy, null, 10, owner);
        assertTrue(repaired.sequenceChanged());
        assertEquals(12, repaired.placementSequence());
        assertEquals(10, manager.state(Level.OVERWORLD, original).orElseThrow().placementSequence());
        assertEquals(12, manager.state(Level.OVERWORLD, copy).orElseThrow().placementSequence());
        assertTrue(manager.unregister(Level.OVERWORLD, copy, owner));
    }

    @Test
    void reloadAndReattachUpdateConsumptionOrderWithoutCrossingDimensionsOrSplitClusters() {
        SnackControlConfig config = new SnackControlConfig();
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos left = new BlockPos(-16, 64, 0);
        BlockPos bridge = new BlockPos(0, 64, 0);
        BlockPos right = new BlockPos(16, 64, 0);
        Object bridgeOwner = new Object();
        manager.register(Level.OVERWORLD, left, null, 11);
        manager.registerResolved(Level.OVERWORLD, bridge, null, 12, bridgeOwner);
        manager.register(Level.OVERWORLD, right, null, 13);
        manager.register(Level.NETHER, bridge, null, 14);

        assertEquals(List.of(left, bridge), candidatePositions(manager, right, new BlockPos(-8, 64, 0)));
        config.activity.activationOrder = SnackControlConfig.ActivationOrder.NEWEST_FIRST;
        manager.refreshAll();
        assertEquals(List.of(bridge, right), candidatePositions(manager, bridge));
        assertEquals(List.of(right, bridge), candidatePositions(manager, bridge, new BlockPos(8, 64, 0)));

        assertTrue(manager.unregister(Level.OVERWORLD, bridge, bridgeOwner));
        assertEquals(List.of(left), candidatePositions(manager, left));
        assertEquals(List.of(right), candidatePositions(manager, right));
        assertTrue(manager.isActive(Level.NETHER, bridge));

        manager.registerResolved(Level.OVERWORLD, bridge, null, 12, new Object());
        assertEquals(List.of(bridge, right), candidatePositions(manager, bridge));
        manager.clear();
        assertEquals(0, manager.stats().recomputes());
        assertTrue(manager.snapshot().isEmpty());
    }

    @Test
    void spatialClustersAgreeWithPairwiseOverlapAcrossSignedCellBoundaries() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.maxActiveSnacksPerCluster = 3;
        Random random = new Random(0x51ACCE);
        for (int scenario = 0; scenario < 8; scenario++) {
            SnackActivityManager manager = new SnackActivityManager(() -> config);
            List<BlockPos> positions = Stream.generate(() -> new BlockPos(random.nextInt(-105, 106),
                            random.nextInt(-60, 61), random.nextInt(-90, 91)))
                    .distinct().limit(225).toList();
            for (int index = 0; index < positions.size(); index++) {
                manager.register(Level.OVERWORLD, positions.get(index), null, index + 1L);
            }

            var unvisited = new LinkedHashSet<>(positions);
            var clusterIds = new HashSet<Long>();
            while (!unvisited.isEmpty()) {
                List<BlockPos> component = new ArrayList<>();
                component.add(unvisited.removeFirst());
                for (int index = 0; index < component.size(); index++) {
                    BlockPos current = component.get(index);
                    unvisited.removeIf(candidate -> {
                        if (Math.abs(current.getX() - candidate.getX()) <= 16
                                && Math.abs(current.getY() - candidate.getY()) <= 16
                                && Math.abs(current.getZ() - candidate.getZ()) <= 16) {
                            component.add(candidate);
                            return true;
                        }
                        return false;
                    });
                }
                List<SnackRuntimeState> states = component.stream().map(pos -> manager.state(Level.OVERWORLD, pos).orElseThrow())
                        .sorted(Comparator.comparingLong(SnackRuntimeState::placementSequence)).toList();
                long clusterId = states.getFirst().clusterId();
                assertTrue(clusterIds.add(clusterId));
                for (int index = 0; index < states.size(); index++) {
                    SnackRuntimeState state = states.get(index);
                    assertEquals(clusterId, state.clusterId());
                    assertEquals(states.size(), state.clusterSize());
                    assertEquals(Math.min(3, states.size()), state.activeInCluster());
                    assertEquals(index < 3, state.active());
                    assertEquals(Math.max(0, index - 2), state.queuePosition());
                }
            }
            assertEquals(clusterIds.size(), manager.stats().clusters());
        }
    }

    @Test
    void fullCellAndCornerNeighborFormOneClusterWithOnlyOneOverlapNeeded() {
        SnackActivityManager manager = new SnackActivityManager(SnackControlConfig::new);
        long sequence = 1L;
        for (int x = -17; x < 0; x++) {
            for (int y = -17; y < 0; y++) {
                for (int z = -17; z < 0; z++) {
                    manager.register(Level.OVERWORLD, new BlockPos(x, y, z), null, sequence++);
                }
            }
        }
        BlockPos corner = new BlockPos(15, 15, 15);
        BlockPos isolated = new BlockPos(32, 15, 15);
        manager.register(Level.OVERWORLD, corner, null, sequence++);
        manager.register(Level.OVERWORLD, isolated, null, sequence);

        assertEquals(4_914, manager.state(Level.OVERWORLD, corner).orElseThrow().clusterSize());
        assertEquals(1, manager.state(Level.OVERWORLD, isolated).orElseThrow().clusterSize());
        assertEquals(2, candidatePositions(manager, corner).size());
        assertEquals(2, manager.stats().clusters());
    }

    @Test
    void denseNeighborCellsMergeAndSplitOnBatchedBridgeChanges() {
        SnackControlConfig config = new SnackControlConfig();
        config.activity.maxActiveSnacksPerCluster = 1;
        SnackActivityManager manager = new SnackActivityManager(() -> config);
        BlockPos firstLeft = new BlockPos(-17, 0, 0);
        BlockPos firstRight = new BlockPos(8, 0, 0);
        BlockPos farRight = new BlockPos(28, 0, 0);
        BlockPos bridge = new BlockPos(0, 4, 4);
        long sequence = 1L;
        // Neighboring cells have a 17-block gap until the bridge is placed.
        for (int x = -17; x <= -9; x++) {
            for (int y = 0; y < 9; y++) {
                for (int z = 0; z < 9; z++) {
                    manager.register(Level.OVERWORLD, new BlockPos(x, y, z), null, sequence++);
                    manager.register(Level.OVERWORLD, new BlockPos(x + 25, y, z), null, sequence++);
                }
            }
        }
        manager.register(Level.OVERWORLD, farRight, null, sequence++);
        manager.flushDirtyDimensions();
        assertEquals(2, manager.stats().clusters());
        assertEquals(729, manager.state(Level.OVERWORLD, firstLeft).orElseThrow().clusterSize());
        assertEquals(730, manager.state(Level.OVERWORLD, farRight).orElseThrow().clusterSize());
        assertTrue(manager.isActive(Level.OVERWORLD, firstRight));

        BlockPos extra = new BlockPos(30, 1, 0);
        manager.register(Level.OVERWORLD, extra, null, sequence + 1);
        manager.register(Level.OVERWORLD, bridge, null, sequence);
        assertEquals(1, manager.diagnosticRecomputeCount());
        manager.flushDirtyDimensions();
        assertEquals(2, manager.diagnosticRecomputeCount());
        assertEquals(1_461, manager.state(Level.OVERWORLD, farRight).orElseThrow().clusterSize());
        assertEquals(1, manager.state(Level.OVERWORLD, firstRight).orElseThrow().queuePosition());
        assertEquals(List.of(firstLeft), candidatePositions(manager, extra));

        manager.unregister(Level.OVERWORLD, bridge);
        manager.unregister(Level.OVERWORLD, extra);
        manager.flushDirtyDimensions();
        assertEquals(3, manager.diagnosticRecomputeCount());
        assertEquals(2, manager.stats().clusters());
        assertEquals(List.of(firstRight), candidatePositions(manager, farRight));
        assertTrue(manager.isActive(Level.OVERWORLD, firstLeft));
    }

    @Test
    void diagonalNeighborCellsRequireOnePairThatOverlapsOnEveryAxis() {
        SnackActivityManager manager = new SnackActivityManager(SnackControlConfig::new);
        BlockPos first = new BlockPos(-1, 0, -17);
        BlockPos second = new BlockPos(0, 0, 16);
        for (int y = 0; y < 17; y++) {
            manager.register(Level.OVERWORLD, first.above(y), null);
            manager.register(Level.OVERWORLD, new BlockPos(-17, y, -1), null);
            manager.register(Level.OVERWORLD, second.above(y), null);
            manager.register(Level.OVERWORLD, new BlockPos(16, y, 0), null);
        }
        assertEquals(2, manager.stats().clusters());

        BlockPos bridge = new BlockPos(0, 0, 0);
        manager.register(Level.OVERWORLD, bridge, null);
        assertEquals(2, manager.stats().clusters());
        BlockPos witness = new BlockPos(-1, 0, -1);
        manager.register(Level.OVERWORLD, witness, null);
        assertEquals(1, manager.stats().clusters());
        assertEquals(70, manager.state(Level.OVERWORLD, second).orElseThrow().clusterSize());

        manager.unregister(Level.OVERWORLD, witness);
        assertEquals(2, manager.stats().clusters());
    }

    private static List<BlockPos> candidatePositions(SnackActivityManager manager, BlockPos requested) {
        return candidatePositions(manager, requested, requested);
    }

    private static List<BlockPos> candidatePositions(SnackActivityManager manager, BlockPos requested, BlockPos consumer) {
        return manager.activeConsumptionCandidates(Level.OVERWORLD, requested, consumer).stream()
                .map(state -> state.key().position()).toList();
    }
}
