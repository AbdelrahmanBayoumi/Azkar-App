package com.bayoumi.controllers.azkar.sebha;

import com.bayoumi.models.azkar.SebhaItem;
import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.storage.SebhaRepository;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.BuilderUI;
import com.jfoenix.controls.JFXButton;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIconView;
import javafx.animation.PauseTransition;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SebhaController implements Initializable {

    private static final ExecutorService SAVE_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "sebha-repository-writer");
        thread.setDaemon(true);
        return thread;
    });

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
    private final PauseTransition saveDebounce = new PauseTransition(Duration.millis(400));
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

        saveDebounce.setOnFinished(event -> persistItemsAsync());
        configureListView();
        items.setAll(SebhaRepository.load(storagePath));
        if (!items.isEmpty()) {
            sebhaListView.getSelectionModel().selectFirst();
        }
        renderSelectedItem();
    }

    public void attachStageCloseHook(Stage stage) {
        stage.setOnCloseRequest(event -> persistItemsSynchronously());
        if (stage.getScene() != null) {
            stage.getScene().addEventFilter(KeyEvent.KEY_PRESSED, this::onSceneKeyPressed);
            stage.getScene().addEventFilter(KeyEvent.KEY_RELEASED, this::onSceneKeyReleased);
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
        if (selected == null || selected.isCompleted()) {
            return;
        }
        selected.increment();
        renderSelectedItem();
        scheduleDebouncedPersist();
    }

    @FXML
    private void onResetCurrentClicked() {
        SebhaItem selected = sebhaListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        selected.reset();
        renderSelectedItem();
        persistItemsSynchronously();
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
        persistItemsSynchronously();
    }

    @FXML
    private void onAddClicked() {
        String zekrText = promptForText(Utility.toUTF(bundle.getString("sebha.enterZekr")), "");
        if (zekrText == null) {
            return;
        }
        int targetCount = promptForTargetCount(33);
        if (targetCount <= 0) {
            return;
        }
        SebhaItem newItem = new SebhaItem(UUID.randomUUID().toString(), zekrText, targetCount, 0);
        items.add(newItem);
        sebhaListView.getSelectionModel().select(newItem);
        persistItemsSynchronously();
    }

    private void onSceneKeyPressed(KeyEvent event) {
        if (shouldHandleShortcut(event)) {
            event.consume();
        }
    }

    private void onSceneKeyReleased(KeyEvent event) {
        if (!shouldHandleShortcut(event)) {
            return;
        }
        event.consume();
        if (event.getCode() == KeyCode.R) {
            onResetCurrentClicked();
        } else {
            onIncrementClicked();
        }
    }

    private boolean shouldHandleShortcut(KeyEvent event) {
        if (isTextInputFocused()) {
            return false;
        }
        KeyCode code = event.getCode();
        if (code == KeyCode.SPACE) {
            return true;
        }
        if (code == KeyCode.UP) {
            return !sebhaListView.isFocused();
        }
        return code == KeyCode.R
                && !event.isControlDown()
                && !event.isAltDown()
                && !event.isMetaDown()
                && !event.isShortcutDown();
    }

    private boolean isTextInputFocused() {
        if (root.getScene() == null) {
            return false;
        }
        Node focusOwner = root.getScene().getFocusOwner();
        return focusOwner instanceof TextInputControl;
    }

    private void editItem(SebhaItem item) {
        String updatedText = promptForText(Utility.toUTF(bundle.getString("sebha.enterZekr")), item.getText());
        if (updatedText == null) {
            return;
        }
        int updatedTarget = promptForTargetCount(item.getTargetCount());
        if (updatedTarget <= 0) {
            return;
        }
        item.setText(updatedText);
        item.setTargetCount(updatedTarget);
        renderSelectedItem();
        persistItemsSynchronously();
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
        persistItemsSynchronously();
    }

    private String promptForText(String prompt, String initialValue) {
        String result = BuilderUI.showEditTextField(prompt, initialValue);
        if (result == null || result.trim().isEmpty()) {
            return null;
        }
        return result.trim();
    }

    private int promptForTargetCount(int initialTarget) {
        String currentInput = String.valueOf(initialTarget);
        while (true) {
            String raw = BuilderUI.showEditTextField(Utility.toUTF(bundle.getString("sebha.enterTarget")), currentInput);
            if (raw == null || raw.trim().isEmpty()) {
                return -1;
            }
            int parsed = Utility.parseIntOrZero(raw.trim());
            if (parsed > 0) {
                return parsed;
            }
            BuilderUI.showOkAlert(Alert.AlertType.WARNING, Utility.toUTF(bundle.getString("sebha.invalidTarget")), bundle);
            currentInput = raw.trim();
        }
    }

    private void scheduleDebouncedPersist() {
        saveDebounce.playFromStart();
    }

    private void persistItemsAsync() {
        List<SebhaItem> snapshot = copyItemsSnapshot();
        Path targetPath = storagePath;
        SAVE_EXECUTOR.execute(() -> writeSnapshotQuietly(targetPath, snapshot));
    }

    private void persistItemsSynchronously() {
        saveDebounce.stop();
        writeSnapshotQuietly(storagePath, copyItemsSnapshot());
    }

    private List<SebhaItem> copyItemsSnapshot() {
        List<SebhaItem> snapshot = new ArrayList<>(items.size());
        for (SebhaItem item : items) {
            snapshot.add(new SebhaItem(item.getId(), item.getText(), item.getTargetCount(), item.getCurrentCount()));
        }
        return snapshot;
    }

    private void writeSnapshotQuietly(Path targetPath, List<SebhaItem> snapshot) {
        try {
            SebhaRepository.save(targetPath, snapshot);
        } catch (IOException ex) {
            Logger.error("Failed to save sebha items", ex, getClass().getName() + ".writeSnapshotQuietly()");
        }
    }

    private final class SebhaListCell extends ListCell<SebhaItem> {
        private final Label nameLabel = new Label();
        private final Label countLabel = new Label();
        private final HBox row;
        private SebhaItem currentItem;

        private SebhaListCell() {
            nameLabel.getStyleClass().addAll("font-text-bold", "_15", "sebha-item-name");
            nameLabel.setWrapText(true);
            nameLabel.setMaxWidth(175);

            countLabel.getStyleClass().addAll("font-text-medium", "_13", "sebha-item-count");

            VBox textBox = new VBox(2, nameLabel, countLabel);
            HBox.setHgrow(textBox, Priority.ALWAYS);

            JFXButton editBtn = createIconButton(FontAwesomeIcon.EDIT, () -> {
                if (currentItem != null) {
                    editItem(currentItem);
                }
            });
            JFXButton deleteBtn = createIconButton(FontAwesomeIcon.TRASH, () -> {
                if (currentItem != null) {
                    deleteItem(currentItem);
                }
            });

            row = new HBox(8, textBox, editBtn, deleteBtn);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(6, 4, 6, 4));
        }

        @Override
        protected void updateItem(SebhaItem item, boolean empty) {
            super.updateItem(item, empty);
            currentItem = item;
            if (empty || item == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            nameLabel.setText(item.getText());
            countLabel.setText(item.getCurrentCount() + " / " + item.getTargetCount());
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
