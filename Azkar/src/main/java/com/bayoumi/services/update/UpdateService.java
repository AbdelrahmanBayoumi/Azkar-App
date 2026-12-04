package com.bayoumi.services.update;

import com.bayoumi.models.settings.Settings;
import com.bayoumi.util.Logger;

import java.util.Timer;

public class UpdateService {
    public static void checkForUpdate() {
        final Timer timer = new Timer();
        timer.schedule(
                new java.util.TimerTask() {
                    @Override
                    public void run() {
                        try {
                            Logger.debug("[UpdateService] checkForUpdate()");
                            if (!Settings.getInstance().getAutomaticCheckForUpdates()) {
                                Logger.debug("[UpdateService] automatic update check is disabled");
                                timer.cancel();
                                return;
                            }
                            if (UpdateHandler.getInstance().checkUpdate() == 1) {
                                UpdateHandler.getInstance().showInstallPrompt(true);
                            }
                        } catch (Exception ex) {
                            Logger.error(null, ex, UpdateService.class.getName() + ".checkForUpdate().run()");
                        } finally {
                            // close the thread
                            timer.cancel();
                        }
                    }
                },
                390000 // 6.5min => to ensure that update will open when no notification is shown
        );
        Logger.debug("[UpdateService] checkForUpdate() scheduled");
    }
}
