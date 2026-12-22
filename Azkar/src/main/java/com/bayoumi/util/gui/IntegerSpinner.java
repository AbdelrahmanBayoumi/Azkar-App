package com.bayoumi.util.gui;

import javafx.scene.control.Spinner;
import javafx.scene.control.TextFormatter;
import javafx.util.StringConverter;

import java.util.function.UnaryOperator;

public class IntegerSpinner {

    public static <T> void init(Spinner<T> spinner) {
        UnaryOperator<TextFormatter.Change> filter = change -> {
            if (change.isContentChange()) {
                if (!isAllowedSpinnerText(change.getControlNewText())) {
                    return null;
                }
            }
            return change;
        };
        TextFormatter<Integer> integerFormatter = new TextFormatter<>(
                createSafeConverter(), 1, filter);
        spinner.getEditor().setTextFormatter(integerFormatter);
    }

    static boolean isAllowedSpinnerText(String newText) {
        if (newText == null || newText.isEmpty()) {
            return true;
        }
        for (int i = 0; i < newText.length(); i++) {
            if (!Character.isDigit(newText.charAt(i))) {
                return false;
            }
        }
        try {
            Integer.parseInt(newText);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static StringConverter<Integer> createSafeConverter() {
        return new StringConverter<Integer>() {
            @Override
            public String toString(Integer value) {
                return value == null ? "0" : value.toString();
            }

            @Override
            public Integer fromString(String text) {
                if (text == null || text.trim().isEmpty()) {
                    return 0;
                }
                try {
                    return Integer.parseInt(text.trim());
                } catch (NumberFormatException e) {
                    return 0;
                }
            }
        };
    }
}
