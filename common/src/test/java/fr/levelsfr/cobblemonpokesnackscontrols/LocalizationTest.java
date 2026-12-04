package fr.levelsfr.cobblemonpokesnackscontrols;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class LocalizationTest {
    private static final Pattern PLACEHOLDER = Pattern.compile("%%|%(?:[0-9]+\\$)?s");

    @Test
    void frenchAndEnglishExposeTheSameKeysAndArgumentCounts() throws IOException {
        JsonObject english = locale("en_us");
        JsonObject french = locale("fr_fr");
        assertEquals(english.keySet(), french.keySet());
        for (String key : english.keySet()) {
            assertEquals(argumentCount(english.get(key).getAsString()), argumentCount(french.get(key).getAsString()), key);
        }
    }

    private static long argumentCount(String value) {
        return PLACEHOLDER.matcher(value).results().filter(match -> !match.group().equals("%%")).count();
    }

    private static JsonObject locale(String language) throws IOException {
        String resource = "/assets/cobblemon_pokesnacks_controls/lang/" + language + ".json";
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(LocalizationTest.class.getResourceAsStream(resource)), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
