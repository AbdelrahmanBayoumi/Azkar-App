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
    private static final String POPOVER_KEY = PopOverUtil.class.getName() + ".popOver";
    private static final String HIDE_DELAY_KEY = PopOverUtil.class.getName() + ".hideDelay";

    public static void setPopOverAndDisable(ButtonBase node, String text) {
        node.setOpacity(0.5);
        node.setCursor(Cursor.DEFAULT);
        node.addEventFilter(MouseEvent.MOUSE_PRESSED, Event::consume);
        PopOverUtil.init(node, text);
    }

    public static void init(Node node, String text) {
        cleanupExisting(node);

        final Label label = new Label(text);
        label.getStyleClass().add("pop-over-label");
        label.setMaxHeight(Double.MAX_VALUE);

        final PopOver popOver = new PopOver(label);
        popOver.setCloseButtonEnabled(true);
        popOver.setDetachable(false);
        popOver.setAutoFix(true);
        popOver.setAnimated(false);

        final PauseTransition hideDelay = new PauseTransition(Duration.millis(HIDE_DELAY_MILLIS));
        hideDelay.setOnFinished(event -> {
            if (shouldHide(node.isHover(), popOver.getRoot().isHover())) {
                popOver.hide();
            }
        });

        node.getProperties().put(POPOVER_KEY, popOver);
        node.getProperties().put(HIDE_DELAY_KEY, hideDelay);

        node.setOnMouseEntered(mouseEvent -> {
            hideDelay.stop();
            label.setNodeOrientation(node.getEffectiveNodeOrientation());
            if (!popOver.isShowing() && node.getScene() != null && node.getScene().getWindow() != null) {
                popOver.show(node);
            }
        });
        node.setOnMouseExited(mouseEvent -> hideDelay.playFromStart());

        popOver.getRoot().setOnMouseEntered(mouseEvent -> hideDelay.stop());
        popOver.getRoot().setOnMouseExited(mouseEvent -> hideDelay.playFromStart());
    }

    private static void cleanupExisting(Node node) {
        final Object oldDelay = node.getProperties().remove(HIDE_DELAY_KEY);
        if (oldDelay instanceof PauseTransition) {
            ((PauseTransition) oldDelay).stop();
        }
        final Object oldPopOver = node.getProperties().remove(POPOVER_KEY);
        if (oldPopOver instanceof PopOver) {
            ((PopOver) oldPopOver).hide();
        }
    }

    static boolean shouldHide(boolean triggerHovered, boolean popOverHovered) {
        return !triggerHovered && !popOverHovered;
    }
}
