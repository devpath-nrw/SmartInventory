package org.example;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import java.math.BigDecimal;
import java.util.Locale;

final class InventoryVisuals {
    enum Icon {
        DASHBOARD, PRODUCTS, LAYERS, VALUE, REFRESH, PLUS, SEARCH, EDIT, DELETE, WARNING, EXPORT
    }

    private InventoryVisuals() {
    }

    static Label label(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        return label;
    }

    static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    static Button button(String text, Icon icon, String variant) {
        Button button = new Button(text, icon(icon, variant.equals("primary") ? "#0a202a" : "#aebfd3"));
        button.getStyleClass().addAll("action", variant);
        button.setMinWidth(Region.USE_PREF_SIZE);
        return button;
    }

    static void fitNumericText(javafx.scene.control.Labeled value, double baseSize) {
        value.setMinWidth(0);
        value.setMaxWidth(Double.MAX_VALUE);
        javafx.scene.text.Text measure = new javafx.scene.text.Text();
        javafx.beans.InvalidationListener fit = unused -> {
            double available = value.getWidth() - value.getInsets().getLeft() - value.getInsets().getRight() - 2;
            if (available <= 0 || value.getText() == null || value.getText().isEmpty()) {
                return;
            }
            measure.setFont(javafx.scene.text.Font.font(value.getFont().getFamily(),
                    javafx.scene.text.FontWeight.BOLD, baseSize));
            measure.setText(value.getText());
            double fullWidth = measure.getLayoutBounds().getWidth();
            double size = fullWidth <= available ? baseSize : baseSize * available / fullWidth;
            value.setStyle(String.format(Locale.ROOT, "-fx-font-size: %.2fpx;", size));
        };
        value.widthProperty().addListener(fit);
        value.textProperty().addListener(fit);
    }

    static String money(BigDecimal value) {
        return String.format(Locale.GERMANY, "%,.2f €", value);
    }

    static String units(long value) {
        return String.format(Locale.GERMANY, "%,d", value);
    }

    static Node icon(Icon kind, String color) {
        Canvas canvas = new Canvas(18, 18);
        canvas.setMouseTransparent(true);
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setStroke(Color.web(color));
        g.setLineWidth(1.45);
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);
        switch (kind) {
            case DASHBOARD -> {
                g.strokeRoundRect(2, 2, 5.5, 5.5, 1.5, 1.5);
                g.strokeRoundRect(10.5, 2, 5.5, 5.5, 1.5, 1.5);
                g.strokeRoundRect(2, 10.5, 5.5, 5.5, 1.5, 1.5);
                g.strokeRoundRect(10.5, 10.5, 5.5, 5.5, 1.5, 1.5);
            }
            case PRODUCTS -> {
                g.strokePolyline(new double[]{2, 9, 16, 16, 9, 2, 2},
                        new double[]{5, 2, 5, 13, 16, 13, 5}, 7);
                g.strokePolyline(new double[]{2, 9, 16}, new double[]{5, 8, 5}, 3);
                g.strokeLine(9, 8, 9, 16);
            }
            case LAYERS -> {
                g.strokePolygon(new double[]{2, 9, 16, 9}, new double[]{5, 2, 5, 8}, 4);
                g.strokePolyline(new double[]{2, 9, 16}, new double[]{9, 12, 9}, 3);
                g.strokePolyline(new double[]{2, 9, 16}, new double[]{13, 16, 13}, 3);
            }
            case VALUE -> {
                g.strokeLine(3, 15, 16, 15);
                g.strokeLine(5, 12, 5, 9);
                g.strokeLine(9, 12, 9, 6);
                g.strokeLine(13, 12, 13, 3);
            }
            case REFRESH -> {
                g.strokeArc(3, 3, 12, 12, 35, 295, javafx.scene.shape.ArcType.OPEN);
                g.strokePolyline(new double[]{15, 15, 11.5}, new double[]{2.5, 6.5, 6.5}, 3);
            }
            case PLUS -> {
                g.strokeLine(9, 3, 9, 15);
                g.strokeLine(3, 9, 15, 9);
            }
            case SEARCH -> {
                g.strokeOval(2.5, 2.5, 9, 9);
                g.strokeLine(10.5, 10.5, 15, 15);
            }
            case EDIT -> g.strokePolygon(new double[]{3, 4, 13, 16, 7},
                    new double[]{15, 11, 2, 5, 14}, 5);
            case DELETE -> {
                g.strokeLine(3, 5, 15, 5);
                g.strokePolyline(new double[]{5, 6, 12, 13}, new double[]{5, 16, 16, 5}, 4);
                g.strokeLine(7, 2.5, 11, 2.5);
            }
            case WARNING -> {
                g.strokePolygon(new double[]{9, 16, 2}, new double[]{2.5, 15, 15}, 3);
                g.strokeLine(9, 7, 9, 10);
                g.strokeLine(9, 12.5, 9, 12.6);
            }
            case EXPORT -> {
                g.strokePolyline(new double[]{3, 3, 15, 15}, new double[]{11, 15, 15, 11}, 4);
                g.strokeLine(9, 2, 9, 11);
                g.strokePolyline(new double[]{6, 9, 12}, new double[]{8, 11, 8}, 3);
            }
        }
        return canvas;
    }

    static StackPane iconTile(Icon icon, String color, String style) {
        StackPane tile = new StackPane(icon(icon, color));
        tile.setAlignment(Pos.CENTER);
        tile.getStyleClass().addAll("icon-tile", style);
        return tile;
    }

    static Label statusPill(StockStatus status) {
        Region dot = new Region();
        dot.getStyleClass().add("stock-dot");
        Label text = label(status.toString(), "stock-pill");
        text.getStyleClass().add(status.style());
        text.setGraphic(dot);
        text.setMinWidth(Region.USE_PREF_SIZE);
        return text;
    }
}
