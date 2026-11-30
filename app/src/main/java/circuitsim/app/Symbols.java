package circuitsim.app;

import circuitsim.core.model.Component;
import circuitsim.core.parts.PartDef;
import circuitsim.core.parts.Parts;
import circuitsim.core.parts.Values;
import circuitsim.engine.digital.Logic;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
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

    static final Readings NONE = new Readings() {
        public Logic logic(Component c, int pin) { return null; }

        public double voltage(Component c, int pin) { return Double.NaN; }

        public double current(String id) { return Double.NaN; }

        public Boolean switchOn(String id) { return null; }
    };

    static final Color LAMP_ON = Color.web("#f5c400");
    static final Color HIGH = Color.web("#1f9d55");
    static final Color UNKNOWN = Color.web("#d64545");

    private Symbols() {}

    static void draw(GraphicsContext g, Component c, Readings r, Color ink) {
        PartDef def = Parts.get(c.type());
        g.setStroke(ink);
        g.setFill(ink);
        g.setLineWidth(0.1);
        switch (c.type()) {
            case "resistor" -> resistor(g);
            case "capacitor" -> capacitor(g);
            case "inductor" -> inductor(g);
            case "dc-voltage" -> {
                sourceCircle(g);
                plusMinus(g);
            }
            case "ac-voltage" -> {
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
            case Parts.GROUND -> {
                g.strokeLine(0, 0, 0, 1);
                g.strokeLine(-0.8, 1, 0.8, 1);
                g.strokeLine(-0.5, 1.35, 0.5, 1.35);
                g.strokeLine(-0.2, 1.7, 0.2, 1.7);
            }
            case "switch" -> {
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
            case "diode" -> diode(g);
            case Parts.LED -> {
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
            case "opamp" -> {
                g.strokePolygon(new double[] {0.6, 0.6, 3.6}, new double[] {-2, 2, 0}, 3);
                g.strokeLine(0, -1, 0.6, -1);
                g.strokeLine(0, 1, 0.6, 1);
                g.strokeLine(3.6, 0, 4, 0);
                g.strokeLine(0.9, -1, 1.5, -1);
                g.strokeLine(1.2, -1.3, 1.2, -0.7);
                g.strokeLine(0.9, 1, 1.5, 1);
            }
            case Parts.AMMETER -> {
                sourceCircle(g);
                label(g, "A", 2, 0, 1.0, ink);
            }
            case Parts.VOLTAGE_PROBE -> {
                g.strokeLine(0, 0, 0.8, -0.8);
                g.strokeOval(0.7, -1.9, 1.2, 1.2);
                label(g, "V", 1.3, -1.3, 0.8, ink);
            }
            case "and" -> andGate(g);
            case "or", "xor" -> orGate(g, c.type().equals("xor"));
            case "not", "buffer" -> {
                g.strokeLine(0, 0, 1, 0);
                g.strokePolygon(new double[] {1, 1, 3.2}, new double[] {-1, 1, 0}, 3);
                if (c.type().equals("not")) {
                    g.strokeOval(3.2, -0.2, 0.4, 0.4);
