package org.example;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;
import java.util.function.Function;

import static org.example.InventoryVisuals.*;

final class InventoryDashboard extends ScrollPane {
    private final Label productCount = label("—", "kpi-value");
    private final Label stockCount = label("—", "kpi-value");
    private final Label stockValue = label("—", "kpi-value");
    private final RankingChart stockChart = new RankingChart("Bestand nach Produkt",
            "Artikel mit dem höchsten Stückbestand", "stock-fill");
    private final RankingChart valueChart = new RankingChart("Lagerwert nach Produkt",
            "Artikel mit der höchsten Kapitalbindung", "value-fill");
    private final Label available = label("Verfügbar  —", "availability-label");
    private final Label lowCount = label("—", "kpi-value");
    private final Label outCount = label("—", "kpi-value");
    private final Label low = label("Niedriger Bestand  —", "availability-label");
    private final Label unavailable = label("Nicht auf Lager  —", "availability-label");
    private final StackPane availabilityTrack = new StackPane();
    private final VBox categoryRows = new VBox(12);
    private static final int ALERT_PREVIEW = 5;
    private final VBox alertRows = new VBox(0);
    private final Button showMore = new Button();
    private List<InventoryProduct> alerts = List.of();
    private boolean expanded;

    InventoryDashboard() {
        getStyleClass().add("dashboard-scroll");
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);

        HBox primaryCards = new HBox(9);
        HBox secondaryCards = new HBox(9);
        VBox cards = new VBox(9, primaryCards, secondaryCards);
        secondaryCards.managedProperty().bind(secondaryCards.visibleProperty());
        List<VBox> metrics = List.of(
                card("Gesamtprodukte", productCount, "Verschiedene Artikel", Icon.PRODUCTS, "tile-cyan"),
                card("Artikel auf Lager", stockCount, "Stück im Gesamtbestand", Icon.LAYERS, "tile-blue"),
                card("Lagerwert", stockValue, "Einzelpreis × Bestand", Icon.VALUE, "tile-cyan"),
                card("Niedriger Bestand", lowCount, "An oder unter dem Minimum", Icon.WARNING, "tile-warning"),
                card("Nicht auf Lager", outCount, "Ohne verfügbaren Bestand", Icon.WARNING, "tile-danger"));
        metrics.forEach(card -> {
            card.setMinWidth(0);
            card.setPrefWidth(0);
            card.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(card, Priority.ALWAYS);
        });
        arrangeCards(primaryCards, secondaryCards, metrics, true);
        viewportBoundsProperty().addListener((observable, old, bounds) -> {
            boolean compact = bounds.getWidth() < 960;
            if (secondaryCards.isVisible() != compact) {
                arrangeCards(primaryCards, secondaryCards, metrics, compact);
            }
        });
        availabilityTrack.getStyleClass().add("availability-track");
        HBox availabilityHeader = new HBox(13, label("Bestandsstatus", "panel-title"), spacer(),
                legend(available, "legend-cyan"), legend(low, "legend-amber"), legend(unavailable, "legend-red"));
        availabilityHeader.setAlignment(Pos.CENTER_LEFT);
        VBox statusPanel = new VBox(13, availabilityHeader, availabilityTrack);
        statusPanel.getStyleClass().addAll("surface", "availability-panel");

        VBox categories = new VBox(16, new VBox(4, label("Sortiment nach Kategorie", "panel-title"),
                label("Anzahl verschiedener Produkte je Kategorie", "muted")), categoryRows);
        categories.getStyleClass().addAll("surface", "chart-card");
        VBox alerts = replenishmentPanel();
        VBox content = new VBox(13, cards, statusPanel, paired(alerts, categories),
                paired(stockChart, valueChart));
        content.getStyleClass().add("dashboard-content");
        setContent(content);
        showInitialState("Bestandsdaten werden geladen …");
    }

    void showInitialState(String message) {
        stockChart.showEmpty(message);
        valueChart.showEmpty(message);
        categoryRows.getChildren().setAll(label(message, "chart-empty"));
        alertRows.getChildren().setAll(label(message, "chart-empty"));
        showMore.setVisible(false);
    }

    void render(InventoryMetrics metrics) {
        productCount.setText(units(metrics.productCount()));
        stockCount.setText(units(metrics.totalStock()));
        stockValue.setText(money(metrics.totalValue()));
        lowCount.setText(units(metrics.lowStockCount()));
        outCount.setText(units(metrics.outOfStockCount()));
        stockChart.render(metrics.highestStock(), product -> BigDecimal.valueOf(product.quantity()),
                value -> units(value.longValueExact()) + " Stk.", "Keine Produkte auf Lager.");
        valueChart.render(metrics.highestValue(), InventoryMetrics::stockValue, InventoryVisuals::money,
                "Kein bewerteter Bestand vorhanden.");

        available.setText("Verfügbar  " + units(metrics.availableCount()));
        low.setText("Niedriger Bestand  " + units(metrics.lowStockCount()));
        unavailable.setText("Nicht auf Lager  " + units(metrics.outOfStockCount()));
        availabilityTrack.getChildren().clear();
        if (metrics.productCount() > 0) {
            addFill(availabilityTrack, 1, "availability-out");
            addFill(availabilityTrack, (double) metrics.inStockCount() / metrics.productCount(), "availability-low");
            addFill(availabilityTrack, (double) metrics.availableCount() / metrics.productCount(), "availability-fill");
        }
        categoryRows.getChildren().clear();
        for (ProductCategory category : ProductCategory.values()) {
            Integer count = metrics.categories().get(category);
            if (count != null) {
                categoryRows.getChildren().add(bar(category.toString(), units(count),
                        (double) count / metrics.productCount(), "category-fill"));
            }
        }
        if (categoryRows.getChildren().isEmpty()) {
            categoryRows.getChildren().add(label("Noch keine Produkte vorhanden.", "chart-empty"));
        }
        alerts = metrics.replenishment();
        renderAlerts();
    }

    private GridPane paired(VBox first, VBox second) {
        GridPane grid = equalColumns(2);
        grid.setVgap(16);
        grid.add(first, 0, 0);
        grid.add(second, 1, 0);
        viewportBoundsProperty().addListener((observable, before, bounds) -> {
            boolean stacked = bounds.getWidth() < 800;
            GridPane.setColumnIndex(second, stacked ? 0 : 1);
            GridPane.setRowIndex(second, stacked ? 1 : 0);
            GridPane.setColumnSpan(first, stacked ? 2 : 1);
            GridPane.setColumnSpan(second, stacked ? 2 : 1);
        });
        return grid;
    }

    private VBox replenishmentPanel() {
        showMore.getStyleClass().addAll("action", "secondary");
        showMore.managedProperty().bind(showMore.visibleProperty());
        showMore.setOnAction(event -> {
            expanded = !expanded;
            renderAlerts();
        });
        VBox panel = new VBox(9, new VBox(3, label("Nachschubbedarf", "panel-title"),
                label("Fehlbestand zuerst, dann nach Fehlmenge", "muted")), alertRows, showMore);
        panel.getStyleClass().addAll("surface", "chart-card");
        return panel;
    }

    private void renderAlerts() {
        alertRows.getChildren().clear();
        showMore.setVisible(alerts.size() > ALERT_PREVIEW);
        showMore.setText(expanded ? "Weniger anzeigen" : "Alle " + alerts.size() + " Fälle anzeigen");
        if (alerts.isEmpty()) {
            alertRows.getChildren().add(label("Kein Nachschubbedarf.", "chart-empty"));
            return;
        }
        int visible = expanded ? alerts.size() : Math.min(ALERT_PREVIEW, alerts.size());
        for (InventoryProduct product : alerts.subList(0, visible)) {
            Label name = label(product.name(), "chart-product");
            name.setMinWidth(0);
            name.setTooltip(new Tooltip(product.name()));
            VBox details = new VBox(2, name, label("ID " + product.id() + "  ·  "
                    + units(product.quantity()) + " / " + units(product.minimumStock()) + " Stk.", "muted"));
            details.setMinWidth(0);
            HBox.setHgrow(details, Priority.ALWAYS);
            HBox row = new HBox(9, details, statusPill(product.stockStatus()));
            row.getStyleClass().add("alert-row");
            row.setAlignment(Pos.CENTER_LEFT);
            alertRows.getChildren().add(row);
        }
    }


    private static void arrangeCards(HBox first, HBox second, List<VBox> cards, boolean compact) {
        first.getChildren().clear();
        second.getChildren().clear();
        first.getChildren().setAll(compact ? cards.subList(0, 3) : cards);
        if (compact) {
            second.getChildren().setAll(cards.subList(3, 5));
        }
        second.setVisible(compact);
    }

    private static GridPane equalColumns(int count) {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        for (int i = 0; i < count; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / count);
            column.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(column);
        }
        return grid;
    }

    private static VBox card(String title, Label value, String caption, Icon icon, String tileStyle) {
        Label captionLabel = label(title, "kpi-label");
        captionLabel.setMinWidth(Region.USE_PREF_SIZE);
        fitNumericText(value, 24);
        HBox heading = new HBox(7, iconTile(icon, "#65daef", tileStyle), captionLabel);
        heading.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(7, heading, value);
        Tooltip.install(card, new Tooltip(caption));
        card.getStyleClass().addAll("surface", "kpi-card");
        return card;
    }

    private static HBox legend(Label title, String style) {
        Region dot = new Region();
        dot.getStyleClass().addAll("legend-dot", style);
        HBox item = new HBox(7, dot, title);
        item.setAlignment(Pos.CENTER_LEFT);
        return item;
    }

    private static void addFill(StackPane track, double fraction, String style) {
        Region fill = new Region();
        fill.getStyleClass().add(style);
        fill.maxWidthProperty().bind(track.widthProperty().multiply(fraction));
        StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        track.getChildren().add(fill);
    }

    private static VBox bar(String description, String measure, double fraction, String style) {
        Label name = label(description, "chart-product");
        name.setMinWidth(0);
        name.setTooltip(new Tooltip(description));
        Label amount = label(measure, "chart-value");
        amount.setMinWidth(Region.USE_PREF_SIZE);
        HBox caption = new HBox(12, name, spacer(), amount);
        caption.setAlignment(Pos.CENTER_LEFT);

        StackPane track = new StackPane();
        track.getStyleClass().add("chart-track");
        addFill(track, fraction, style);
        return new VBox(6, caption, track);
    }

    private static final class RankingChart extends VBox {
        private final VBox rows = new VBox(12);
        private final String fillStyle;

        RankingChart(String title, String subtitle, String fillStyle) {
            this.fillStyle = fillStyle;
            getStyleClass().addAll("surface", "chart-card");
            setSpacing(17);
            VBox heading = new VBox(4, label(title, "panel-title"), label(subtitle, "muted"));
            getChildren().addAll(heading, rows);
            VBox.setVgrow(rows, Priority.ALWAYS);
        }

        void showEmpty(String message) {
            Label empty = label(message, "chart-empty");
            empty.setWrapText(true);
            rows.getChildren().setAll(empty);
        }

        void render(List<InventoryProduct> products, Function<InventoryProduct, BigDecimal> measure,
                    Function<BigDecimal, String> format, String emptyMessage) {
            if (products.isEmpty()) {
                showEmpty(emptyMessage);
                return;
            }
            BigDecimal maximum = measure.apply(products.getFirst());
            rows.getChildren().clear();
            for (InventoryProduct product : products) {
                BigDecimal value = measure.apply(product);
                rows.getChildren().add(bar(product.name(), format.apply(value),
                        value.divide(maximum, MathContext.DECIMAL64).doubleValue(), fillStyle));
            }
        }
    }
}
