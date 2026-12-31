package com.bayoumi.controllers.azkar.absolute;

import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.services.azkar.AbsoluteAzkarService;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.concurrent.AppExecutors;
import com.bayoumi.util.gui.BuilderUI;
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
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.Alert;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TreeTableCell;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.cell.TreeItemPropertyValueFactory;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

public class AbsoluteAzkarController implements Initializable {

    @FunctionalInterface
    private interface SqlMutation {
        void run() throws SQLException;
    }

    private final AbsoluteAzkarService azkarService = AbsoluteAzkarService.getInstance();
    private final ObservableList<AbsoluteZekrRow> rows = FXCollections.observableArrayList();
    private final BooleanProperty mutationInProgress = new SimpleBooleanProperty(false);

    @FXML
    private VBox root;
    @FXML
    private Label absoluteAzkar;
    @FXML
    private JFXButton returnToDefaultBTN, deleteAllBTN, addButton;
    @FXML
    private JFXTextField newZekr;
    @FXML
    private JFXTreeTableView<AbsoluteZekrRow> azkarTable;
    @FXML
    private TreeTableColumn<AbsoluteZekrRow, String> zekrCol;
    @FXML
    private TreeTableColumn<AbsoluteZekrRow, Void> editCol;
    @FXML
    private TreeTableColumn<AbsoluteZekrRow, Void> deleteCol;

    public void updateBundle(ResourceBundle bundle) {
        returnToDefaultBTN.setText(Utility.toUTF(bundle.getString("retrieveDefaultAzkar")));
        deleteAllBTN.setText(Utility.toUTF(bundle.getString("deleteAllAzkar")));
        PopOverUtil.init(deleteAllBTN, Utility.toUTF(bundle.getString("deleteAllAzkar")));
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
        refreshFromService();
        setupExpandOnHover(returnToDefaultBTN);
        bindControls();
    }

    private void bindControls() {
        BooleanBinding deleteDisabled = Bindings.isEmpty(rows).or(mutationInProgress);
        deleteAllBTN.disableProperty().bind(deleteDisabled);
        returnToDefaultBTN.disableProperty().bind(mutationInProgress);
        addButton.disableProperty().bind(mutationInProgress);
        azkarTable.disableProperty().bind(mutationInProgress);
        root.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                return;
            }
            newScene.windowProperty().addListener((wObs, oldWindow, newWindow) -> {
                if (newWindow != null) {
                    newWindow.setOnHidden(e -> unbindControls(deleteDisabled));
                }
            });
        });
    }

    private void unbindControls(BooleanBinding deleteDisabled) {
        deleteAllBTN.disableProperty().unbind();
        deleteDisabled.dispose();
        returnToDefaultBTN.disableProperty().unbind();
        addButton.disableProperty().unbind();
        azkarTable.disableProperty().unbind();
    }

    private void setupExpandOnHover(JFXButton button) {
        button.setOnMouseEntered(event -> button.setContentDisplay(ContentDisplay.LEFT));
        button.setOnMouseExited(event -> button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY));
    }

    private void tableConfiguration() {
        zekrCol.setCellValueFactory(new TreeItemPropertyValueFactory<>("text"));
        editCol.setCellFactory(col -> createActionCell(FontAwesomeIcon.EDIT, this::editRow));
        deleteCol.setCellFactory(col -> createActionCell(FontAwesomeIcon.TRASH, this::deleteRow));
        azkarTable.setRoot(new RecursiveTreeItem<>(rows, RecursiveTreeObject::getChildren));
        azkarTable.setShowRoot(false);
    }

    private TreeTableCell<AbsoluteZekrRow, Void> createActionCell(
            FontAwesomeIcon icon,
            java.util.function.Consumer<AbsoluteZekrRow> action) {
        return new TreeTableCell<AbsoluteZekrRow, Void>() {
            private final TableViewButton button = new TableViewButton("", new FontAwesomeIconView(icon));

            {
                button.setOnAction(event -> {
                    AbsoluteZekrRow row = getTreeTableRow() != null ? getTreeTableRow().getItem() : null;
                    if (row != null) {
                        action.accept(row);
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || getTreeTableRow() == null || getTreeTableRow().getItem() == null ? null : button);
            }
        };
    }

    private void refreshFromService() {
        try {
            applySnapshot(azkarService.reload());
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".refreshFromService()");
        }
    }

    private void applySnapshot(List<AbsoluteZekr> snapshot) {
        final List<AbsoluteZekrRow> updated = new ArrayList<>(snapshot.size());
        for (AbsoluteZekr zekr : snapshot) {
            updated.add(new AbsoluteZekrRow(zekr));
        }
        rows.setAll(updated);
    }

    private void editRow(AbsoluteZekrRow row) {
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        final String newValue = BuilderUI.showEditTextField(Utility.toUTF(bundle.getString("zekr")), row.getText());
        if (newValue.isEmpty()) {
            return;
        }
        try {
            azkarService.update(row.getId(), newValue);
            refreshFromService();
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".editRow(id: " + row.getId() + ")");
            showErrorAlert("azkarSaveError");
        }
    }

    private void deleteRow(AbsoluteZekrRow row) {
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        final String prompt = Utility.toUTF(bundle.getString("delete")) + " " +
                Utility.toUTF(bundle.getString("zekr")) + " " + Utility.toUTF(bundle.getString("questionMark"));
        if (!BuilderUI.showConfirmAlert(true, prompt)) {
            return;
        }
        try {
            azkarService.delete(row.getId());
            refreshFromService();
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".deleteRow(id: " + row.getId() + ")");
            showErrorAlert("deleteAllAzkarError");
        }
    }

    private void showErrorAlert(String messageKey) {
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        BuilderUI.showOkAlert(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString(messageKey)), bundle);
    }

    private void runConfirmedMutation(String confirmKey, String errorKey, SqlMutation mutation, String logContext) {
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        if (mutationInProgress.get() || !BuilderUI.showConfirmAlert(true, Utility.toUTF(bundle.getString(confirmKey)))) {
            return;
        }
        mutationInProgress.set(true);
        final boolean submitted = AppExecutors.submitIo(() -> {
            try {
                mutation.run();
                final List<AbsoluteZekr> updated = azkarService.reload();
                Platform.runLater(() -> applySnapshot(updated));
            } catch (Exception ex) {
                Logger.error(null, ex, logContext);
                Platform.runLater(() -> BuilderUI.showOkAlert(
                        Alert.AlertType.ERROR,
                        Utility.toUTF(bundle.getString(errorKey)),
                        LanguageBundle.getInstance().getResourceBundle()
                ));
            } finally {
                Platform.runLater(() -> mutationInProgress.set(false));
            }
        });
        if (!submitted) {
            mutationInProgress.set(false);
        }
    }

    @FXML
    private void newZekrAddAction() {
        final String trimmed = newZekr.getText().trim();
        if (trimmed.isEmpty()) {
            return;
        }
        try {
            azkarService.add(trimmed);
            refreshFromService();
            newZekr.setText("");
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".newZekrAddAction()");
            showErrorAlert("azkarSaveError");
        }
    }

    @FXML
    private void returnToDefault() {
        runConfirmedMutation(
                "retrieveDefaultAzkarWarning",
                "retrieveDefaultAzkarError",
                azkarService::restoreDefaults,
                getClass().getName() + ".returnToDefault()"
        );
    }

    @FXML
    private void deleteAll() {
        runConfirmedMutation(
                "deleteAllAzkarWarning",
                "deleteAllAzkarError",
                azkarService::deleteAll,
                getClass().getName() + ".deleteAll()"
        );
    }
}
