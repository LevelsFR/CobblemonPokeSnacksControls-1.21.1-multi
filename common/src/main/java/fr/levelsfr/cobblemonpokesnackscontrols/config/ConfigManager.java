package fr.levelsfr.cobblemonpokesnackscontrols.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import fr.levelsfr.cobblemonpokesnackscontrols.CobblemonPokeSnacksControls;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

public final class ConfigManager {
    private static final DateTimeFormatter BACKUP_SUFFIX = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(EffectRule.class, new EffectRuleJsonAdapter())
            .setPrettyPrinting()
            .serializeNulls()
            .disableHtmlEscaping()
            .create();

    private final Path path;
    private final Path legacyPath;
    private volatile SnackControlConfig config = new SnackControlConfig();

    public ConfigManager(Path path) {
        this(path, null);
    }

    public ConfigManager(Path path, Path legacyPath) {
        this.path = Objects.requireNonNull(path, "path");
        this.legacyPath = legacyPath;
    }

    public synchronized ReloadResult load() {
        try {
            Files.createDirectories(path.getParent());
            Path sourcePath = migrateLegacyConfig();
            if (!Files.exists(sourcePath)) {
                return install(new SnackControlConfig(), ReloadResult.CREATED_DEFAULT, ReloadResult.SAVE_FAILED);
            }

            SnackControlConfig loaded;
            try (Reader reader = Files.newBufferedReader(sourcePath, StandardCharsets.UTF_8)) {
                loaded = GSON.fromJson(reader, SnackControlConfig.class);
                if (loaded == null) {
                    throw new JsonParseException("Configuration root cannot be null");
                }
            }

            // Rewrite after normalization so newly introduced fields appear in existing configs.
            return install(loaded, ReloadResult.LOADED, ReloadResult.SAVE_FAILED);
        } catch (IOException | RuntimeException exception) {
            CobblemonPokeSnacksControls.LOGGER.error("Failed to load configuration from {}. Restoring defaults.", path, exception);
            if (!backupBrokenConfig(path)) {
                return ReloadResult.RECOVERY_SAVE_FAILED;
            }
            return install(new SnackControlConfig(), ReloadResult.RECOVERED_DEFAULT, ReloadResult.RECOVERY_SAVE_FAILED);
        }
    }

    private ReloadResult install(SnackControlConfig candidate, ReloadResult success, ReloadResult failure) {
        candidate.normalize();
        if (!save(candidate)) {
            return failure;
        }
        config = candidate;
        return success;
    }

    public synchronized boolean save() {
        return save(config);
    }

    private boolean save(SnackControlConfig candidate) {
        try {
            Files.createDirectories(path.getParent());
            Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                GSON.toJson(candidate, writer);
            }
            try {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupportedAtomicMove) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            CobblemonPokeSnacksControls.LOGGER.error("Failed to save configuration to {}.", path, exception);
            return false;
        }
    }

    public SnackControlConfig get() {
        return config;
    }

    public Path path() {
        return path;
    }

    private Path migrateLegacyConfig() throws IOException {
        if (Files.exists(path) || legacyPath == null || !Files.exists(legacyPath)) {
            return path;
        }

        try {
            Files.move(legacyPath, path, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(legacyPath, path);
        }
        CobblemonPokeSnacksControls.LOGGER.info("Moved legacy configuration from {} to {}.", legacyPath, path);
        return path;
    }

    private boolean backupBrokenConfig(Path brokenPath) {
        if (!Files.exists(brokenPath)) {
            return true;
        }
        Path backup = brokenPath.resolveSibling(brokenPath.getFileName() + ".broken-"
                + BACKUP_SUFFIX.format(LocalDateTime.now())
                + "-"
                + UUID.randomUUID());
        try {
            Files.move(brokenPath, backup);
            return true;
        } catch (IOException exception) {
            CobblemonPokeSnacksControls.LOGGER.warn("Could not back up broken configuration {}.", brokenPath, exception);
            return false;
        }
    }

    public enum ReloadResult {
        LOADED,
        CREATED_DEFAULT,
        RECOVERED_DEFAULT,
        SAVE_FAILED,
        RECOVERY_SAVE_FAILED;

        public boolean success() {
            return this != SAVE_FAILED && this != RECOVERY_SAVE_FAILED;
        }
    }
}
