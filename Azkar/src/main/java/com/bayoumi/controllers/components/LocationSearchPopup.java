package com.bayoumi.controllers.components;

import com.bayoumi.models.location.OnlineLocationResult;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Consumer;

class LocationSearchPopup {
    private static final double MIN_POPUP_WIDTH = 320.0;
    private static final double MAX_LIST_HEIGHT = 195.0;
    private static final double ESTIMATED_ROW_HEIGHT = 48.0;
    private static final double LIST_VERTICAL_PADDING = 4.0;
    private static final double ANCHOR_VERTICAL_GAP = 2.0;

    private final Popup popup = new Popup();
    private final ListView<OnlineLocationResult> listView = new ListView<>();
    private final VBox container = new VBox(listView);
    private final Consumer<OnlineLocationResult> onSelect;

    LocationSearchPopup(Consumer<OnlineLocationResult> onSelect) {
        this.onSelect = onSelect;
        configurePopup();
        configureListView();
    }

    private void configurePopup() {
        popup.setAutoHide(true);
        popup.setAutoFix(true);
        popup.setHideOnEscape(true);
        container.getStyleClass().add("location-search-popup");
        popup.getContent().add(container);
    }

    private void configureListView() {
        listView.getStyleClass().add("location-search-list");
        listView.setCellFactory(lv -> createResultCell());
        listView.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                OnlineLocationResult selected = listView.getSelectionModel().getSelectedItem();
                if (selected != null) {
                    onSelect.accept(selected);
                }
            } else if (event.getCode() == KeyCode.ESCAPE) {
                hide();
            }
        });
    }

    private ListCell<OnlineLocationResult> createResultCell() {
        return new ListCell<OnlineLocationResult>() {
            private final Label titleLabel = new Label();
            private final Label coordsLabel = new Label();
            private final VBox content = new VBox(2, titleLabel, coordsLabel);

            {
                content.setAlignment(Pos.CENTER_LEFT);
                content.maxWidthProperty().bind(listView.widthProperty().subtract(28));
                titleLabel.getStyleClass().addAll("font-text-bold", "_14");
                titleLabel.setWrapText(true);
                titleLabel.maxWidthProperty().bind(content.maxWidthProperty());
                coordsLabel.getStyleClass().addAll("font-text-medium", "_11", "location-search-sub");
                coordsLabel.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
                setOnMouseClicked(event -> {
                    if (event.getButton() == MouseButton.PRIMARY && !isEmpty() && getItem() != null) {
                        onSelect.accept(getItem());
                    }
                });
            }

            @Override
            protected void updateItem(OnlineLocationResult item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    titleLabel.setText(item.getDisplayName());
                    coordsLabel.setText(item.getCoordinatesLabel());
                    setGraphic(content);
                    setText(null);
                }
            }
        };
    }

    void show(Control anchor, List<OnlineLocationResult> results, NodeOrientation orientation) {
        if (anchor.getScene() == null || anchor.getScene().getWindow() == null) {
            return;
        }
        Window ownerWindow = anchor.getScene().getWindow();
        if (!ownerWindow.isShowing()) {
            return;
        }
        syncThemeAndOrientation(anchor, orientation);
        updateDimensions(anchor.getWidth(), results.size());
        listView.getItems().setAll(results);
        listView.getSelectionModel().clearSelection();

        Bounds screenBounds = anchor.localToScreen(anchor.getBoundsInLocal());
        if (screenBounds == null) {
            return;
        }
        popup.show(ownerWindow, screenBounds.getMinX(), screenBounds.getMaxY() + ANCHOR_VERTICAL_GAP);
    }

    private void syncThemeAndOrientation(Control anchor, NodeOrientation orientation) {
        container.setNodeOrientation(orientation);
        popup.getScene().getStylesheets().setAll(anchor.getScene().getStylesheets());
    }

    private void updateDimensions(double anchorWidth, int itemCount) {
        double width = Math.max(anchorWidth, MIN_POPUP_WIDTH);
        double height = Math.min(MAX_LIST_HEIGHT, itemCount * ESTIMATED_ROW_HEIGHT + LIST_VERTICAL_PADDING);
        listView.setMinWidth(width);
        listView.setPrefWidth(width);
        listView.setMaxWidth(width);
        listView.setMinHeight(height);
        listView.setPrefHeight(height);
        listView.setMaxHeight(height);
    }

    void focusFirstItem() {
        if (!popup.isShowing() || listView.getItems().isEmpty()) {
            return;
        }
        listView.requestFocus();
        listView.getSelectionModel().selectFirst();
    }

    boolean isShowing() {
        return popup.isShowing();
    }

    void hide() {
        if (popup.isShowing()) {
            popup.hide();
        }
    }
}
