package circuitsim.app;

import circuitsim.core.model.Component;
import circuitsim.core.parts.PartDef;
import circuitsim.core.parts.Parts;
import circuitsim.core.parts.PropertyDef;
import circuitsim.core.parts.Values;
import circuitsim.engine.digital.Logic;
import java.util.Map;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Affine;

final class Symbols {
    interface Readings {
        Logic logic(Component c, int pin);

        double voltage(Component c, int pin);

        double current(String componentId);

        Boolean switchOn(String componentId);
    }

    @FunctionalInterface
    private interface Renderer {
        void draw(GraphicsContext g, Component c, Readings r, Color ink);
    }

    static final Readings NONE = new Readings() {
        public Logic logic(Component c, int pin) { return null; }

        public double voltage(Component c, int pin) { return Double.NaN; }

        public double current(String id) { return Double.NaN; }

        public Boolean switchOn(String id) { return null; }
    };

    static final Color LAMP_ON = Color.web("#f5c400");
    static final Color HIGH = Color.web("#1f9d55");
    static final Color UNKNOWN = Color.web("#d64545");

    private static final String RESISTOR_SVG = "M0,0 H1 L1.17,-0.4 L1.5,0.4 L1.83,-0.4 L2.17,0.4 L2.5,-0.4 L2.83,0.4 L3,0 H4";
    private static final String CAPACITOR_SVG = "M0,0 H1.75 M2.25,0 H4 M1.75,-0.8 V0.8 M2.25,-0.8 V0.8";
    private static final String INDUCTOR_SVG = "M0,0 H1 A0.25,0.25 0 0,1 1.5,0 A0.25,0.25 0 0,1 2,0 A0.25,0.25 0 0,1 2.5,0 A0.25,0.25 0 0,1 3,0 H4";
    private static final String GROUND_SVG = "M0,0 V1 M-0.8,1 H0.8 M-0.5,1.35 H0.5 M-0.2,1.7 H0.2";
    private static final String OPAMP_SVG = "M0.6,-2 V2 L3.6,0 Z M0,-1 H0.6 M0,1 H0.6 M3.6,0 H4 M0.9,-1 H1.5 M1.2,-1.3 V-0.7 M0.9,1 H1.5";
    private static final String AND_SVG = "M0,-1 H1 M0,1 H1 M3.5,0 H4 M1,-1.5 H2 A1.5,1.5 0 0,1 2,1.5 H1 Z";
    private static final String OR_SVG = "M0,-1 H1.18 M0,1 H1.18 M3.5,0 H4 M1,-1.5 Q1.6,0 1,1.5 Q2.8,1.5 3.5,0 Q2.8,-1.5 1,-1.5 Z";
    private static final String XOR_SVG = OR_SVG + " M0.6,-1.5 Q1.2,0 0.6,1.5";
    private static final String BUFFER_SVG = "M0,0 H1 M1,-1 V1 L3.2,0 Z M3.2,0 H4";
    private static final String NOT_SVG = "M0,0 H1 M1,-1 V1 L3.2,0 Z M3.6,0 H4 M3.2,0 A0.2,0.2 0 1,0 3.6,0 A0.2,0.2 0 1,0 3.2,0";
    private static final String DIODE_STROKE_SVG = "M0,0 H1.5 M2.5,0 H4 M2.5,-0.6 V0.6";
    private static final String DIODE_FILL_SVG = "M1.5,-0.6 V0.6 L2.5,0 Z";
    private static final String PLUS_MINUS_SVG = "M0.35,-0.6 H0.75 M0.55,-0.8 V-0.4 M3.25,-0.6 H3.65";
    private static final String CLOCK_WAVE_SVG = "M1,0 H2 M-0.6,0.4 V-0.4 H0 V0.4 H0.6 V-0.4";

    private static final Map<String, Renderer> RENDERERS = Map.ofEntries(
            Map.entry("resistor", (g, c, r, ink) -> strokeSvg(g, RESISTOR_SVG)),
            Map.entry("capacitor", (g, c, r, ink) -> strokeSvg(g, CAPACITOR_SVG)),
            Map.entry("inductor", (g, c, r, ink) -> strokeSvg(g, INDUCTOR_SVG)),
            Map.entry("dc-voltage", (g, c, r, ink) -> drawDcSource(g)),
            Map.entry("ac-voltage", (g, c, r, ink) -> drawAcSource(g)),
            Map.entry(Parts.GROUND, (g, c, r, ink) -> strokeSvg(g, GROUND_SVG)),
            Map.entry("switch", Symbols::drawSwitch),
            Map.entry("diode", (g, c, r, ink) -> diode(g)),
            Map.entry(Parts.LED, Symbols::drawLed),
            Map.entry("opamp", (g, c, r, ink) -> strokeSvg(g, OPAMP_SVG)),
            Map.entry(Parts.AMMETER, (g, c, r, ink) -> drawAmmeter(g, ink)),
            Map.entry(Parts.VOLTAGE_PROBE, (g, c, r, ink) -> drawProbe(g, ink)),
            Map.entry("and", (g, c, r, ink) -> strokeSvg(g, AND_SVG)),
            Map.entry("or", (g, c, r, ink) -> strokeSvg(g, OR_SVG)),
            Map.entry("xor", (g, c, r, ink) -> strokeSvg(g, XOR_SVG)),
            Map.entry("buffer", (g, c, r, ink) -> strokeSvg(g, BUFFER_SVG)),
            Map.entry("not", (g, c, r, ink) -> strokeSvg(g, NOT_SVG)),
            Map.entry("logic-switch", Symbols::drawLogicSwitch),
            Map.entry("clock", (g, c, r, ink) -> drawClock(g)),
            Map.entry(Parts.LAMP, Symbols::drawLamp),
            Map.entry("dff", (g, c, r, ink) -> box(g, Parts.get(c.type()), ink)),
            Map.entry("jkff", (g, c, r, ink) -> box(g, Parts.get(c.type()), ink))
    );

    private Symbols() {}

    static void draw(GraphicsContext g, Component c, Readings r, Color ink) {
        g.setStroke(ink);
        g.setFill(ink);
        g.setLineWidth(0.1);
        Renderer renderer = RENDERERS.get(c.type());
        if (renderer != null) renderer.draw(g, c, r, ink);
        else fallbackBox(g, Parts.get(c.type()));
    }

    private static void svg(GraphicsContext g, String path) {
        g.beginPath();
        g.appendSVGPath(path);
    }

    private static void strokeSvg(GraphicsContext g, String path) {
        svg(g, path);
        g.stroke();
    }

    private static void fillSvg(GraphicsContext g, String path) {
        svg(g, path);
        g.fill();
    }

    private static void drawDcSource(GraphicsContext g) {
        sourceCircle(g);
        plusMinus(g);
    }

    private static void drawAcSource(GraphicsContext g) {
        sourceCircle(g);
        g.beginPath();
        for (int i = 0; i <= 20; i++) {
            double x = 1.4 + 1.2 * i / 20.0, y = -0.4 * Math.sin(2 * Math.PI * i / 20.0);
            if (i == 0) g.moveTo(x, y);
            else g.lineTo(x, y);
        }
        g.stroke();
        plusMinus(g);
    }

    private static void drawSwitch(GraphicsContext g, Component c, Readings r, Color ink) {
        Boolean on = r.switchOn(c.id());
        boolean closed = on != null ? on : Boolean.parseBoolean(c.property("closed"));
        g.strokeLine(0, 0, 1, 0);
        g.strokeLine(3, 0, 4, 0);
        g.strokeOval(0.85, -0.15, 0.3, 0.3);
        g.strokeOval(2.85, -0.15, 0.3, 0.3);
        if (closed) g.strokeLine(1.1, -0.1, 2.9, -0.1);
        else g.strokeLine(1.1, -0.1, 2.7, -1.0);
        label(g, closed ? "on" : "off", 2, 0.8, 0.6, ink);
    }

    private static void drawLed(GraphicsContext g, Component c, Readings r, Color ink) {
        double i = r.current(c.id());
        boolean lit = i > 1e-3;
        if (lit) {
            double brightness = Math.min(1, i / 0.01);
            g.setFill(ledColor(c.property("color")).deriveColor(0, 1, 1, 0.35 + 0.65 * brightness));
            g.fillOval(1.0, -1.0, 2.0, 2.0);
            g.setFill(ink);
        }
        diode(g);
        double len = lit ? 0.9 : 0.5;
        g.strokeLine(2.0, -0.7, 2.0 + len * 0.6, -0.7 - len);
        g.strokeLine(2.5, -0.5, 2.5 + len * 0.6, -0.5 - len);
    }

    private static void drawAmmeter(GraphicsContext g, Color ink) {
        sourceCircle(g);
        label(g, "A", 2, 0, 1.0, ink);
    }

    private static void drawProbe(GraphicsContext g, Color ink) {
        g.strokeLine(0, 0, 0.8, -0.8);
        g.strokeOval(0.7, -1.9, 1.2, 1.2);
        label(g, "V", 1.3, -1.3, 0.8, ink);
    }

    private static void drawLogicSwitch(GraphicsContext g, Component c, Readings r, Color ink) {
        Boolean on = r.switchOn(c.id());
        boolean high = on != null ? on : Boolean.parseBoolean(c.property("on"));
        g.setFill(high ? HIGH.deriveColor(0, 1, 1, 0.25) : Color.TRANSPARENT);
        g.fillRoundRect(-1, -1, 2, 2, 0.5, 0.5);
        g.setFill(ink);
        g.strokeRoundRect(-1, -1, 2, 2, 0.5, 0.5);
        g.strokeLine(1, 0, 2, 0);
        label(g, high ? "1" : "0", 0, 0, 1.2, ink);
    }

    private static void drawClock(GraphicsContext g) {
        g.strokeRoundRect(-1, -1, 2, 2, 0.5, 0.5);
        strokeSvg(g, CLOCK_WAVE_SVG);
    }

    private static void drawLamp(GraphicsContext g, Component c, Readings r, Color ink) {
        Logic v = r.logic(c, 0);
        g.strokeLine(0, 0, 0.5, 0);
        if (v == Logic.HIGH) {
            g.setFill(LAMP_ON);
            g.fillOval(0.5, -1, 2, 2);
            for (int k = 0; k < 8; k++) {
                double a = Math.PI * k / 4;
                g.strokeLine(1.5 + 1.15 * Math.cos(a), 1.15 * Math.sin(a), 1.5 + 1.45 * Math.cos(a), 1.45 * Math.sin(a));
            }
            g.setFill(ink);
        }
        g.strokeOval(0.5, -1, 2, 2);
        if (v != null) label(g, String.valueOf(v.symbol()), 1.5, 0, 1.0, ink);
    }

    private static void fallbackBox(GraphicsContext g, PartDef def) {
        int[] b = def.bounds();
        g.strokeRect(b[0], b[1], b[2] - b[0], b[3] - b[1]);
    }

    private static Color ledColor(String name) {
        return switch (name == null ? "red" : name) {
            case "green" -> Color.LIMEGREEN;
            case "yellow" -> Color.GOLD;
            case "blue" -> Color.DODGERBLUE;
            case "white" -> Color.LIGHTGRAY;
            default -> Color.RED;
        };
    }

    private static void sourceCircle(GraphicsContext g) {
        g.strokeLine(0, 0, 1, 0);
        g.strokeLine(3, 0, 4, 0);
        g.strokeOval(1, -1, 2, 2);
    }

    private static void plusMinus(GraphicsContext g) {
        g.setLineWidth(0.07);
        strokeSvg(g, PLUS_MINUS_SVG);
        g.setLineWidth(0.1);
    }

    private static void diode(GraphicsContext g) {
        strokeSvg(g, DIODE_STROKE_SVG);
        fillSvg(g, DIODE_FILL_SVG);
    }

    private static void box(GraphicsContext g, PartDef def, Color ink) {
        int[] b = def.bounds();
        g.strokeRect(1, b[1], 3, b[3] - b[1]);
        for (int i = 0; i < def.pins().size(); i++) {
            var p = def.pins().get(i);
            boolean left = p.x() == 0;
            g.strokeLine(p.x(), p.y(), left ? 1 : 4, p.y());
            String name = p.name();
            if (name.equals("CLK")) {
                g.strokePolyline(new double[] {1, 1.35, 1}, new double[] {p.y() - 0.3, p.y(), p.y() + 0.3}, 3);
                name = "";
            }
            label(g, name, left ? 1.6 : 3.4, p.y(), 0.6, ink);
        }
        label(g, def.id().equals("dff") ? "D FF" : "JK FF", 2.5, b[3] - 0.5, 0.55, ink);
    }

    static void label(GraphicsContext g, String text, double x, double y, double size, Color color) {
        if (text == null || text.isEmpty()) return;
        Affine t = g.getTransform();
        Point2D p = t.transform(x, y);
        double scale = Math.hypot(t.getMxx(), t.getMyx());
        g.save();
        g.setTransform(new Affine());
        g.setFill(color);
        g.setFont(Font.font("System", FontWeight.NORMAL, Math.max(7, size * scale)));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(text, p.getX(), p.getY());
        g.restore();
    }

    static String caption(Component c, Readings r) {
        PartDef def = Parts.get(c.type());
        return switch (c.type()) {
            case Parts.VOLTAGE_PROBE -> c.id() + " " + Values.format(r.voltage(c, 0), "V");
            case Parts.AMMETER -> c.id() + " " + Values.format(r.current(c.id()), "A");
            default -> {
                if (def.mainValue() == null) yield c.id();
                var p = def.property(def.mainValue());
                String v = c.properties().getOrDefault(def.mainValue(), p.defaultValue());
                if (p.kind() == PropertyDef.Kind.CHOICE) yield c.id() + " " + v;
                yield c.id() + " " + (v == null ? "" : v.strip()) + (p.unit().isEmpty() || v == null || Values.hasUnit(v) ? "" : p.unit());
            }
        };
    }
}
