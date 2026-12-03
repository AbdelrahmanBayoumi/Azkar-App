package com.bayoumi.util.gui.notfication;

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
        getOrCreateOwner();
    }

    public static Window getOrCreateOwner() {
        if (ownerStage == null || !ownerStage.isShowing()) {
            ownerStage = new Stage(StageStyle.UTILITY);
            ownerStage.setOpacity(0);
            ownerStage.setWidth(1);
            ownerStage.setHeight(1);
            ownerStage.setX(-10000);
            ownerStage.setY(-10000);
            ownerStage.show();
            ownerStage.toBack();
        }
        return ownerStage;
    }

    public static void dispose() {
        if (ownerStage != null) {
            ownerStage.close();
            ownerStage = null;
        }
    }
}
