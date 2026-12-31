package com.bayoumi.services.azkar;

import com.bayoumi.controllers.home.periods.AzkarPeriodsController;
import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.services.EditablePeriodTimerTask;
import com.bayoumi.services.statistics.StatisticsService;
import com.bayoumi.storage.statistics.StatisticsType;
import com.bayoumi.util.gui.notification.Notification;
import com.bayoumi.util.gui.notification.NotificationAudio;
import com.bayoumi.util.gui.notification.NotificationContent;
import com.bayoumi.util.gui.notification.NotificationOwnerManager;
import javafx.application.Platform;

import java.util.Optional;

public class AzkarService {

    private static EditablePeriodTimerTask absoluteAzkarTask;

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
        absoluteAzkarTask = new EditablePeriodTimerTask(() -> {
            final Optional<AbsoluteZekr> next = AbsoluteAzkarService.getInstance().nextZekr();
            if (!next.isPresent()) {
                return;
            }
            StatisticsService.getInstance().increment(StatisticsType.AZKAR_NOTIFICATION_SHOWN);
            final String zekrText = next.get().getText();
            Platform.runLater(() -> Notification.create(
                    new NotificationContent(zekrText, null),
                    Settings.getInstance().getAzkarSettings().getAzkarDuration(),
                    Settings.getInstance().getNotificationSettings().getPosition(),
                    () -> StatisticsService.getInstance().increment(StatisticsType.AZKAR_NOTIFICATION_CLICKED),
                    new NotificationAudio(Settings.getInstance().getAzkarSettings().getAudioName(), Settings.getInstance().getAzkarSettings().getVolume())
            ));
        }, azkarPeriodsController::getPeriod);
        absoluteAzkarTask.updateTimer();
    }
}
