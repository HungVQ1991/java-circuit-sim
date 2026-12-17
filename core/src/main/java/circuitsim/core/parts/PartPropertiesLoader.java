package circuitsim.core.parts;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class PartPropertiesLoader {
    private static final String RESOURCE = "/circuitsim/core/parts/part-properties.json";
    private static final TypeReference<Map<String, List<PropertyDef>>> SCHEMA = new TypeReference<>() {};

    private PartPropertiesLoader() {}

    static Map<String, List<PropertyDef>> load() {
        try (InputStream in = PartPropertiesLoader.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException("Missing resource: " + RESOURCE);
            Map<String, List<PropertyDef>> raw = new ObjectMapper().readValue(in, SCHEMA);
            Map<String, List<PropertyDef>> result = new LinkedHashMap<>();
            for (Map.Entry<String, List<PropertyDef>> entry : raw.entrySet()) {
                List<PropertyDef> list = entry.getValue() == null ? List.of() : List.copyOf(entry.getValue());
                for (PropertyDef p : list) {
                    String err = p.validate(p.defaultValue());
                    if (err != null) {
                        throw new IllegalStateException("Invalid default for " + entry.getKey() + "." + p.key() + ": " + err);
                    }
                }
                result.put(entry.getKey(), list);
            }
            return Collections.unmodifiableMap(result);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + RESOURCE, e);
        }
    }
}
