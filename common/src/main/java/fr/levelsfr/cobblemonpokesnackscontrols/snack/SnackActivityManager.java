package fr.levelsfr.cobblemonpokesnackscontrols.snack;

import fr.levelsfr.cobblemonpokesnackscontrols.config.SnackControlConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * Server-authoritative registry for active and standby Poké Snacks.
 *
 * <p>Arbitrates loaded snacks before Cobblemon runs its native spawner and bite logic.</p>
 */
public final class SnackActivityManager {
    private static final int HORIZONTAL_CELL_SIZE = NativeSnackArea.NATIVE_POKE_SNACK_HORIZONTAL_RADIUS * 2 + 1;
    private static final int VERTICAL_CELL_SIZE = NativeSnackArea.NATIVE_POKE_SNACK_VERTICAL_RADIUS * 2 + 1;

    private final Supplier<SnackControlConfig> configSupplier;
    private final Map<ResourceKey<Level>, Map<BlockPos, Entry>> entries = new HashMap<>();
    private final Map<Long, SnackKey> sequenceOwners = new HashMap<>();
    private final Set<ResourceKey<Level>> dirtyDimensions = new HashSet<>();
    private final List<SnackStateListener> listeners = new CopyOnWriteArrayList<>();
    private long nextSequence = 1L;
    private long recomputeCount;

    public SnackActivityManager(Supplier<SnackControlConfig> configSupplier) {
        this.configSupplier = Objects.requireNonNull(configSupplier, "configSupplier");
    }

    public synchronized SnackRuntimeState register(ResourceKey<Level> dimension, BlockPos position, UUID placedBy) {
        Entry existing = dimensionEntries(dimension).get(position);
        if (existing != null && Objects.equals(existing.placedBy, placedBy)) {
            return existing.state;
        }
        return registerResolved(dimension, position, placedBy, allocateSequence()).state();
    }

    public synchronized SnackRuntimeState register(ResourceKey<Level> dimension, BlockPos position, UUID placedBy, long placementSequence) {
        return registerResolved(dimension, position, placedBy, placementSequence).state();
    }

    public synchronized RegistrationResult registerResolved(ResourceKey<Level> dimension, BlockPos position, UUID placedBy, long placementSequence) {
        return registerResolved(dimension, position, placedBy, placementSequence, null);
    }

    public synchronized RegistrationResult registerResolved(ResourceKey<Level> dimension, BlockPos position, UUID placedBy, long placementSequence, Object owner) {
        SnackKey key = new SnackKey(dimension, position);
        Entry existing = dimensionEntries(dimension).get(key.position());
        if (existing != null
                && existing.placementSequence == placementSequence
                && Objects.equals(existing.placedBy, placedBy)) {
            if (owner != null && existing.owner.get() != owner) {
                existing.owner = new WeakReference<>(owner);
            }
            return new RegistrationResult(existing.state, existing.placementSequence, false);
        }

        long normalizedSequence = normalizeSequence(key, placementSequence);
        if (existing != null) {
            releaseSequence(existing);
            if (owner == null) {
                owner = existing.owner.get();
            }
        }
        Entry registered = new Entry(key, placedBy, normalizedSequence, owner);
        entries.computeIfAbsent(dimension, ignored -> new HashMap<>()).put(key.position(), registered);
        sequenceOwners.put(normalizedSequence, key);
        dirtyDimensions.add(dimension);
        return new RegistrationResult(registered.state, normalizedSequence, normalizedSequence != placementSequence);
    }

    public synchronized void unregister(ResourceKey<Level> dimension, BlockPos position) {
        unregister(dimension, position, null);
    }

    public synchronized boolean unregister(ResourceKey<Level> dimension, BlockPos position, Object owner) {
        Map<BlockPos, Entry> dimensionEntries = dimensionEntries(dimension);
        Entry entry = dimensionEntries.get(position);
        if (entry == null || (owner != null && entry.owner.get() != owner)) {
            return false;
        }
        dimensionEntries.remove(position);
        if (dimensionEntries.isEmpty()) {
            entries.remove(dimension);
        }
        releaseSequence(entry);
        dirtyDimensions.add(dimension);
        return true;
    }

    public synchronized boolean isRegisteredOwner(ResourceKey<Level> dimension, BlockPos position, Object owner) {
        Entry entry = dimensionEntries(dimension).get(position);
        return entry != null && entry.owner.get() == owner;
    }

    public synchronized boolean isActive(ResourceKey<Level> dimension, BlockPos position) {
        flushDirtyDimension(dimension);
        Entry entry = dimensionEntries(dimension).get(position);
        return entry != null && entry.state.active();
    }

    public synchronized Optional<SnackRuntimeState> state(ResourceKey<Level> dimension, BlockPos position) {
        flushDirtyDimension(dimension);
        Entry entry = dimensionEntries(dimension).get(position);
        return entry == null ? Optional.empty() : Optional.of(entry.state);
    }

    public synchronized List<SnackRuntimeState> activeConsumptionCandidates(
            ResourceKey<Level> dimension,
            BlockPos requestedSnack,
            BlockPos consumerPosition
    ) {
        flushDirtyDimension(dimension);
        Entry requested = dimensionEntries(dimension).get(requestedSnack);
        if (requested == null) {
            return List.of();
        }

        Comparator<SnackRuntimeState> activationOrder = Comparator.comparingLong(SnackRuntimeState::placementSequence);
        if (configSupplier.get().activity.activationOrder == SnackControlConfig.ActivationOrder.NEWEST_FIRST) {
            activationOrder = activationOrder.reversed();
        }

        return requested.cluster.stream()
                .limit(requested.state.activeInCluster())
                .map(entry -> entry.state)
                .sorted(Comparator
                        .comparingInt((SnackRuntimeState state) -> blockDistance(consumerPosition, state.key().position()))
                        .thenComparing(activationOrder)
                        .thenComparingInt(state -> state.key().position().getX())
                        .thenComparingInt(state -> state.key().position().getY())
                        .thenComparingInt(state -> state.key().position().getZ()))
                .toList();
    }

    public synchronized Collection<SnackRuntimeState> snapshot() {
        flushDirtyDimensions();
        return snapshotWithoutFlush();
    }

    public synchronized Optional<QueueView> nearestQueue(ResourceKey<Level> dimension, BlockPos origin) {
        flushDirtyDimension(dimension);
        return nearestEntry(dimension, origin).map(entry -> QueueView.from(
                origin, entry.cluster.stream().map(member -> member.state).toList()));
    }

    public synchronized Optional<SnackRuntimeState> nearestState(ResourceKey<Level> dimension, BlockPos origin) {
        flushDirtyDimension(dimension);
        return nearestEntry(dimension, origin).map(entry -> entry.state);
    }

    private Optional<Entry> nearestEntry(ResourceKey<Level> dimension, BlockPos origin) {
        return dimensionEntries(dimension).values().stream()
                .min(Comparator
                        .comparingInt((Entry entry) -> blockDistance(origin, entry.key.position()))
                        .thenComparingLong(entry -> entry.placementSequence));
    }

    public synchronized Summary summary() {
        flushDirtyDimensions();
        Stats stats = collectStats();
        return new Summary(stats.trackedSnacks(), stats.activeSnacks(), stats.standbySnacks(), stats.clusters());
    }

    public synchronized Stats stats() {
        flushDirtyDimensions();
        return collectStats();
    }

    private Stats collectStats() {
        int tracked = 0;
        int active = 0;
        int clusters = 0;
        int largestCluster = 0;
        for (Map<BlockPos, Entry> dimensionEntries : entries.values()) {
            tracked += dimensionEntries.size();
            for (Entry entry : dimensionEntries.values()) {
                if (entry.state.active()) {
                    active++;
                }
                if (entry.cluster.getFirst() == entry) {
                    if (entry.state.activeInCluster() > 0) {
                        clusters++;
                    }
                    largestCluster = Math.max(largestCluster, entry.cluster.size());
                }
            }
        }
        return new Stats(tracked, active, tracked - active, clusters, entries.size(), largestCluster, recomputeCount);
    }

    public synchronized void refreshAll() {
        dirtyDimensions.addAll(entries.keySet());
        flushDirtyDimensions();
    }

    public synchronized void flushDirtyDimensions() {
        if (dirtyDimensions.isEmpty()) {
            return;
        }
        Set<ResourceKey<Level>> dimensions = new HashSet<>(dirtyDimensions);
        dimensions.forEach(this::flushDirtyDimension);
    }

    public synchronized void clear() {
        entries.clear();
        sequenceOwners.clear();
        dirtyDimensions.clear();
        nextSequence = 1L;
        recomputeCount = 0L;
    }

    synchronized long diagnosticRecomputeCount() {
        return recomputeCount;
    }

    public void addListener(SnackStateListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void removeListener(SnackStateListener listener) {
        listeners.remove(listener);
    }

    private void recomputeDimension(ResourceKey<Level> dimension) {
        recomputeCount++;
        SnackControlConfig config = configSupplier.get();
        List<Entry> dimensionEntries = dimensionEntries(dimension).values().stream()
                .sorted(ENTRY_KEY_COMPARATOR)
                .toList();
        Comparator<Entry> activationOrder = config.activity.activationOrder == SnackControlConfig.ActivationOrder.NEWEST_FIRST
                ? ENTRY_NEWEST_ORDER_COMPARATOR : ENTRY_ORDER_COMPARATOR;
        Map<Entry, SnackRuntimeState> previousStates = new HashMap<>();
        for (List<Entry> cluster : buildClusters(dimensionEntries)) {
            cluster.sort(ENTRY_KEY_COMPARATOR);
            long clusterId = clusterId(dimension, cluster);
            cluster.sort(activationOrder);
            int activeCount = Math.min(config.activity.maxActiveSnacksPerCluster, cluster.size());
            for (int index = 0; index < cluster.size(); index++) {
                Entry entry = cluster.get(index);
                SnackStatus status = index < activeCount ? SnackStatus.ACTIVE : SnackStatus.STANDBY;
                int queuePosition = status == SnackStatus.ACTIVE ? 0 : index - activeCount + 1;
                SnackRuntimeState next = new SnackRuntimeState(
                        entry.key,
                        entry.placedBy,
                        entry.placementSequence,
                        status,
                        cluster.size(),
                        activeCount,
                        queuePosition,
                        clusterId
                );
                entry.cluster = cluster;
                if (!next.equals(entry.state)) {
                    previousStates.put(entry, entry.state);
                    entry.state = next;
                }
            }
        }

        for (Entry entry : dimensionEntries) {
            SnackRuntimeState previous = previousStates.get(entry);
            if (previous != null) {
                listeners.forEach(listener -> listener.onStateChanged(previous, entry.state));
            }
        }
    }

    public record Summary(int trackedSnacks, int activeSnacks, int standbySnacks, int clusters) {
    }

    public record RegistrationResult(SnackRuntimeState state, long placementSequence, boolean sequenceChanged) {
    }

    public record Stats(
            int trackedSnacks,
            int activeSnacks,
            int standbySnacks,
            int clusters,
            int dimensions,
            int largestCluster,
            long recomputes
    ) {
    }

    public record QueueView(
            long clusterId,
            int clusterSize,
            int activeSnacks,
            int standbySnacks,
            int nearestDistanceBlocks,
            List<SnackRuntimeState> states
    ) {
        private static QueueView from(BlockPos origin, List<SnackRuntimeState> states) {
            List<SnackRuntimeState> ordered = states.stream()
                    .sorted(Comparator
                            .comparing((SnackRuntimeState state) -> state.status() == SnackStatus.ACTIVE ? 0 : 1)
                            .thenComparingInt(SnackRuntimeState::queuePosition)
                            .thenComparingLong(SnackRuntimeState::placementSequence))
                    .toList();
            int active = (int) ordered.stream().filter(SnackRuntimeState::active).count();
            int nearestDistance = ordered.stream()
                    .mapToInt(state -> blockDistance(origin, state.key().position()))
                    .min()
                    .orElse(0);
            long clusterId = ordered.isEmpty() ? 0L : ordered.getFirst().clusterId();
            return new QueueView(
                    clusterId,
                    ordered.size(),
                    active,
                    ordered.size() - active,
                    nearestDistance,
                    List.copyOf(ordered)
            );
        }
    }

    public static int blockDistance(BlockPos first, BlockPos second) {
        long dx = (long) first.getX() - second.getX();
        long dy = (long) first.getY() - second.getY();
        long dz = (long) first.getZ() - second.getZ();
        return (int) Math.floor(Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    private static List<List<Entry>> buildClusters(List<Entry> entries) {
        List<List<Entry>> clusters = new ArrayList<>();
        Map<GridCell, List<Entry>> spatialIndex = new HashMap<>();
        for (Entry entry : entries) {
            spatialIndex.computeIfAbsent(GridCell.from(entry.key.position()), ignored -> new ArrayList<>()).add(entry);
        }
        // All snacks within one cell overlap. Two adjacent cells connect if any pair overlaps.
        Set<GridCell> visited = new HashSet<>();
        Deque<GridCell> pending = new ArrayDeque<>();
        for (GridCell seed : spatialIndex.keySet()) {
            if (!visited.add(seed)) {
                continue;
            }

            List<Entry> cluster = new ArrayList<>();
            pending.add(seed);
            while (!pending.isEmpty()) {
                GridCell current = pending.removeFirst();
                List<Entry> bucket = spatialIndex.get(current);
                cluster.addAll(bucket);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            GridCell neighbor = new GridCell(current.x + dx, current.y + dy, current.z + dz);
                            List<Entry> candidates = spatialIndex.get(neighbor);
                            if (candidates != null && !visited.contains(neighbor) && cellsOverlap(bucket, candidates)) {
                                visited.add(neighbor);
                                pending.addLast(neighbor);
                            }
                        }
                    }
                }
            }

            clusters.add(cluster);
        }
        return clusters;
    }

    private static boolean cellsOverlap(List<Entry> first, List<Entry> second) {
        for (Entry entry : first) {
            for (Entry candidate : second) {
                if (NativeSnackArea.pokeSnacksOverlap(entry.key.position(), candidate.key.position())) {
                    return true;
                }
            }
        }
        return false;
    }

    private long normalizeSequence(SnackKey key, long requestedSequence) {
        if (requestedSequence <= 0L || isSequenceOwnedByAnotherSnack(key, requestedSequence)) {
            return allocateSequence();
        }
        observeSequence(requestedSequence);
        return requestedSequence;
    }

    private boolean isSequenceOwnedByAnotherSnack(SnackKey key, long sequence) {
        SnackKey owner = sequenceOwners.get(sequence);
        return owner != null && !owner.equals(key);
    }

    private long allocateSequence() {
        while (nextSequence > 0L && sequenceOwners.containsKey(nextSequence)) {
            if (nextSequence == Long.MAX_VALUE) {
                throw new IllegalStateException("No placement sequence remains available");
            }
            nextSequence++;
        }
        if (nextSequence <= 0L) {
            throw new IllegalStateException("No placement sequence remains available");
        }
        long allocated = nextSequence;
        if (nextSequence < Long.MAX_VALUE) {
            nextSequence++;
        }
        return allocated;
    }

    private void observeSequence(long sequence) {
        if (sequence >= nextSequence) {
            nextSequence = sequence == Long.MAX_VALUE ? Long.MAX_VALUE : sequence + 1L;
        }
    }

    private void releaseSequence(Entry entry) {
        sequenceOwners.remove(entry.placementSequence, entry.key);
    }

    private void flushDirtyDimension(ResourceKey<Level> dimension) {
        if (dirtyDimensions.remove(dimension)) {
            recomputeDimension(dimension);
        }
    }

    private Collection<SnackRuntimeState> snapshotWithoutFlush() {
        return entries.values().stream().flatMap(dimension -> dimension.values().stream())
                .map(entry -> entry.state).toList();
    }

    private Map<BlockPos, Entry> dimensionEntries(ResourceKey<Level> dimension) {
        return entries.getOrDefault(dimension, Map.of());
    }

    private static long clusterId(ResourceKey<Level> dimension, List<Entry> ordered) {
        long hash = 0xcbf29ce484222325L;
        hash = fnv(hash, dimension.location().toString().hashCode());
        for (Entry entry : ordered) {
            BlockPos position = entry.key.position();
            hash = fnv(hash, position.getX());
            hash = fnv(hash, position.getY());
            hash = fnv(hash, position.getZ());
        }
        return hash == 0L ? 1L : hash;
    }

    private static long fnv(long hash, int value) {
        long result = hash;
        result ^= value;
        result *= 0x100000001b3L;
        return result;
    }

    private static final class Entry {
        private final SnackKey key;
        private final UUID placedBy;
        private final long placementSequence;
        private WeakReference<Object> owner;
        private List<Entry> cluster;
        private SnackRuntimeState state;

        private Entry(SnackKey key, UUID placedBy, long placementSequence, Object owner) {
            this.key = key;
            this.placedBy = placedBy;
            this.placementSequence = placementSequence;
            this.owner = new WeakReference<>(owner);
            this.state = new SnackRuntimeState(key, placedBy, placementSequence, SnackStatus.ACTIVE, 1, 1, 0, placementSequence);
        }
    }

    private record GridCell(int x, int y, int z) {
        private static GridCell from(BlockPos position) {
            return new GridCell(
                    Math.floorDiv(position.getX(), HORIZONTAL_CELL_SIZE),
                    Math.floorDiv(position.getY(), VERTICAL_CELL_SIZE),
                    Math.floorDiv(position.getZ(), HORIZONTAL_CELL_SIZE)
            );
        }
    }

    private static final Comparator<Entry> ENTRY_KEY_COMPARATOR = Comparator
            .comparingInt((Entry entry) -> entry.key.position().getX())
            .thenComparingInt(entry -> entry.key.position().getY())
            .thenComparingInt(entry -> entry.key.position().getZ());

    private static final Comparator<Entry> ENTRY_ORDER_COMPARATOR = Comparator
            .comparingLong((Entry entry) -> entry.placementSequence)
            .thenComparing(ENTRY_KEY_COMPARATOR);

    private static final Comparator<Entry> ENTRY_NEWEST_ORDER_COMPARATOR = Comparator
            .comparingLong((Entry entry) -> entry.placementSequence)
            .reversed()
            .thenComparing(ENTRY_KEY_COMPARATOR);
}
