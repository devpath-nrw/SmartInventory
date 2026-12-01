package org.example;

import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.List;
import java.util.Arrays;
import java.util.function.Consumer;

import static org.example.InventoryVisuals.*;

final class InventoryProductsView extends VBox {
    private final TableView<InventoryProduct> table = new TableView<>();
    private final TextField search = new TextField();
    private final ComboBox<FilterChoice<ProductCategory>> category = choices("Alle Kategorien", ProductCategory.values());
    private final ComboBox<FilterChoice<StockStatus>> status = choices("Alle Status", StockStatus.values());
    private final Label resultCount = label("", "results-count");
    private final Label placeholderTitle = label("", "panel-title");
    private final Label placeholderDetail = label("", "muted");
    private final FilteredList<InventoryProduct> filtered;
    private boolean loaded;
    private String loadError;

    InventoryProductsView(ObservableList<InventoryProduct> products, ReadOnlyBooleanProperty busy,
                          Consumer<InventoryProduct> edit, Consumer<InventoryProduct> delete,
                          Consumer<List<InventoryProduct>> export) {
        filtered = new FilteredList<>(products);
        getStyleClass().addAll("surface", "products-view");
        setMinHeight(0);

        search.setPromptText("Name oder ID suchen");
        search.setAccessibleText("Produkte suchen");
        search.getStyleClass().add("search-field");
        HBox searchBox = new HBox(8, icon(Icon.SEARCH, "#8da4bd"), search);
        searchBox.setAlignment(Pos.CENTER_LEFT);
        searchBox.getStyleClass().add("search-box");
        searchBox.setMinWidth(142);
        searchBox.setMaxWidth(390);
        HBox.setHgrow(search, Priority.ALWAYS);
        HBox.setHgrow(searchBox, Priority.ALWAYS);

        Button editButton = button("Bearbeiten", Icon.EDIT, "secondary");
        editButton.setOnAction(event -> edit.accept(table.getSelectionModel().getSelectedItem()));
        Button deleteButton = button("Löschen", Icon.DELETE, "danger-outline");
        deleteButton.setOnAction(event -> delete.accept(table.getSelectionModel().getSelectedItem()));
        var selectionUnavailable = busy.or(table.getSelectionModel().selectedItemProperty().isNull());
        editButton.disableProperty().bind(selectionUnavailable);
        deleteButton.disableProperty().bind(selectionUnavailable);

        Button exportButton = button("CSV exportieren", Icon.EXPORT, "secondary");
        exportButton.disableProperty().bind(busy.or(Bindings.isEmpty(filtered)));
        exportButton.setOnAction(event -> export.accept(List.copyOf(table.getItems())));

        category.setAccessibleText("Kategorie filtern");
        status.setAccessibleText("Bestandsstatus filtern");
        Button reset = button("Zurücksetzen", Icon.REFRESH, "secondary");
        reset.disableProperty().bind(Bindings.createBooleanBinding(() -> !filter().active(),
                search.textProperty(), category.valueProperty(), status.valueProperty()));
        reset.setOnAction(event -> {
            search.clear();
            category.getSelectionModel().selectFirst();
            status.getSelectionModel().selectFirst();
        });
        category.setPrefWidth(161);
        status.setPrefWidth(162);
        HBox filterBar = new HBox(8, searchBox, category, status, reset);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.getStyleClass().add("filter-toolbar");

        configureTable();
        resultCount.textProperty().bind(Bindings.createStringBinding(() -> {
            int shown = filtered.size();
            return !filter().active() ? shown + (shown == 1 ? " Produkt" : " Produkte")
                    : shown + " von " + products.size() + " Produkten";
        }, filtered, products, search.textProperty(), category.valueProperty(), status.valueProperty()));
        HBox toolbar = new HBox(8, resultCount, spacer(), editButton, deleteButton, exportButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.getStyleClass().add("table-toolbar");

        VBox.setVgrow(table, Priority.ALWAYS);
        getChildren().addAll(filterBar, toolbar, table);
        search.textProperty().addListener(observable -> applyFilters());
        category.valueProperty().addListener(observable -> applyFilters());
        status.valueProperty().addListener(observable -> applyFilters());
        updatePlaceholder();
    }

    private ProductFilter filter() {
        return new ProductFilter(search.getText(), category.getValue().value(), status.getValue().value());
    }

    private void applyFilters() {
        filtered.setPredicate(filter());
        updatePlaceholder();
    }

    private static <T> ComboBox<FilterChoice<T>> choices(String all, T[] values) {
        var options = FXCollections.<FilterChoice<T>>observableArrayList();
        options.add(new FilterChoice<>(all, null));
        Arrays.stream(values).map(value -> new FilterChoice<>(value.toString(), value)).forEach(options::add);
        var combo = new ComboBox<>(options);
        combo.getStyleClass().add("inventory-choice");
        combo.getSelectionModel().selectFirst();
        return combo;
    }

    private record FilterChoice<T>(String label, T value) {
        @Override
        public String toString() {
            return label;
        }
    }

    private void configureTable() {
        TableColumn<InventoryProduct, Integer> id = column("ID", 64);
        id.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().id()));
        appendStyle(id, "id-column");

        TableColumn<InventoryProduct, String> name = new TableColumn<>("Produktname");
        name.setMinWidth(158);
        name.setPrefWidth(252);
        name.setReorderable(false);
        name.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        name.setCellFactory(column -> new TableCell<>() {
            private final Label productName = label("", "product-name");

            {
                productName.setWrapText(true);
                productName.setMinWidth(0);
                productName.setMinHeight(Region.USE_PREF_SIZE);
                productName.maxWidthProperty().bind(column.widthProperty().subtract(25));
            }

            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                productName.setText(empty ? "" : value);
                setGraphic(empty ? null : productName);
                setAccessibleText(empty ? null : value);
                setTooltip(empty ? null : new Tooltip(value));
            }

            @Override
            protected double computePrefHeight(double width) {
                if (isEmpty()) {
                    return super.computePrefHeight(width);
                }
                return Math.max(37, productName.prefHeight(column.getWidth() - 25)
                        + snappedTopInset() + snappedBottomInset());
            }
        });

        TableColumn<InventoryProduct, String> productCategory = column("Kategorie", 142);
        productCategory.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().category().toString()));
        appendStyle(productCategory, "metadata-column");

        TableColumn<InventoryProduct, BigDecimal> price = moneyColumn("Einzelpreis", 109);
        price.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().price()));

        TableColumn<InventoryProduct, InventoryProduct> quantity = column("Bestand / Min.", 122);
        quantity.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        quantity.setComparator(java.util.Comparator.comparingInt(InventoryProduct::quantity)
                .thenComparingInt(InventoryProduct::minimumStock));
        quantity.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(InventoryProduct product, boolean empty) {
                super.updateItem(product, empty);
                setText(empty || product == null ? null : units(product.quantity()) + " / " + units(product.minimumStock()));
                setTooltip(empty || product == null ? null : new Tooltip("Mindestbestand: " + units(product.minimumStock())));
            }
        });
        appendStyle(quantity, "numeric-column");

        TableColumn<InventoryProduct, StockStatus> stock = column("Status", 143);
        stock.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().stockStatus()));
        stock.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(StockStatus value, boolean empty) {
                super.updateItem(value, empty);
                setGraphic(empty || value == null ? null : statusPill(value));
            }
        });
        appendStyle(stock, "metadata-column");

        TableColumn<InventoryProduct, BigDecimal> value = moneyColumn("Lagerwert", 120);
        value.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(InventoryMetrics.stockValue(cell.getValue())));

        table.getColumns().setAll(List.of(id, name, quantity, stock, productCategory, price, value));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.widthProperty().addListener((observable, before, width) -> {
            boolean narrow = width.doubleValue() < 900;
            var policy = narrow ? TableView.UNCONSTRAINED_RESIZE_POLICY
                    : TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS;
            if (table.getColumnResizePolicy() != policy) {
                table.setColumnResizePolicy(policy);
            }
            if (narrow) {
                double criticalWidth = id.getWidth() + quantity.getWidth() + stock.getWidth() + 26;
                name.setPrefWidth(Math.max(name.getMinWidth(), Math.min(274, width.doubleValue() - criticalWidth)));
            }
        });
        table.getStyleClass().add("products-table");

        VBox empty = new VBox(10, iconTile(Icon.PRODUCTS, "#64d4ea", "tile-cyan"),
                placeholderTitle, placeholderDetail);
        empty.setAlignment(Pos.CENTER);
        empty.getStyleClass().add("empty-state");
        placeholderDetail.setWrapText(true);
        placeholderDetail.setMaxWidth(320);
        placeholderDetail.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        table.setPlaceholder(empty);

        SortedList<InventoryProduct> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
    }

    private static <T> TableColumn<InventoryProduct, T> column(String title, double width) {
        TableColumn<InventoryProduct, T> column = new TableColumn<>(title);
        column.setMinWidth(width);
        column.setPrefWidth(width);
        column.setMaxWidth(width);
        column.setResizable(false);
        column.setReorderable(false);
        return column;
    }

    private static void appendStyle(TableColumn<InventoryProduct, ?> column, String style) {
        column.getStyleClass().add(style);
    }

    private static TableColumn<InventoryProduct, BigDecimal> moneyColumn(String title, double width) {
        TableColumn<InventoryProduct, BigDecimal> column = column(title, width);
        appendStyle(column, "numeric-column");
        column.setCellFactory(ignored -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : money(value));
            }
        });
        return column;
    }

    void showLoading() {
        loadError = null;
        updatePlaceholder();
    }

    void showLoaded() {
        loaded = true;
        loadError = null;
        updatePlaceholder();
    }

    void showLoadError(String message) {
        loadError = message;
        updatePlaceholder();
    }

    private void updatePlaceholder() {
        if (loadError != null && !loaded) {
            placeholderTitle.setText("Produkte konnten nicht geladen werden");
            placeholderDetail.setText(loadError);
        } else if (!loaded) {
            placeholderTitle.setText("Produkte werden geladen …");
            placeholderDetail.setText("");
        } else if (filter().active()) {
            placeholderTitle.setText("Keine Treffer");
            placeholderDetail.setText("Ändere die Suche oder setze die Filter zurück.");
        } else {
            placeholderTitle.setText("Noch keine Produkte");
            placeholderDetail.setText("Lege einen Artikel an, um den Bestand zu verwalten.");
        }
    }
}
