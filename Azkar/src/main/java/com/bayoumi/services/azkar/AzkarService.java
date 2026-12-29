package com.bayoumi.services.azkar;

import com.bayoumi.controllers.home.periods.AzkarPeriodsController;
import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.services.EditablePeriodTimerTask;
import com.bayoumi.services.statistics.StatisticsService;
import com.bayoumi.storage.statistics.StatisticsType;
import com.bayoumi.util.gui.notfication.Notification;
import com.bayoumi.util.gui.notfication.NotificationAudio;
import com.bayoumi.util.gui.notfication.NotificationContent;
import com.bayoumi.util.gui.notfication.NotificationOwnerManager;
import javafx.application.Platform;

import java.util.concurrent.atomic.AtomicReference;

public class AzkarService {

    private static final AtomicReference<EditablePeriodTimerTask> ABSOLUTE_AZKAR_TASK = new AtomicReference<>();
    private static int currentZekrIndex = 0;

    public static void stopService() {
        final EditablePeriodTimerTask task = ABSOLUTE_AZKAR_TASK.get();
        if (task != null) {
            task.stopTask();
        }
    }

    public static void updateTimer() {
        final EditablePeriodTimerTask task = ABSOLUTE_AZKAR_TASK.get();
        if (task != null) {
            task.updateTimer();
        }
    }

    public static void init(AzkarPeriodsController azkarPeriodsController) {
        Platform.runLater(NotificationOwnerManager::init);
        azkarPeriodsController.setFrequencyLabel();
        EditablePeriodTimerTask task = new EditablePeriodTimerTask(() -> Platform.runLater(() -> {
            int size = AbsoluteZekr.absoluteZekrObservableList.size();
            if (size == 0) {
                return;
            }

            AbsoluteZekr currentZekr;
            if (currentZekrIndex >= 0 && currentZekrIndex < size) {
                currentZekr = AbsoluteZekr.absoluteZekrObservableList.get(currentZekrIndex);
            } else {
                currentZekr = AbsoluteZekr.absoluteZekrObservableList.get(0); // Fallback to the first item
            }
            StatisticsService.getInstance().increment(StatisticsType.AZKAR_NOTIFICATION_SHOWN);
            Notification.create(new NotificationContent(currentZekr.getText(), null),
                    Settings.getInstance().getAzkarSettings().getAzkarDuration(),
                    Settings.getInstance().getNotificationSettings().getPosition(),
                    () -> StatisticsService.getInstance().increment(StatisticsType.AZKAR_NOTIFICATION_CLICKED),
                    new NotificationAudio(Settings.getInstance().getAzkarSettings().getAudioName(), Settings.getInstance().getAzkarSettings().getVolume()));
            currentZekrIndex = (currentZekrIndex + 1) % size;
        }),
                azkarPeriodsController::getPeriod);
        ABSOLUTE_AZKAR_TASK.set(task);
        task.updateTimer();
    }
}
