package com.bayoumi.services.update;

import com.bayoumi.models.settings.Settings;
import com.bayoumi.util.Logger;
import com.bayoumi.util.concurrent.AppExecutors;

import java.util.concurrent.TimeUnit;

public class UpdateService {
    public static void checkForUpdate() {
        AppExecutors.scheduler().schedule(() -> {
            if (AppExecutors.isShuttingDown()) {
                return;
            }
            AppExecutors.io().submit(() -> {
                try {
                    Logger.debug("[UpdateService] checkForUpdate()");
                    if (!Settings.getInstance().getAutomaticCheckForUpdates()) {
                        Logger.debug("[UpdateService] automatic update check is disabled");
                        return;
                    }
                    if (UpdateHandler.getInstance().checkUpdate() == 1) {
                        UpdateHandler.getInstance().showInstallPrompt(true);
                    }
                } catch (Exception ex) {
                    Logger.error(null, ex, UpdateService.class.getName() + ".checkForUpdate().run()");
                }
            });
        }, 390000L, TimeUnit.MILLISECONDS); // 6.5min => ensure update opens when no notification is shown
        Logger.debug("[UpdateService] checkForUpdate() scheduled");
    }
}
