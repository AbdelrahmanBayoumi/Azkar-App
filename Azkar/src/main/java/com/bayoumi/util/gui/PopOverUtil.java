package com.bayoumi.util.gui;

import javafx.animation.PauseTransition;
import javafx.event.Event;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.util.Duration;
import org.controlsfx.control.PopOver;

public class PopOverUtil {

    static final double HIDE_DELAY_MILLIS = 250.0;

    public static void setPopOverAndDisable(ButtonBase node, String text) {
        node.setOpacity(0.5);
        node.setCursor(Cursor.DEFAULT);
        node.addEventFilter(MouseEvent.MOUSE_PRESSED, Event::consume);
        PopOverUtil.init(node, text);
    }

    public static void init(Node node, String text) {
        final Label label = new Label(text);
        label.getStyleClass().add("pop-over-label");
        label.setMaxHeight(Double.MAX_VALUE);

        final PopOver popOver = new PopOver(label);
        popOver.setCloseButtonEnabled(true);
        popOver.setDetachable(false);
        popOver.setAutoFix(true);

        final PauseTransition hideDelay = new PauseTransition(Duration.millis(HIDE_DELAY_MILLIS));
        hideDelay.setOnFinished(event -> {
            if (shouldHide(node.isHover(), popOver.getRoot().isHover())) {
                popOver.hide();
            }
        });

        node.setOnMouseEntered(mouseEvent -> {
            hideDelay.stop();
            label.setNodeOrientation(node.getEffectiveNodeOrientation());
            if (!popOver.isShowing()) {
                popOver.show(node);
            }
        });
        node.setOnMouseExited(mouseEvent -> hideDelay.playFromStart());

        popOver.getRoot().setOnMouseEntered(mouseEvent -> hideDelay.stop());
        popOver.getRoot().setOnMouseExited(mouseEvent -> hideDelay.playFromStart());
    }

    static boolean shouldHide(boolean triggerHovered, boolean popOverHovered) {
        return !triggerHovered && !popOverHovered;
    }
}
