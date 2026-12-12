package com.bayoumi.services.azkar;

import com.bayoumi.controllers.home.periods.AzkarPeriodsController;
import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.models.settings.AzkarSettings;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.services.EditablePeriodTimerTask;
import com.bayoumi.services.statistics.StatisticsService;
import com.bayoumi.storage.statistics.StatisticsType;
import com.bayoumi.util.gui.notfication.Notification;
import com.bayoumi.util.gui.notfication.NotificationAudio;
import com.bayoumi.util.gui.notfication.NotificationContent;
import com.bayoumi.util.gui.notfication.NotificationDurationCalculator;
import com.bayoumi.util.gui.notfication.NotificationOwnerManager;
import javafx.application.Platform;

public class AzkarService {

    private static EditablePeriodTimerTask absoluteAzkarTask;
    private static int currentZekrIndex = 0;

    public static void stopService() {
        if (AzkarService.absoluteAzkarTask != null) {
            AzkarService.absoluteAzkarTask.stopTask();
        }
    }

    public static void updateTimer() {
        if (AzkarService.absoluteAzkarTask != null) {
            AzkarService.absoluteAzkarTask.updateTimer();
        }
    }

    public static void init(AzkarPeriodsController azkarPeriodsController) {
        Platform.runLater(NotificationOwnerManager::init);
        azkarPeriodsController.setFrequencyLabel();
        absoluteAzkarTask = null;
        absoluteAzkarTask = new EditablePeriodTimerTask(()
                -> {
            if (AbsoluteZekr.absoluteZekrObservableList.isEmpty()) {
                return;
            }

            AbsoluteZekr currentZekr;
            if (currentZekrIndex >= 0 && currentZekrIndex < AbsoluteZekr.absoluteZekrObservableList.size()) {
                currentZekr = AbsoluteZekr.absoluteZekrObservableList.get(currentZekrIndex);
            } else {
                currentZekr = AbsoluteZekr.absoluteZekrObservableList.get(0); // Fallback to the first item
            }
            StatisticsService.getInstance().increment(StatisticsType.AZKAR_NOTIFICATION_SHOWN);

            String zekrText = currentZekr.getText();
            Platform.runLater(() -> {
                AzkarSettings azkarSettings = Settings.getInstance().getAzkarSettings();
                int durationSeconds = NotificationDurationCalculator.resolveDurationSeconds(
                        azkarSettings.isAutoAzkarDuration(),
                        azkarSettings.getAzkarDuration(),
                        zekrText
                );
                Notification.create(new NotificationContent(zekrText, null),
                        durationSeconds,
                        Settings.getInstance().getNotificationSettings().getPosition(),
                        () -> StatisticsService.getInstance().increment(StatisticsType.AZKAR_NOTIFICATION_CLICKED),
                        new NotificationAudio(azkarSettings.getAudioName(), azkarSettings.getVolume()));
            });
            currentZekrIndex = (currentZekrIndex + 1) % AbsoluteZekr.absoluteZekrObservableList.size();
        },
                azkarPeriodsController::getPeriod);
        absoluteAzkarTask.updateTimer();
    }
}
