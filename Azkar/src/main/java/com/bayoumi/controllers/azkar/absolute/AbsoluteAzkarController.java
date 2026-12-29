package com.bayoumi.controllers.azkar.absolute;

import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.services.azkar.AbsoluteAzkarIO;
import com.bayoumi.services.azkar.AbsoluteAzkarIO.DuplicatePolicy;
import com.bayoumi.services.azkar.AbsoluteAzkarIO.ImportSummary;
import com.bayoumi.services.azkar.AbsoluteAzkarIO.InvalidRow;
import com.bayoumi.services.azkar.AbsoluteAzkarIO.ParseResult;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.storage.repository.AbsoluteZekrRepository;
import com.bayoumi.storage.repository.AbsoluteZekrRepository.ZekrRow;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.BuilderUI;
import com.bayoumi.util.gui.HelperMethods;
import com.bayoumi.util.gui.PopOverUtil;
import com.bayoumi.util.gui.button.TableViewButton;
import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXTextField;
import com.jfoenix.controls.JFXTreeTableView;
import com.jfoenix.controls.RecursiveTreeItem;
import com.jfoenix.controls.datamodels.treetable.RecursiveTreeObject;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.cell.TreeItemPropertyValueFactory;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.net.URL;
import java.nio.charset.CharacterCodingException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.ResourceBundle;

public class AbsoluteAzkarController implements Initializable {
    private final BooleanProperty ioInProgress = new SimpleBooleanProperty(false);
    private ResourceBundle bundle;
    @FXML
    private VBox root;
    @FXML
    private Label absoluteAzkar;
    @FXML
    private JFXButton returnToDefaultBTN, deleteAllBTN, importBTN, exportBTN, addButton;
    @FXML
    private JFXTextField newZekr;
    @FXML
    private JFXTreeTableView<AbsoluteZekr> azkarTable;
    @FXML
    private TreeTableColumn<AbsoluteZekr, String> zekrCol;
    @FXML
    private TreeTableColumn<AbsoluteZekr, TableViewButton> editCol;
    @FXML
    private TreeTableColumn<AbsoluteZekr, TableViewButton> deleteCol;

    public void updateBundle(ResourceBundle bundle) {
        this.bundle = bundle;
        returnToDefaultBTN.setText(Utility.toUTF(bundle.getString("retrieveDefaultAzkar")));
        deleteAllBTN.setText(Utility.toUTF(bundle.getString("deleteAllAzkar")));
        PopOverUtil.init(deleteAllBTN, Utility.toUTF(bundle.getString("deleteAllAzkar")));
        importBTN.setText(Utility.toUTF(bundle.getString("azkarIO.import")));
        exportBTN.setText(Utility.toUTF(bundle.getString("azkarIO.export")));
        addButton.setText(Utility.toUTF(bundle.getString("add")));
        absoluteAzkar.setText(Utility.toUTF(bundle.getString("absoluteAzkar")));
        newZekr.setPromptText(Utility.toUTF(bundle.getString("zekr")));
        zekrCol.setText(Utility.toUTF(bundle.getString("zekr")));
        editCol.setText(Utility.toUTF(bundle.getString("edit")));
        deleteCol.setText(Utility.toUTF(bundle.getString("delete")));
        root.setNodeOrientation(NodeOrientation.valueOf(Utility.toUTF(bundle.getString("dir"))));
    }


    @Override
    public void initialize(URL location, ResourceBundle resources) {
        updateBundle(LanguageBundle.getInstance().getResourceBundle());
        tableConfiguration();
        AbsoluteZekr.fetchData();
        setupExpandOnHover(returnToDefaultBTN);
        setupExpandOnHover(importBTN);
        setupExpandOnHover(exportBTN);
        bindControls();
    }

    private void bindControls() {
        BooleanBinding busy = AbsoluteZekr.deleteAllInProgressProperty().or(ioInProgress);
        BooleanBinding emptyOrBusy = Bindings.isEmpty(AbsoluteZekr.absoluteZekrObservableList).or(busy);
        deleteAllBTN.disableProperty().bind(emptyOrBusy);
        exportBTN.disableProperty().bind(emptyOrBusy);
        importBTN.disableProperty().bind(busy);
        returnToDefaultBTN.disableProperty().bind(busy);
        addButton.disableProperty().bind(busy);
        azkarTable.disableProperty().bind(busy);
        // Unbind from static observables when window closes to avoid retaining closed UI trees
        root.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                return;
            }
            newScene.windowProperty().addListener((wObs, oldWindow, newWindow) -> {
                if (newWindow != null) {
                    newWindow.setOnHidden(e -> unbindControls(busy, emptyOrBusy));
                }
            });
        });
    }

    private void unbindControls(BooleanBinding busy, BooleanBinding emptyOrBusy) {
        deleteAllBTN.disableProperty().unbind();
        exportBTN.disableProperty().unbind();
        importBTN.disableProperty().unbind();
        returnToDefaultBTN.disableProperty().unbind();
        addButton.disableProperty().unbind();
        azkarTable.disableProperty().unbind();
        emptyOrBusy.dispose();
        busy.dispose();
    }

    private void setupExpandOnHover(JFXButton button) {
        button.setOnMouseEntered(event -> button.setContentDisplay(ContentDisplay.LEFT));
        button.setOnMouseExited(event -> button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY));
    }

    private void tableConfiguration() {
        zekrCol.setCellValueFactory(new TreeItemPropertyValueFactory<>("text"));
        editCol.setCellValueFactory(new TreeItemPropertyValueFactory<>("edit"));
        deleteCol.setCellValueFactory(new TreeItemPropertyValueFactory<>("delete"));
        azkarTable.setRoot(new RecursiveTreeItem<>(AbsoluteZekr.absoluteZekrObservableList, RecursiveTreeObject::getChildren));
        azkarTable.setShowRoot(false);
    }

    @FXML
    private void newZekrAddAction() {
        if (!newZekr.getText().trim().isEmpty()) {
            AbsoluteZekr zekr = new AbsoluteZekr(0, newZekr.getText().trim());
            zekr.insert();
            AbsoluteZekr.fetchData();
            newZekr.setText("");
        }
    }


    @FXML
    private void returnToDefault() {
        AbsoluteZekr.returnDefault();
    }

    @FXML
    private void deleteAll() {
        AbsoluteZekr.deleteAll();
    }

    @FXML
    private void importAzkar() {
        FileChooser fileChooser = createAzkarFileChooser(Utility.toUTF(bundle.getString("azkarIO.importTitle")));
        File selectedFile = fileChooser.showOpenDialog(root.getScene().getWindow());
        if (selectedFile == null) {
            return;
        }
        DuplicatePolicy policy = promptDuplicatePolicy();
        if (policy == null) {
            return;
        }
        ioInProgress.set(true);
        new Thread(() -> runImportTask(selectedFile, policy)).start();
    }

    @FXML
    private void exportAzkar() {
        FileChooser fileChooser = createAzkarFileChooser(Utility.toUTF(bundle.getString("azkarIO.exportTitle")));
        fileChooser.setInitialFileName("azkar.csv");
        File targetFile = fileChooser.showSaveDialog(root.getScene().getWindow());
        if (targetFile == null) {
            return;
        }
        File resolvedTarget = ensureExportExtension(targetFile, fileChooser.getSelectedExtensionFilter());
        if (!resolvedTarget.equals(targetFile) && resolvedTarget.exists()) {
            String overwritePrompt = String.format(
                    Utility.toUTF(bundle.getString("azkarIO.overwriteConfirm")),
                    resolvedTarget.getName()
            );
            if (!BuilderUI.showConfirmAlert(true, overwritePrompt)) {
                return;
            }
        }
        ioInProgress.set(true);
        new Thread(() -> runExportTask(resolvedTarget)).start();
    }

    private DuplicatePolicy promptDuplicatePolicy() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(Utility.toUTF(bundle.getString("azkarIO.duplicateModeTitle")));
        alert.setHeaderText(null);
        alert.setContentText(Utility.toUTF(bundle.getString("azkarIO.duplicateModePrompt")));
        alert.getDialogPane().getStylesheets().setAll(Settings.getInstance().getThemeFilesCSS());
        alert.getDialogPane().setNodeOrientation(NodeOrientation.valueOf(Utility.toUTF(bundle.getString("dir"))));
        if (alert.getDialogPane().getScene() != null && alert.getDialogPane().getScene().getWindow() instanceof Stage) {
            HelperMethods.SetIcon((Stage) alert.getDialogPane().getScene().getWindow());
        }

        ButtonType skipBtn = new ButtonType(Utility.toUTF(bundle.getString("azkarIO.modeSkip")));
        ButtonType replaceBtn = new ButtonType(Utility.toUTF(bundle.getString("azkarIO.modeReplace")));
        ButtonType importAllBtn = new ButtonType(Utility.toUTF(bundle.getString("azkarIO.modeImportAsNew")));
        ButtonType cancelBtn = new ButtonType(Utility.toUTF(bundle.getString("azkarIO.modeCancel")), ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(skipBtn, replaceBtn, importAllBtn, cancelBtn);

        Optional<ButtonType> result = alert.showAndWait();
        if (!result.isPresent() || result.get() == cancelBtn) {
            return null;
        }
        if (result.get() == replaceBtn) {
            return DuplicatePolicy.REPLACE;
        }
        if (result.get() == importAllBtn) {
            return DuplicatePolicy.IMPORT_AS_NEW;
        }
        return DuplicatePolicy.SKIP;
    }

    private File ensureExportExtension(File file, FileChooser.ExtensionFilter selectedFilter) {
        String lowerName = file.getName().toLowerCase(Locale.ROOT);
        if (lowerName.endsWith(".csv") || lowerName.endsWith(".txt")) {
            return file;
        }
        String extension = selectedFilter != null && selectedFilter.getExtensions().contains("*.txt")
                ? ".txt"
                : ".csv";
        return new File(file.getParentFile(), file.getName() + extension);
    }

    private FileChooser createAzkarFileChooser(String title) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(title);
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv"),
                new FileChooser.ExtensionFilter("Text (*.txt)", "*.txt")
        );
        return fileChooser;
    }

    private void runImportTask(File selectedFile, DuplicatePolicy policy) {
        try {
            ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(selectedFile);
            if (parsed.getEntries().isEmpty()) {
                String message = parsed.getInvalidRowsCount() > 0
                        ? Utility.toUTF(bundle.getString("azkarIO.onlyInvalidRows")) + "\n" + formatInvalidRows(parsed.getInvalidRows())
                        : Utility.toUTF(bundle.getString("azkarIO.emptyFile"));
                showAlertLater(Alert.AlertType.WARNING, message);
                return;
            }
            ImportSummary summary = AbsoluteAzkarIO.importIntoDatabase(
                    DatabaseManager.getInstance().con,
                    parsed.getEntries(),
                    policy
            );
            List<ZekrRow> reloadedRows;
            try {
                reloadedRows = new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con).findAll();
            } catch (Exception reloadEx) {
                Logger.error(null, reloadEx, getClass().getName() + ".runImportTask.reload()");
                showAlertLater(Alert.AlertType.WARNING, Utility.toUTF(bundle.getString("azkarIO.importRefreshError")));
                return;
            }
            StringBuilder message = new StringBuilder(String.format(
                    Utility.toUTF(bundle.getString("azkarIO.importSuccess")),
                    summary.getAddedCount(),
                    summary.getSkippedDuplicatesCount()
            ));
            if (parsed.getInvalidRowsCount() > 0) {
                message.append("\n").append(String.format(
                        Utility.toUTF(bundle.getString("azkarIO.invalidRowsNote")),
                        parsed.getInvalidRowsCount()
                )).append("\n").append(formatInvalidRows(parsed.getInvalidRows()));
            }
            String finalMessage = message.toString();
            Platform.runLater(() -> {
                AbsoluteZekr.applyLoadedRows(reloadedRows);
                BuilderUI.showOkAlert(Alert.AlertType.INFORMATION, finalMessage, bundle);
            });
        } catch (CharacterCodingException encodingEx) {
            Logger.warn("Invalid UTF-8 encoding in import file: " + selectedFile.getName(), encodingEx);
            showAlertLater(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("azkarIO.encodingError")));
        } catch (Exception ex) {
            Logger.error(null, ex, getClass().getName() + ".runImportTask()");
            showAlertLater(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("azkarIO.importError")));
        } finally {
            Platform.runLater(() -> ioInProgress.set(false));
        }
    }

    private String formatInvalidRows(List<InvalidRow> invalidRows) {
        int maxShown = 15;
        StringBuilder details = new StringBuilder();
        int limit = Math.min(invalidRows.size(), maxShown);
        for (int i = 0; i < limit; i++) {
            InvalidRow row = invalidRows.get(i);
            details.append("- ")
                    .append(String.format(Utility.toUTF(bundle.getString("azkarIO.invalidRowItem")), row.getRowNumber(), row.getReason()));
            if (i < limit - 1) {
                details.append("\n");
            }
        }
        if (invalidRows.size() > maxShown) {
            details.append("\n").append(String.format(
                    Utility.toUTF(bundle.getString("azkarIO.invalidRowsMore")),
                    invalidRows.size() - maxShown
            ));
        }
        return details.toString();
    }

    private void runExportTask(File targetFile) {
        try {
            List<String> dbSnapshot = new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con).findAllTexts();
            int exportedCount = AbsoluteAzkarIO.exportAzkar(dbSnapshot, targetFile);
            String message = String.format(Utility.toUTF(bundle.getString("azkarIO.exportSuccess")), exportedCount);
            showAlertLater(Alert.AlertType.INFORMATION, message);
        } catch (Exception ex) {
            Logger.error(null, ex, getClass().getName() + ".runExportTask()");
            showAlertLater(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("azkarIO.exportError")));
        } finally {
            Platform.runLater(() -> ioInProgress.set(false));
        }
    }

    private void showAlertLater(Alert.AlertType alertType, String message) {
        Platform.runLater(() -> BuilderUI.showOkAlert(alertType, message, bundle));
    }
}
