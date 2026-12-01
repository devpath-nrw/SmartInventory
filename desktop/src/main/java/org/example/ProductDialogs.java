package org.example;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.example.InventoryVisuals.*;

final class ProductDialogs {
    private static final ButtonType CANCEL = new ButtonType("Abbrechen", ButtonBar.ButtonData.CANCEL_CLOSE);
    private final Window owner;
    private final String stylesheet;

    ProductDialogs(Window owner, String stylesheet) {
        this.owner = owner;
        this.stylesheet = stylesheet;
    }

    void edit(InventoryProduct existing, Function<InventoryProduct, CompletableFuture<InventoryProduct>> save,
              Consumer<InventoryProduct> onSaved) {
        boolean editing = existing != null;
        String title = editing ? "Produkt bearbeiten" : "Produkt hinzufügen";
        Dialog<ButtonType> dialog = dialog(title);
        TextField id = input("z. B. 101");
        TextField name = input("z. B. Industrie-Sensor");
        TextField price = input("z. B. 799,99");
        TextField quantity = input("z. B. 20");
        TextField minimum = input("z. B. 5");
        minimum.setText("0");
        ComboBox<ProductCategory> category = new ComboBox<>(FXCollections.observableArrayList(ProductCategory.values()));
        category.setMaxWidth(Double.MAX_VALUE);
        category.getStyleClass().add("inventory-choice");
        category.setValue(ProductCategory.OTHER);
        if (editing) {
            id.setText(Integer.toString(existing.id()));
            id.setEditable(false);
            id.getStyleClass().add("readonly-input");
            name.setText(existing.name());
            price.setText(existing.price().toPlainString().replace('.', ','));
            quantity.setText(Integer.toString(existing.quantity()));
            minimum.setText(existing.minimumStock().toString());
            category.setValue(existing.category());
        }

        GridPane fields = new GridPane();
        fields.setHgap(16);
        fields.setVgap(15);
        ColumnConstraints first = new ColumnConstraints();
        first.setPercentWidth(50);
        ColumnConstraints second = new ColumnConstraints();
        second.setPercentWidth(50);
        fields.getColumnConstraints().addAll(first, second);
        fields.add(field("Produktname", name), 0, 0, 2, 1);
        fields.add(field("Kategorie", category), 0, 1, 2, 1);
        fields.add(field("Produkt-ID", id), 0, 2);
        fields.add(field("Einzelpreis (€)", price), 1, 2);
        fields.add(field("Lagerbestand", quantity), 0, 3);
        fields.add(field("Mindestbestand", minimum), 1, 3);

        Label feedback = label("", "dialog-feedback");
        feedback.setWrapText(true);
        feedback.setMaxWidth(Double.MAX_VALUE);
        feedback.setMinHeight(Region.USE_PREF_SIZE);
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        feedback.visibleProperty().bind(feedback.managedProperty());
        VBox content = content(editing ? Icon.EDIT : Icon.PLUS, title,
                editing ? "Produktdaten ändern. Die Produkt-ID bleibt unverändert."
                        : "Eine eindeutige Produkt-ID und die Lagerdaten eingeben.", false);
        content.getChildren().addAll(fields, feedback);
        ScrollPane body = setBody(dialog, content);

        ButtonType submit = new ButtonType(editing ? "Änderungen speichern" : "Produkt hinzufügen",
                ButtonBar.ButtonData.OK_DONE);
        configureButtons(dialog, submit, "dialog-primary");
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(submit);
        var pending = new SimpleBooleanProperty();
        saveButton.disableProperty().bind(pending);
        dialog.getDialogPane().lookupButton(CANCEL).disableProperty().bind(pending);
        fields.disableProperty().bind(pending);
        dialog.setOnCloseRequest(event -> {
            if (pending.get()) {
                event.consume();
            }
        });
        dialog.setOnShown(event -> Platform.runLater(name::requestFocus));
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            InventoryProduct product;
            try {
                product = ProductFormValues.parse(id.getText(), name.getText(), price.getText(), quantity.getText(),
                        category.getValue(), minimum.getText());
            } catch (IllegalArgumentException exception) {
                showFeedback(body, feedback, exception.getMessage(), true);
                return;
            }
            pending.set(true);
            showFeedback(body, feedback, "Produkt wird gespeichert …", false);
            save.apply(product).whenComplete((saved, failure) -> Platform.runLater(() -> {
                pending.set(false);
                if (failure != null) {
                    showFeedback(body, feedback, InventoryRequestException.message(failure), true);
                    return;
                }
                dialog.setResult(submit);
                dialog.close();
                onSaved.accept(saved);
            }));
        });
        dialog.showAndWait();
    }

    boolean confirmDelete(InventoryProduct product) {
        Dialog<ButtonType> dialog = dialog("Produkt löschen");
        VBox content = content(Icon.WARNING, "Produkt endgültig löschen?",
                "Der Artikel und sein Lagerbestand werden dauerhaft entfernt.", true);
        Label name = label(product.name(), "delete-name");
        name.setWrapText(true);
        VBox summary = new VBox(5, name, label("Produkt-ID " + product.id()
                + "  ·  " + units(product.quantity()) + " Stück", "muted"));
        summary.getStyleClass().add("delete-summary");
        content.getChildren().add(summary);
        setBody(dialog, content);
        ButtonType delete = new ButtonType("Produkt löschen", ButtonBar.ButtonData.OK_DONE);
        configureButtons(dialog, delete, "dialog-destructive");
        ((Button) dialog.getDialogPane().lookupButton(delete)).setDefaultButton(false);
        Button cancel = (Button) dialog.getDialogPane().lookupButton(CANCEL);
        cancel.setDefaultButton(true);
        dialog.setOnShown(event -> Platform.runLater(cancel::requestFocus));
        return dialog.showAndWait().filter(delete::equals).isPresent();
    }

    private Dialog<ButtonType> dialog(String title) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(title);
        dialog.getDialogPane().getStylesheets().add(stylesheet);
        dialog.getDialogPane().getStyleClass().add("inventory-dialog");
        dialog.getDialogPane().setPrefWidth(490);
        return dialog;
    }

    private static void configureButtons(Dialog<ButtonType> dialog, ButtonType action, String style) {
        var pane = dialog.getDialogPane();
        pane.getButtonTypes().setAll(CANCEL, action);
        pane.lookupButton(CANCEL).getStyleClass().add("dialog-cancel");
        pane.lookupButton(action).getStyleClass().add(style);
    }

    private ScrollPane setBody(Dialog<ButtonType> dialog, VBox content) {
        ScrollPane body = new ScrollPane(content);
        body.getStyleClass().add("dialog-body");
        body.setFitToWidth(true);
        body.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        body.setMaxHeight(Math.max(160, Math.min(490, owner.getHeight() - 120)));
        dialog.getDialogPane().setContent(body);
        return body;
    }

    private static VBox content(Icon icon, String title, String description, boolean destructive) {
        Label details = label(description, "dialog-description");
        details.setWrapText(true);
        VBox heading = new VBox(4, label(title, "dialog-title"), details);
        heading.setMinWidth(0);
        HBox.setHgrow(heading, Priority.ALWAYS);
        HBox header = new HBox(14,
                iconTile(icon, destructive ? "#f799a3" : "#65daef", destructive ? "tile-danger" : "tile-cyan"),
                heading);
        header.setAlignment(Pos.TOP_LEFT);
        VBox content = new VBox(19, header);
        content.getStyleClass().add("dialog-content");
        return content;
    }

    private static TextField input(String placeholder) {
        TextField input = new TextField();
        input.setPromptText(placeholder);
        input.getStyleClass().add("form-input");
        return input;
    }

    private static VBox field(String title, Control input) {
        Label label = label(title, "field-label");
        label.setLabelFor(input);
        input.setAccessibleText(title);
        VBox field = new VBox(6, label, input);
        GridPane.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    private static void showFeedback(ScrollPane body, Label feedback, String text, boolean error) {
        feedback.getStyleClass().remove("feedback-error");
        if (error) {
            feedback.getStyleClass().add("feedback-error");
        }
        feedback.setText(text);
        Platform.runLater(() -> body.setVvalue(body.getVmax()));
    }
}
