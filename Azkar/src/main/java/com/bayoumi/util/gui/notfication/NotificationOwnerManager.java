package com.bayoumi.util.gui.notfication;

import javafx.application.Platform;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/**
 * Manages a single hidden utility Stage used as a stable owner window
 * for JavaFX Popup notifications when no main application window is visible.
 */
public final class NotificationOwnerManager {

    private static Stage ownerStage;

    private NotificationOwnerManager() {
    }

    public static void init() {
        if (Platform.isFxApplicationThread()) {
            getOrCreateOwner();
        } else {
            Platform.runLater(NotificationOwnerManager::getOrCreateOwner);
        }
    }

    public static Window getOrCreateOwner() {
        if (!Platform.isFxApplicationThread()) {
            throw new IllegalStateException("NotificationOwnerManager.getOrCreateOwner must be called on the JavaFX Application Thread");
        }
        if (ownerStage == null || !ownerStage.isShowing()) {
            ownerStage = new Stage(StageStyle.UTILITY);
            ownerStage.setOpacity(0);
            ownerStage.setWidth(1);
            ownerStage.setHeight(1);
            ownerStage.setX(-10000);
            ownerStage.setY(-10000);
            try {
                ownerStage.show();
                ownerStage.toBack();
            } catch (RuntimeException e) {
                ownerStage = null;
                throw e;
            }
        }
        return ownerStage;
    }

    static void resetOwner() {
        final Stage stage = ownerStage;
        ownerStage = null;
        if (stage != null && Platform.isFxApplicationThread()) {
            try {
                stage.hide();
            } catch (Exception ignored) {
            }
        }
    }
}
