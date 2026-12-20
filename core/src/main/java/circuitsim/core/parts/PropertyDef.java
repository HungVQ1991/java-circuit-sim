package circuitsim.core.parts;

import java.util.List;
import java.util.Objects;

public record PropertyDef(String key, String label, String defaultValue, String unit, Kind kind, List<String> choices) {
    public enum Kind {
        NUMBER,
        POSITIVE,
        BOOLEAN,
        CHOICE
    }

    public PropertyDef {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(kind, "kind");
        unit = unit == null ? "" : unit;
        choices = choices == null ? List.of() : List.copyOf(choices);
        if (kind == Kind.CHOICE) {
            if (choices.isEmpty()) throw new IllegalArgumentException("Choices must not be empty for " + key);
            if (defaultValue == null) defaultValue = choices.getFirst();
        }
        Objects.requireNonNull(defaultValue, "defaultValue");
    }

    public String validate(String text) {
        if (text == null) return "Enter a value.";
        String trimmed = text.strip();
        switch (kind) {
            case BOOLEAN:
                return "true".equals(trimmed) || "false".equals(trimmed) ? null : label + " must be true or false.";
            case CHOICE:
                return choices.contains(trimmed) ? null : label + " must be one of " + String.join(", ", choices) + ".";
            default:
                break;
        }
        double v;
        try {
            v = Values.parse(trimmed);
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        return switch (kind) {
            case POSITIVE -> v > 0 ? null : label + " must be greater than 0.";
            default -> null;
        };
    }
}
