package org.example;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.FileChooser;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.example.InventoryVisuals.*;

public class InventoryApp extends Application {
    private final ObservableList<InventoryProduct> products = FXCollections.observableArrayList();
    private final BooleanProperty busy = new SimpleBooleanProperty();
    private final BooleanProperty compact = new SimpleBooleanProperty();
    private final BooleanProperty configured = new SimpleBooleanProperty();
    private final Label title = label("", "page-title");
    private final Label subtitle = label("", "page-subtitle");
    private final Label notice = label("Bereit", "status-text");
    private final Label serviceLabel = label("Verbindung wird geprüft", "service-label");
    private final Region serviceDot = new Region();
    private final StackPane page = new StackPane();

    private InventoryClient client;
    private ProductDialogs dialogs;
    private InventoryDashboard dashboard;
    private InventoryProductsView productsView;
    private Button dashboardNav;
    private Button productsNav;
    private Button add;
    private boolean hasSnapshot;

    @Override
    public void start(Stage stage) {
        String stylesheet = Objects.requireNonNull(getClass().getResource("/style.css")).toExternalForm();
        dialogs = new ProductDialogs(stage, stylesheet);
        dashboard = new InventoryDashboard();
        productsView = new InventoryProductsView(products, busy, this::showForm, this::deleteProduct,
                items -> exportCsv(stage, items));

        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-root");
        root.setLeft(sidebar());
        root.setCenter(workspace());

        var workingArea = Screen.getPrimary().getVisualBounds();
        double windowWidth = Math.min(1390, workingArea.getWidth() - 16);
        double windowHeight = Math.min(880, workingArea.getHeight() - 16);
        Scene scene = new Scene(root);
        scene.getStylesheets().add(stylesheet);
        compact.bind(scene.widthProperty().lessThan(1030));
        stage.setTitle("SmartInventory – Lagerverwaltung");
        stage.setMinWidth(Math.min(850, windowWidth));
        stage.setMinHeight(Math.min(620, windowHeight));
        stage.setScene(scene);
        stage.setWidth(windowWidth);
        stage.setHeight(windowHeight);
        stage.setX(workingArea.getMinX() + (workingArea.getWidth() - windowWidth) / 2);
        stage.setY(workingArea.getMinY() + (workingArea.getHeight() - windowHeight) / 2);
        showPage(true);
        stage.show();
        Platform.runLater(() -> {
            dashboardNav.requestFocus();
            dashboard.setVvalue(0);
        });

        try {
            client = InventoryClient.configured();
            configured.set(true);
            refresh();
        } catch (IllegalArgumentException exception) {
            showLoadError(exception.getMessage());
        }
    }

    private VBox sidebar() {
        var mark = iconTile(Icon.PRODUCTS, "#69daed", "brand-mark");
        Label brandName = label("SmartInventory", "brand-name");
        brandName.setMinWidth(Region.USE_PREF_SIZE);
        var brand = new VBox(2, brandName, label("Lagerverwaltung", "brand-subtitle"));
        brand.visibleProperty().bind(compact.not());
        brand.managedProperty().bind(brand.visibleProperty());
        HBox branding = new HBox(11, mark, brand);
        branding.getStyleClass().add("branding");
        branding.setAlignment(Pos.CENTER_LEFT);

        dashboardNav = nav("Dashboard", Icon.DASHBOARD, true);
        productsNav = nav("Produkte", Icon.PRODUCTS, false);
        VBox navigation = new VBox(6, dashboardNav, productsNav);
        navigation.getStyleClass().add("navigation");

        Region grow = new Region();
        VBox.setVgrow(grow, Priority.ALWAYS);
        serviceDot.getStyleClass().add("service-dot");
        serviceLabel.visibleProperty().bind(compact.not());
        serviceLabel.managedProperty().bind(serviceLabel.visibleProperty());
        HBox service = new HBox(9, serviceDot, serviceLabel);
        service.getStyleClass().add("service-state");
        service.setAlignment(Pos.CENTER_LEFT);
        Tooltip connectionTooltip = new Tooltip();
        connectionTooltip.textProperty().bind(serviceLabel.textProperty());
        Tooltip.install(service, connectionTooltip);

        VBox sidebar = new VBox(28, branding, navigation, grow, service);
        sidebar.getStyleClass().add("sidebar");
        sidebar.prefWidthProperty().bind(javafx.beans.binding.Bindings.when(compact).then(76).otherwise(204));
        sidebar.minWidthProperty().bind(sidebar.prefWidthProperty());
        sidebar.maxWidthProperty().bind(sidebar.prefWidthProperty());
        compact.addListener((observable, before, small) -> {
            if (small) {
                sidebar.getStyleClass().add("compact");
            } else {
                sidebar.getStyleClass().remove("compact");
            }
        });
        return sidebar;
    }

    private Button nav(String text, Icon icon, boolean showDashboard) {
        Button button = new Button(text, icon(icon, "#70cfe4"));
        button.getStyleClass().add("nav-item");
        button.setAccessibleText(text);
        button.setTooltip(new Tooltip(text));
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMinWidth(0);
        button.contentDisplayProperty().bind(javafx.beans.binding.Bindings.when(compact)
                .then(ContentDisplay.GRAPHIC_ONLY).otherwise(ContentDisplay.LEFT));
        button.setOnAction(event -> showPage(showDashboard));
        return button;
    }

    private BorderPane workspace() {
        subtitle.setWrapText(true);
        VBox headings = new VBox(5, title, subtitle);
        HBox.setHgrow(headings, Priority.ALWAYS);

        Button reload = button("Aktualisieren", Icon.REFRESH, "secondary");
        reload.setOnAction(event -> refresh());
        reload.disableProperty().bind(busy.or(configured.not()));
        add = button("Produkt hinzufügen", Icon.PLUS, "primary");
        add.setOnAction(event -> showForm(null));
        add.disableProperty().bind(busy.or(configured.not()));

        HBox header = new HBox(11, headings, reload, add);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("page-header");

        ProgressIndicator progress = new ProgressIndicator();
        progress.setMaxSize(15, 15);
        progress.setMinSize(15, 15);
        progress.visibleProperty().bind(busy);
        progress.managedProperty().bind(progress.visibleProperty());
        notice.setWrapText(true);
        notice.setMinHeight(Region.USE_PREF_SIZE);
        HBox.setHgrow(notice, Priority.ALWAYS);
        HBox footer = new HBox(8, progress, notice);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setMinHeight(Region.USE_PREF_SIZE);
        footer.getStyleClass().add("status-bar");

        page.setMinHeight(0);
        BorderPane workspace = new BorderPane(page, header, null, footer, null);
        BorderPane.setMargin(header, new Insets(0, 0, 16, 0));
        BorderPane.setMargin(footer, new Insets(16, 0, 0, 0));
        workspace.getStyleClass().add("workspace");
        return workspace;
    }

    private void showPage(boolean showDashboard) {
        title.setText(showDashboard ? "Dashboard" : "Produkte");
        subtitle.setText(showDashboard ? "Bestände, Lagerwert und Verfügbarkeit auf einen Blick."
                : "Produkte suchen, Bestände prüfen und Artikeldaten pflegen.");
        add.setVisible(!showDashboard);
        add.setManaged(!showDashboard);
        setActive(dashboardNav, showDashboard);
        setActive(productsNav, !showDashboard);
        page.getChildren().setAll(showDashboard ? dashboard : productsView);
    }

    private static void setActive(Button button, boolean active) {
        button.getStyleClass().remove("nav-active");
        if (active) {
            button.getStyleClass().add("nav-active");
        }
    }

    private void refresh() {
        productsView.showLoading();
        if (!hasSnapshot) {
            dashboard.showInitialState("Bestandsdaten werden geladen …");
        }
        runRequest(client::list, "Produkte werden geladen …", result -> {
            products.setAll(result);
            updateInventory();
            setService("Verbindung verfügbar", "service-online");
            setNotice("Produkte erfolgreich geladen.", "status-success");
        }, this::showLoadError);
    }

    private void showLoadError(String message) {
        productsView.showLoadError(message);
        if (!hasSnapshot) {
            dashboard.showInitialState("Bestandsdaten konnten nicht geladen werden.");
        }
        setService("Abruf fehlgeschlagen", "service-error");
        setNotice(message + (hasSnapshot ? " Der zuletzt geladene Bestand bleibt sichtbar." : ""), "status-error");
    }

    private void showForm(InventoryProduct current) {
        boolean editing = current != null;
        dialogs.edit(current, editing ? client::update : client::create, saved -> {
            products.removeIf(product -> product.id() == saved.id());
            products.add(saved);
            products.sort(Comparator.comparingInt(InventoryProduct::id));
            if (!hasSnapshot) {
                refresh();
                return;
            }
            updateInventory();
            setNotice(editing ? "Änderungen wurden gespeichert." : "Produkt wurde hinzugefügt.", "status-success");
        });
    }

    private void deleteProduct(InventoryProduct selected) {
        if (selected != null && dialogs.confirmDelete(selected)) {
            runRequest(() -> client.delete(selected.id()), "Produkt wird gelöscht …", ignored -> {
                products.removeIf(product -> product.id() == selected.id());
                updateInventory();
                setNotice("Produkt wurde gelöscht.", "status-success");
            }, message -> setNotice(message, "status-error"));
        }
    }

    private void updateInventory() {
        hasSnapshot = true;
        productsView.showLoaded();
        dashboard.render(InventoryMetrics.from(products));
    }

    private void exportCsv(Stage owner, List<InventoryProduct> items) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Produktliste als CSV exportieren");
        chooser.setInitialFileName("SmartInventory-" + LocalDate.now() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV-Dateien", "*.csv"));
        var file = chooser.showSaveDialog(owner);
        if (file == null) {
            return;
        }
        busy.set(true);
        setNotice("CSV-Datei wird gespeichert …", "status-loading");
        CompletableFuture.runAsync(() -> {
            try {
                InventoryCsv.export(file.toPath(), items);
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }).whenComplete((unused, failure) -> Platform.runLater(() -> {
            busy.set(false);
            if (failure == null) {
                setNotice("CSV-Datei gespeichert: " + file.getName(), "status-success");
            } else {
                setNotice("CSV-Datei konnte nicht gespeichert werden. Bitte Speicherort und Zugriffsrechte prüfen.",
                        "status-error");
            }
        }));
    }

    private <T> void runRequest(Supplier<CompletableFuture<T>> request, String message,
                                Consumer<T> success, Consumer<String> failure) {
        busy.set(true);
        setNotice(message, "status-loading");
        request.get().whenComplete((result, error) -> Platform.runLater(() -> {
            busy.set(false);
            if (error == null) {
                success.accept(result);
            } else {
                failure.accept(InventoryRequestException.message(error));
            }
        }));
    }

    private void setService(String message, String style) {
        serviceLabel.setText(message);
        serviceDot.getStyleClass().setAll("service-dot", style);
    }

    private void setNotice(String message, String style) {
        notice.setText(message);
        notice.getStyleClass().setAll("status-text", style);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
