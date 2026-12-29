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
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIconView;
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
import javafx.scene.control.TextArea;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableCell;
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
    private static final BooleanProperty ioInProgress = new SimpleBooleanProperty(false);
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
        if (!ioInProgress.get()) {
            AbsoluteZekr.fetchData();
        }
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
        newZekr.disableProperty().bind(busy);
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
        newZekr.disableProperty().unbind();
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
        editCol.setCellFactory(col -> createActionCell(FontAwesomeIcon.EDIT, AbsoluteZekr::editWithDialog));
        deleteCol.setCellFactory(col -> createActionCell(FontAwesomeIcon.TRASH, AbsoluteZekr::deleteWithConfirmation));
        azkarTable.setRoot(new RecursiveTreeItem<>(AbsoluteZekr.absoluteZekrObservableList, RecursiveTreeObject::getChildren));
        azkarTable.setShowRoot(false);
    }

    private TreeTableCell<AbsoluteZekr, TableViewButton> createActionCell(
            FontAwesomeIcon icon, java.util.function.Consumer<AbsoluteZekr> action) {
        return new TreeTableCell<AbsoluteZekr, TableViewButton>() {
            private final TableViewButton button = new TableViewButton("", new FontAwesomeIconView(icon));

            {
                button.setOnAction(event -> {
                    TreeItem<AbsoluteZekr> item = getTreeTableRow() != null ? getTreeTableRow().getTreeItem() : null;
                    if (item != null && item.getValue() != null) {
                        action.accept(item.getValue());
                    }
                });
            }

            @Override
            protected void updateItem(TableViewButton ignored, boolean empty) {
                super.updateItem(ignored, empty);
                TreeItem<AbsoluteZekr> item = getTreeTableRow() != null ? getTreeTableRow().getTreeItem() : null;
                setGraphic(empty || item == null || item.getValue() == null ? null : button);
            }
        };
    }

    @FXML
    private void newZekrAddAction() {
        if (ioInProgress.get() || AbsoluteZekr.deleteAllInProgressProperty().get()) {
            return;
        }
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

    private static final int REFRESH_BATCH_SIZE = 200;

    private void runImportTask(File selectedFile, DuplicatePolicy policy) {
        boolean refreshScheduled = false;
        try {
            ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(selectedFile);
            if (parsed.getEntries().isEmpty()) {
                if (parsed.getInvalidRowsCount() > 0) {
                    String preview = formatInvalidRowsPreview(parsed.getInvalidRows());
                    String summary = String.format(
                            Utility.toUTF(bundle.getString("azkarIO.onlyInvalidRows")),
                            parsed.getInvalidRowsCount()
                    );
                    showInvalidRowsAlertLater(Alert.AlertType.WARNING, summary, preview, parsed.getInvalidRows());
                } else {
                    showAlertLater(Alert.AlertType.WARNING, Utility.toUTF(bundle.getString("azkarIO.emptyFile")));
                }
                return;
            }
            ImportSummary summary = AbsoluteAzkarIO.importIntoDatabase(
                    DatabaseManager.getInstance().con,
                    parsed.getEntries(),
                    policy
            );
            List<ZekrRow> reloadedRows = null;
            boolean reloadFailed = false;
            try {
                reloadedRows = new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con).findAll();
            } catch (Exception reloadEx) {
                reloadFailed = true;
                Logger.error(null, reloadEx, getClass().getName() + ".runImportTask.reload()");
            }
            String summaryMessage = String.format(
                    Utility.toUTF(bundle.getString("azkarIO.importSuccess")),
                    summary.getAddedCount(),
                    summary.getSkippedDuplicatesCount()
            );
            if (reloadFailed) {
                summaryMessage = summaryMessage + "\n" + Utility.toUTF(bundle.getString("azkarIO.importRefreshError"));
            }
            Alert.AlertType alertType = reloadFailed ? Alert.AlertType.WARNING : Alert.AlertType.INFORMATION;
            final List<ZekrRow> rowsToApply = reloadedRows;
            final String finalSummaryMessage = summaryMessage;
            if (parsed.getInvalidRowsCount() > 0) {
                String preview = formatInvalidRowsPreview(parsed.getInvalidRows());
                String fullSummary = finalSummaryMessage + "\n" + String.format(
                        Utility.toUTF(bundle.getString("azkarIO.invalidRowsNote")),
                        parsed.getInvalidRowsCount()
                );
                if (rowsToApply != null) {
                    refreshScheduled = true;
                    Platform.runLater(() -> AbsoluteZekr.applyLoadedRowsBatched(
                            rowsToApply,
                            REFRESH_BATCH_SIZE,
                            () -> {
                                ioInProgress.set(false);
                                showAlertWithInvalidDetails(alertType, fullSummary, preview, parsed.getInvalidRows());
                            }
                    ));
                } else {
                    Platform.runLater(() -> showAlertWithInvalidDetails(alertType, fullSummary, preview, parsed.getInvalidRows()));
                }
            } else {
                if (rowsToApply != null) {
                    refreshScheduled = true;
                    Platform.runLater(() -> AbsoluteZekr.applyLoadedRowsBatched(
                            rowsToApply,
                            REFRESH_BATCH_SIZE,
                            () -> {
                                ioInProgress.set(false);
                                BuilderUI.showOkAlert(alertType, finalSummaryMessage, bundle);
                            }
                    ));
                } else {
                    Platform.runLater(() -> BuilderUI.showOkAlert(alertType, finalSummaryMessage, bundle));
                }
            }
        } catch (CharacterCodingException encodingEx) {
            Logger.warn("Invalid UTF-8 encoding in import file: " + selectedFile.getName(), encodingEx);
            showAlertLater(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("azkarIO.encodingError")));
        } catch (Exception ex) {
            Logger.error(null, ex, getClass().getName() + ".runImportTask()");
            showAlertLater(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("azkarIO.importError")));
        } finally {
            if (!refreshScheduled) {
                Platform.runLater(() -> ioInProgress.set(false));
            }
        }
    }

    private static final int MAX_PREVIEW_INVALID_ROWS = 50;

    private String formatInvalidRowsPreview(List<InvalidRow> invalidRows) {
        int limit = Math.min(invalidRows.size(), MAX_PREVIEW_INVALID_ROWS);
        StringBuilder details = new StringBuilder();
        for (int i = 0; i < limit; i++) {
            InvalidRow row = invalidRows.get(i);
            details.append(String.format(
                    Utility.toUTF(bundle.getString("azkarIO.invalidRowItem")),
                    row.getRowNumber(),
                    row.getReason()
            ));
            if (i < limit - 1) {
                details.append("\n");
            }
        }
        if (invalidRows.size() > MAX_PREVIEW_INVALID_ROWS) {
            details.append("\n").append(String.format(
                    Utility.toUTF(bundle.getString("azkarIO.invalidRowsPreviewMore")),
                    invalidRows.size() - MAX_PREVIEW_INVALID_ROWS
            ));
        }
        return details.toString();
    }

    private void showInvalidRowsAlertLater(Alert.AlertType alertType, String message,
                                           String previewText, List<InvalidRow> invalidRows) {
        Platform.runLater(() -> showAlertWithInvalidDetails(alertType, message, previewText, invalidRows));
    }

    private void showAlertWithInvalidDetails(Alert.AlertType alertType, String message,
                                             String previewText, List<InvalidRow> invalidRows) {
        Alert alert = new Alert(alertType);
        alert.setHeaderText(null);
        alert.setContentText(message);
        TextArea detailsArea = new TextArea(previewText);
        detailsArea.setEditable(false);
        detailsArea.setWrapText(true);
        detailsArea.setPrefRowCount(Math.min(10, Math.max(4, Math.min(invalidRows.size(), MAX_PREVIEW_INVALID_ROWS))));
        alert.getDialogPane().setExpandableContent(detailsArea);
        alert.getDialogPane().setExpanded(true);
        alert.getDialogPane().getStylesheets().setAll(Settings.getInstance().getThemeFilesCSS());
        alert.getDialogPane().setNodeOrientation(NodeOrientation.valueOf(Utility.toUTF(bundle.getString("dir"))));
        if (alert.getDialogPane().getScene() != null && alert.getDialogPane().getScene().getWindow() instanceof Stage) {
            HelperMethods.SetIcon((Stage) alert.getDialogPane().getScene().getWindow());
        }

        ButtonType saveReportBtn = new ButtonType(Utility.toUTF(bundle.getString("azkarIO.saveReport")));
        ButtonType okBtn = new ButtonType(Utility.toUTF(bundle.getString("Ok")), ButtonBar.ButtonData.OK_DONE);
        alert.getButtonTypes().setAll(saveReportBtn, okBtn);

        Optional<ButtonType> choice = alert.showAndWait();
        if (choice.isPresent() && choice.get() == saveReportBtn) {
            saveInvalidRowsReport(invalidRows);
        }
    }

    private void saveInvalidRowsReport(List<InvalidRow> invalidRows) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(Utility.toUTF(bundle.getString("azkarIO.saveReportTitle")));
        fileChooser.setInitialFileName("azkar-invalid-rows.txt");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text (*.txt)", "*.txt"));
        File reportFile = fileChooser.showSaveDialog(root.getScene().getWindow());
        if (reportFile == null) {
            return;
        }
        new Thread(() -> {
            try {
                AbsoluteAzkarIO.writeInvalidRowsReport(invalidRows, reportFile);
            } catch (Exception ex) {
                Logger.error(null, ex, getClass().getName() + ".saveInvalidRowsReport()");
                showAlertLater(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("azkarIO.exportError")));
            }
        }).start();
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
