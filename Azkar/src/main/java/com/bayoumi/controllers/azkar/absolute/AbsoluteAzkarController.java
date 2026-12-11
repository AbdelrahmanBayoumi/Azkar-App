package com.bayoumi.controllers.azkar.absolute;

import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.services.azkar.AbsoluteAzkarIO;
import com.bayoumi.services.azkar.AbsoluteAzkarIO.ImportSummary;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.BuilderUI;
import com.bayoumi.util.gui.button.TableViewButton;
import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXTextField;
import com.jfoenix.controls.JFXTreeTableView;
import com.jfoenix.controls.RecursiveTreeItem;
import com.jfoenix.controls.datamodels.treetable.RecursiveTreeObject;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.Alert;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.cell.TreeItemPropertyValueFactory;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.Collectors;

public class AbsoluteAzkarController implements Initializable {
    private ResourceBundle bundle;
    @FXML
    private VBox root;
    @FXML
    private Label absoluteAzkar;
    @FXML
    private JFXButton returnToDefaultBTN, importBTN, exportBTN, addButton;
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
        exportBTN.disableProperty().bind(Bindings.isEmpty(AbsoluteZekr.absoluteZekrObservableList));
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
    private void importAzkar() {
        FileChooser fileChooser = createAzkarFileChooser(Utility.toUTF(bundle.getString("azkarIO.importTitle")));
        File selectedFile = fileChooser.showOpenDialog(root.getScene().getWindow());
        if (selectedFile == null) {
            return;
        }
        new Thread(() -> runImportTask(selectedFile)).start();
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
        List<String> azkarSnapshot = AbsoluteZekr.absoluteZekrObservableList.stream()
                .map(AbsoluteZekr::getText)
                .collect(Collectors.toList());
        new Thread(() -> runExportTask(azkarSnapshot, resolvedTarget)).start();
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

    private void runImportTask(File selectedFile) {
        try {
            List<String> candidates = AbsoluteAzkarIO.parseImportFile(selectedFile);
            if (candidates.isEmpty()) {
                showAlertLater(Alert.AlertType.WARNING, Utility.toUTF(bundle.getString("azkarIO.emptyFile")));
                return;
            }
            ImportSummary summary = AbsoluteAzkarIO.importIntoDatabase(DatabaseManager.getInstance().con, candidates);
            String message = String.format(
                    Utility.toUTF(bundle.getString("azkarIO.importSuccess")),
                    summary.getAddedCount(),
                    summary.getSkippedDuplicatesCount()
            );
            Platform.runLater(() -> {
                AbsoluteZekr.fetchData();
                BuilderUI.showOkAlert(Alert.AlertType.INFORMATION, message, bundle);
            });
        } catch (IOException | SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".runImportTask()");
            showAlertLater(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("azkarIO.importError")));
        }
    }

    private void runExportTask(List<String> azkarSnapshot, File targetFile) {
        try {
            AbsoluteAzkarIO.exportAzkar(azkarSnapshot, targetFile);
            String message = String.format(Utility.toUTF(bundle.getString("azkarIO.exportSuccess")), azkarSnapshot.size());
            showAlertLater(Alert.AlertType.INFORMATION, message);
        } catch (IOException ex) {
            Logger.error(null, ex, getClass().getName() + ".runExportTask()");
            showAlertLater(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("azkarIO.exportError")));
        }
    }

    private void showAlertLater(Alert.AlertType alertType, String message) {
        Platform.runLater(() -> BuilderUI.showOkAlert(alertType, message, bundle));
    }
}
