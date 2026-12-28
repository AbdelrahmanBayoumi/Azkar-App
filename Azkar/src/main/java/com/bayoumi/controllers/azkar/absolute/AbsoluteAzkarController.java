package com.bayoumi.controllers.azkar.absolute;

import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.PopOverUtil;
import com.bayoumi.util.gui.button.TableViewButton;
import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXTextField;
import com.jfoenix.controls.JFXTreeTableView;
import com.jfoenix.controls.RecursiveTreeItem;
import com.jfoenix.controls.datamodels.treetable.RecursiveTreeObject;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.cell.TreeItemPropertyValueFactory;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.util.ResourceBundle;

public class AbsoluteAzkarController implements Initializable {
    @FXML
    private VBox root;
    @FXML
    private Label absoluteAzkar;
    @FXML
    private JFXButton returnToDefaultBTN, deleteAllBTN, addButton;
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
        AbsoluteZekr.fetchData();
        setupExpandOnHover(returnToDefaultBTN);
        bindControls();
    }

    private void bindControls() {
        BooleanBinding deleteDisabled = Bindings.isEmpty(AbsoluteZekr.absoluteZekrObservableList)
                .or(AbsoluteZekr.deleteAllInProgressProperty());
        deleteAllBTN.disableProperty().bind(deleteDisabled);
        returnToDefaultBTN.disableProperty().bind(AbsoluteZekr.deleteAllInProgressProperty());
        addButton.disableProperty().bind(AbsoluteZekr.deleteAllInProgressProperty());
        azkarTable.disableProperty().bind(AbsoluteZekr.deleteAllInProgressProperty());
        // Unbind from static observables when window closes to avoid retaining closed UI trees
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
}
