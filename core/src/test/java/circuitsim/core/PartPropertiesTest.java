package circuitsim.core;

import circuitsim.core.parts.PartDef;
import circuitsim.core.parts.Parts;
import circuitsim.core.parts.PropertyDef;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PartPropertiesTest {
    @Test
    void loadsAllPartsWithValidDefaults() {
        assertEquals(22, Parts.all().size());
        for (PartDef def : Parts.all()) {
            for (PropertyDef p : def.properties()) {
                assertNull(p.validate(p.defaultValue()), def.id() + "." + p.key());
            }
        }
    }

    @Test
    void parsesAnalogAndSourceProperties() {
        List<PropertyDef> rProps = Parts.get("resistor").properties();
        assertEquals(1, rProps.size());
        PropertyDef r = rProps.getFirst();
        assertEquals("resistance", r.key());
        assertEquals(PropertyDef.Kind.POSITIVE, r.kind());
        assertEquals("1k", r.defaultValue());
        assertEquals("Ω", r.unit());

        List<PropertyDef> cProps = Parts.get("capacitor").properties();
        assertEquals(2, cProps.size());
        assertEquals("capacitance", cProps.get(0).key());
        assertEquals("initialVoltage", cProps.get(1).key());

        List<PropertyDef> acProps = Parts.get("ac-voltage").properties();
        assertEquals(3, acProps.size());
        assertEquals("amplitude", acProps.get(0).key());
        assertEquals("frequency", acProps.get(1).key());
        assertEquals("offset", acProps.get(2).key());
    }

    @Test
    void parsesChoiceBooleanDelayAndEmptyProperties() {
        PropertyDef led = Parts.get(Parts.LED).property("color");
        assertNotNull(led);
        assertEquals(PropertyDef.Kind.CHOICE, led.kind());
        assertEquals("red", led.defaultValue());
        assertEquals(List.of("red", "green", "yellow", "blue", "white"), led.choices());

        PropertyDef sw = Parts.get("switch").property("closed");
        assertNotNull(sw);
        assertEquals(PropertyDef.Kind.BOOLEAN, sw.kind());
        assertEquals("false", sw.defaultValue());

        PropertyDef lsw = Parts.get("logic-switch").property("on");
        assertNotNull(lsw);
        assertEquals(PropertyDef.Kind.BOOLEAN, lsw.kind());
        assertEquals("false", lsw.defaultValue());

        for (String id : List.of("and", "or", "xor", "not", "buffer", "dff", "jkff")) {
            PropertyDef delay = Parts.get(id).property("delay");
            assertNotNull(delay, id);
            assertEquals(PropertyDef.Kind.POSITIVE, delay.kind());
            assertEquals("10n", delay.defaultValue());
            assertEquals("s", delay.unit());
        }

        for (String id : List.of(Parts.GROUND, Parts.AMMETER, Parts.VOLTAGE_PROBE, Parts.LAMP)) {
            assertTrue(Parts.get(id).properties().isEmpty(), id);
        }
    }
}
