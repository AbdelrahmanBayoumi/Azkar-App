package com.bayoumi.models.settings;

import com.bayoumi.storage.preferences.Preferences;
import com.bayoumi.storage.preferences.PreferencesType;
import com.bayoumi.util.Logger;
import javafx.geometry.Pos;
import javafx.util.StringConverter;

import java.util.Objects;
import java.util.Random;

public class NotificationSettings {
    private NotificationPosition notificationPosition;
    private final NotificationColor notificationColor;
    private final Random random;

    protected NotificationSettings() {
        this.notificationPosition = NotificationPosition.BOTTOM_RIGHT;
        this.notificationColor = new NotificationColor();
        this.random = new Random();
        loadSettings();
    }

    public static StringConverter<NotificationPosition> posEnglishConverter() {
        return new StringConverter<NotificationPosition>() {
            @Override
            public String toString(NotificationPosition object) {
                return object == null ? "" : object.getEnglishLabel();
            }

            @Override
            public NotificationPosition fromString(String string) {
                return null;
            }
        };
    }

    public static StringConverter<NotificationPosition> posArabicConverter() {
        return new StringConverter<NotificationPosition>() {
            @Override
            public String toString(NotificationPosition object) {
                return object == null ? "" : object.getArabicLabel();
            }

            @Override
            public NotificationPosition fromString(String string) {
                return null;
            }
        };
    }

    private void loadSettings() {
        try {
            String rawPos = Preferences.getInstance().get(
                    PreferencesType.NOTIFICATION_POS,
                    PreferencesType.NOTIFICATION_POS.getDefaultValue()
            );
            this.notificationPosition = NotificationPosition.fromPreference(rawPos);
        } catch (Exception ex) {
            Logger.error(null, ex, getClass().getName() + ".loadSettings()");
        }
    }

    public Pos getPosition() {
        if (notificationPosition == null) {
            return Pos.BOTTOM_RIGHT;
        }
        return notificationPosition.resolvePosition(random);
    }

    public NotificationPosition getSelectedPosition() {
        return notificationPosition == null ? NotificationPosition.BOTTOM_RIGHT : notificationPosition;
    }

    public void setSelectedPosition(NotificationPosition selectedPosition) {
        if (selectedPosition == null || Objects.equals(this.notificationPosition, selectedPosition)) {
            return;
        }
        this.notificationPosition = selectedPosition;
        Preferences.getInstance().set(PreferencesType.NOTIFICATION_POS, this.notificationPosition.name());
    }

    public String getBorderColor() {
        return this.notificationColor.getBorderColor();
    }

    public void setBorderColor(String borderColor) {
        this.notificationColor.setBorderColor(borderColor);
    }

    public String getBackgroundColor() {
        return this.notificationColor.getBackgroundColor();
    }

    public void setBackgroundColor(String backgroundColor) {
        this.notificationColor.setBackgroundColor(backgroundColor);
    }

    public String getTextColor() {
        return this.notificationColor.getTextColor();
    }

    public void setTextColor(String textColor) {
        this.notificationColor.setTextColor(textColor);
    }

    @Override
    public String toString() {
        return "NotificationSettings{" +
                "notificationPosition=" + notificationPosition +
                ", notificationColor=" + notificationColor +
                '}';
    }
}