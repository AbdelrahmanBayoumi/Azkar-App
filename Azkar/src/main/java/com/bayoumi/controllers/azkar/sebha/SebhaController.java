package com.bayoumi.controllers.azkar.sebha;

import com.bayoumi.models.azkar.SebhaItem;
import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.storage.SebhaRepository;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.BuilderUI;
import com.bayoumi.util.gui.HelperMethods;
import com.jfoenix.controls.JFXButton;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIconView;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextInputDialog;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.UUID;

public class SebhaController implements Initializable {

    @FXML
    private VBox root;
    @FXML
    private Label titleLabel, counterLabel, targetHintLabel, statusBadgeLabel;
    @FXML
    private Text activeZekrText;
    @FXML
    private ProgressBar progressBar;
    @FXML
    private ListView<SebhaItem> sebhaListView;
    @FXML
    private JFXButton addButton, resetCurrentButton, resetAllButton;

    private final ObservableList<SebhaItem> items = FXCollections.observableArrayList();
    private Path storagePath;
    private ResourceBundle bundle;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        storagePath = SebhaRepository.defaultStoragePath();
        bundle = LanguageBundle.getInstance().getResourceBundle();
        root.setNodeOrientation(NodeOrientation.valueOf(Utility.toUTF(bundle.getString("dir"))));

        titleLabel.setText(Utility.toUTF(bundle.getString("sebha.title")));
        addButton.setText(Utility.toUTF(bundle.getString("sebha.add")));
        resetCurrentButton.setText(Utility.toUTF(bundle.getString("sebha.resetCurrent")));
        resetAllButton.setText(Utility.toUTF(bundle.getString("sebha.resetAll")));

        configureListView();
        items.setAll(SebhaRepository.load(storagePath));
        if (!items.isEmpty()) {
            sebhaListView.getSelectionModel().selectFirst();
        }
        renderSelectedItem();
    }

    public void attachStageCloseHook(Stage stage) {
        stage.setOnCloseRequest(event -> persistItemsQuietly());
        if (stage.getScene() != null) {
            stage.getScene().addEventFilter(KeyEvent.KEY_RELEASED, this::onKeyReleased);
        }
    }

    private void configureListView() {
        sebhaListView.setItems(items);
        sebhaListView.setCellFactory(list -> new SebhaListCell());
        sebhaListView.getSelectionModel().selectedItemProperty().addListener((obs, oldItem, newItem) -> renderSelectedItem());
    }

    private void renderSelectedItem() {
        SebhaItem selected = sebhaListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            activeZekrText.setText("");
            counterLabel.setText("0");
            targetHintLabel.setText("");
            progressBar.setProgress(0);
            statusBadgeLabel.setVisible(false);
            return;
        }
        activeZekrText.setText(selected.getText());
        counterLabel.setText(selected.getCurrentCount() + " / " + selected.getTargetCount());
        targetHintLabel.setText(Utility.toUTF(bundle.getString("sebha.tapToCount")));
        progressBar.setProgress(selected.getProgress());
        boolean completed = selected.isCompleted();
        statusBadgeLabel.setVisible(completed);
        statusBadgeLabel.setText(Utility.toUTF(bundle.getString("sebha.completed")));
        sebhaListView.refresh();
    }

    @FXML
    private void onIncrementClicked() {
        SebhaItem selected = sebhaListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        selected.increment();
        renderSelectedItem();
        persistItemsQuietly();
    }

    @FXML
    private void onResetCurrentClicked() {
        SebhaItem selected = sebhaListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        selected.reset();
        renderSelectedItem();
        persistItemsQuietly();
    }

    @FXML
    private void onResetAllClicked() {
        if (!BuilderUI.showConfirmAlert(true, Utility.toUTF(bundle.getString("sebha.resetAllConfirm")))) {
            return;
        }
        for (SebhaItem item : items) {
            item.reset();
        }
        renderSelectedItem();
        persistItemsQuietly();
    }

    @FXML
    private void onAddClicked() {
        String zekrText = promptForText(
                Utility.toUTF(bundle.getString("sebha.addTitle")),
                Utility.toUTF(bundle.getString("sebha.enterZekr")),
                ""
        );
        if (zekrText == null || zekrText.trim().isEmpty()) {
            return;
        }
        int targetCount = promptForTargetCount(33);
        if (targetCount <= 0) {
            return;
        }
        SebhaItem newItem = new SebhaItem(UUID.randomUUID().toString(), zekrText.trim(), targetCount, 0);
        items.add(newItem);
        sebhaListView.getSelectionModel().select(newItem);
        persistItemsQuietly();
    }

    @FXML
    private void onKeyReleased(KeyEvent event) {
        if (event.getCode() == KeyCode.SPACE || event.getCode() == KeyCode.UP) {
            onIncrementClicked();
        } else if (event.getCode() == KeyCode.R) {
            onResetCurrentClicked();
        }
    }

    private void editItem(SebhaItem item) {
        String updatedText = promptForText(
                Utility.toUTF(bundle.getString("sebha.editTitle")),
                Utility.toUTF(bundle.getString("sebha.enterZekr")),
                item.getText()
        );
        if (updatedText == null || updatedText.trim().isEmpty()) {
            return;
        }
        int updatedTarget = promptForTargetCount(item.getTargetCount());
        if (updatedTarget <= 0) {
            return;
        }
        item.setText(updatedText.trim());
        item.setTargetCount(updatedTarget);
        renderSelectedItem();
        persistItemsQuietly();
    }

    private void deleteItem(SebhaItem item) {
        if (items.size() <= 1) {
            BuilderUI.showOkAlert(Alert.AlertType.WARNING, Utility.toUTF(bundle.getString("sebha.keepOneItem")), bundle);
            return;
        }
        if (!BuilderUI.showConfirmAlert(true, Utility.toUTF(bundle.getString("sebha.deleteConfirm")))) {
            return;
        }
        int removedIndex = items.indexOf(item);
        items.remove(item);
        int nextSelection = Math.min(removedIndex, items.size() - 1);
        sebhaListView.getSelectionModel().select(nextSelection);
        renderSelectedItem();
        persistItemsQuietly();
    }

    private String promptForText(String title, String header, String initialValue) {
        TextInputDialog dialog = new TextInputDialog(initialValue);
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.setContentText("");
        styleDialog(dialog);
        Optional<String> result = dialog.showAndWait();
        return result.orElse(null);
    }

    private int promptForTargetCount(int initialTarget) {
        TextInputDialog dialog = new TextInputDialog(String.valueOf(initialTarget));
        dialog.setTitle(Utility.toUTF(bundle.getString("sebha.targetTitle")));
        dialog.setHeaderText(Utility.toUTF(bundle.getString("sebha.enterTarget")));
        dialog.setContentText("");
        styleDialog(dialog);
        Optional<String> result = dialog.showAndWait();
        if (!result.isPresent()) {
            return -1;
        }
        int parsed = Utility.parseIntOrZero(result.get().trim());
        if (parsed <= 0) {
            BuilderUI.showOkAlert(Alert.AlertType.WARNING, Utility.toUTF(bundle.getString("sebha.invalidTarget")), bundle);
            return -1;
        }
        return parsed;
    }

    private void styleDialog(TextInputDialog dialog) {
        dialog.getDialogPane().getStylesheets().setAll(Settings.getInstance().getThemeFilesCSS());
        dialog.getDialogPane().setNodeOrientation(root.getNodeOrientation());
        if (dialog.getDialogPane().getScene() != null && dialog.getDialogPane().getScene().getWindow() instanceof Stage) {
            HelperMethods.SetIcon((Stage) dialog.getDialogPane().getScene().getWindow());
        }
    }

    private void persistItemsQuietly() {
        try {
            SebhaRepository.save(storagePath, new ArrayList<>(items));
        } catch (IOException ex) {
            Logger.error("Failed to save sebha items", ex, getClass().getName() + ".persistItemsQuietly()");
        }
    }

    private final class SebhaListCell extends ListCell<SebhaItem> {
        @Override
        protected void updateItem(SebhaItem item, boolean empty) {
            super.updateItem(item, empty);
            setStyle("-fx-background-color: transparent;");
            if (empty || item == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            Label nameLabel = new Label(item.getText());
            nameLabel.getStyleClass().addAll("font-text-bold", "_15");
            nameLabel.setStyle("-fx-text-fill: -fx-primary-text;");
            nameLabel.setWrapText(true);
            nameLabel.setMaxWidth(180);

            Label countLabel = new Label(item.getCurrentCount() + " / " + item.getTargetCount());
            countLabel.getStyleClass().addAll("font-text-medium", "_13");
            countLabel.setStyle("-fx-text-fill: -fx-primary-text; -fx-opacity: 0.75;");

            VBox textBox = new VBox(2, nameLabel, countLabel);
            HBox.setHgrow(textBox, Priority.ALWAYS);

            JFXButton editBtn = createIconButton(FontAwesomeIcon.EDIT, () -> editItem(item));
            JFXButton deleteBtn = createIconButton(FontAwesomeIcon.TRASH, () -> deleteItem(item));

            HBox row = new HBox(8, textBox, editBtn, deleteBtn);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(6, 4, 6, 4));
            setGraphic(row);
        }

        private JFXButton createIconButton(FontAwesomeIcon icon, Runnable action) {
            FontAwesomeIconView iconView = new FontAwesomeIconView(icon);
            iconView.setGlyphSize(16);
            JFXButton button = new JFXButton("", iconView);
            button.getStyleClass().add("table-btn");
            button.setFocusTraversable(false);
            button.setOnAction(event -> action.run());
            return button;
        }
    }
}
