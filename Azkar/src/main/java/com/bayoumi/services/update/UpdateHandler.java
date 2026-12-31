package com.bayoumi.services.update;

import com.bayoumi.models.UpdateInfo;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.util.Constants;
import com.bayoumi.util.Logger;
import com.bayoumi.util.concurrent.AppExecutors;
import com.bayoumi.util.gui.BuilderUI;
import com.install4j.api.launcher.ApplicationLauncher;
import com.install4j.api.launcher.Variables;
import com.install4j.api.update.ApplicationDisplayMode;
import com.install4j.api.update.UpdateChecker;
import com.install4j.api.update.UpdateDescriptor;
import com.install4j.api.update.UpdateDescriptorEntry;
import javafx.application.Platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

public class UpdateHandler {
    private static final String UPDATE_APPLICATION_ID = "64";
    private static UpdateHandler instance = null;
    private UpdateDescriptorEntry validUpdateDescriptorEntry;
    private boolean error = false;
    private UpdateInfo updateInfo = null;

    private UpdateHandler() {
    }

    public static UpdateHandler getInstance() {
        if (instance == null) {
            instance = new UpdateHandler();
        }
        return instance;
    }

    public UpdateInfo getUpdateInfo() {
        return updateInfo;
    }

    /**
     * Check for new Update
     *
     * @return 0   : No updates found
     * 1   : New update found
     * -1  :  error => only installers and single bundle archives on macOS are supported for background updates
     */
    public synchronized int checkUpdate() {
        CompletableFuture<UpdateDescriptorEntry> future = new CompletableFuture<>();
        try {
            getUpdateDescriptor(future);
        } catch (Exception ex) {
            Logger.info(getClass().getName() + ".checkUpdate()" + "Can't update current application: " + ex.getMessage());
        }
        UpdateDescriptorEntry updateDescriptorEntry = null;
        try {
            updateDescriptorEntry = future.get(); // wait for future to be assigned a result and retrieve it
        } catch (InterruptedException | ExecutionException ex) {
            Logger.info(getClass().getName() + ".checkUpdate(): " + "While waiting for file browser: " + ex.getMessage());
        }
        if (error) {
            Logger.info(getClass().getName() + ".checkUpdate(): " + "Update check Server Error");
            return -1;
        }
        if (updateDescriptorEntry == null) {
            Logger.info(getClass().getName() + ".checkUpdate()" + "No updates found (OK).");
            return 0;
        }
        // only installers and single bundle archives on macOS are supported for background updates
        if (updateDescriptorEntry.isArchive() && !updateDescriptorEntry.isSingleBundle()) {
            Logger.info(getClass().getName() + ".checkUpdate(): " + "Only installers and single bundle archives on macOS are supported for background update (can't update):" + updateDescriptorEntry.getURL());
            return -1;
        }
        validUpdateDescriptorEntry = updateDescriptorEntry;
        try {
            updateInfo = new UpdateInfo(updateDescriptorEntry.getNewVersion(),
                    Variables.getCompilerVariable("sys.updatesUrl"),
                    String.valueOf(updateDescriptorEntry.getURL()),
                    updateDescriptorEntry.getFileSizeVerbose(), updateDescriptorEntry.getFileName(),
                    updateDescriptorEntry.getComment());
        } catch (IOException ex) {
            Logger.error("While getting 'sys.updatesUrl' ", ex, getClass().getName() + ".checkUpdate()");
            return -1;
        }

        Logger.info(getClass().getName() + ".checkUpdate(): " + "A new version " +
                updateDescriptorEntry.getNewVersion() + " is available for update: " +
                updateDescriptorEntry.getFileName()
                + ". Url=" + updateDescriptorEntry.getURL());
        return 1;
    }

    public void showInstallPrompt(boolean automatic) {
        Platform.runLater(() -> {
            try {
                String version;
                try {
                    version = Variables.getCompilerVariable("sys.version");
                } catch (Exception ex) {
                    Logger.info(getClass().getName() + ".showInstallPrompt(): " + "error => cannot get sys.version");
                    version = Constants.VERSION;
                }

                UpdateInfo currentUpdateInfo = updateInfo;
                String offeredVersion = currentUpdateInfo != null ? currentUpdateInfo.getVersion() : null;
                String skippedVersion = Settings.getInstance().getSkippedUpdateVersion();
                if (automatic && UpdateSkipPolicy.shouldHideAutomaticPrompt(skippedVersion, offeredVersion)) {
                    Logger.info(getClass().getName() + ".showInstallPrompt(): skipping update prompt for version " + offeredVersion);
                    return;
                }

                // Stale skip cleanup: when an automatic check finds a version newer than the skipped one, clear it.
                if (automatic && UpdateSkipPolicy.shouldClearSkippedVersion(skippedVersion, offeredVersion)) {
                    Settings.getInstance().setSkippedUpdateVersion("");
                }

                UpdateDecision decision = BuilderUI.showUpdateDetails(currentUpdateInfo, version);
                switch (decision) {
                    case UPDATE:
                        AppExecutors.submitIo(() -> UpdateHandler.getInstance().install());
                        break;
                    case SKIP:
                        if (!UpdateSkipPolicy.isBlank(offeredVersion)) {
                            Settings.getInstance().setSkippedUpdateVersion(offeredVersion);
                        }
                        break;
                    case LATER:
                    default:
                        break;
                }
            } catch (Exception ex) {
                Logger.error(null, ex, getClass().getName() + ".showInstallPrompt()");
            }
        });
    }


    /**
     * install the update launcher
     * NOTE: SHOULD NOT BE CALLED IN JAVAFX THREAD
     */
    public void install() {
        if (validUpdateDescriptorEntry == null) {
            Logger.info("Nothing to install. No valid update available.");
            return;
        }
        Path downloadDir = null;
        try {
            Logger.info(UpdateHandler.class.getName() + ".install(): " + "New update found");
            Logger.info(UpdateHandler.class.getName() + ".install(): " + "Current Version: " + Constants.VERSION);
            Logger.info(UpdateHandler.class.getName() + ".install(): " + "New Version: " + UpdateHandler.getInstance().getUpdateInfo());
            Logger.info(UpdateHandler.class.getName() + "Launching updater on local desktop.");

            downloadDir = Files.createTempDirectory("azkar-update-");
            ApplicationLauncher.launchApplication(UPDATE_APPLICATION_ID,
                    new String[]{
                            "-q",
                            "-splash", "Installing",
                            "-VupdaterDownloadLocation=" + downloadDir.toAbsolutePath()
                    },
                    false, new ApplicationLauncher.Callback() {
                        public void exited(int exitValue) {
                            Logger.info("Launcher exited with code: " + exitValue);
                            if (exitValue != 0) {
                                Logger.error("Updater exited with non-zero code: " + exitValue,
                                        new IllegalStateException("Updater exited with code " + exitValue),
                                        UpdateHandler.class.getName() + ".install()");
                            }
                        }

                        public void prepareShutdown() {
                            Logger.info("Shutdown in progress.");
                        }
                    }
            );
        } catch (IOException ex) {
            if (downloadDir != null) {
                try {
                    Files.deleteIfExists(downloadDir);
                } catch (IOException ignored) {
                    // Best-effort cleanup of empty temp directory on launch failure
                }
            }
            Logger.error("Error while launching updater", ex, UpdateHandler.class.getName() + ".install()");
        }
    }

    private void getUpdateDescriptor(CompletableFuture<UpdateDescriptorEntry> future) {
        error = false;
        // The compiler variable sys.updatesUrl holds the URL where the updates.xml file is hosted.
        // That URL is defined on the "Installer->Auto Update Options" step.
        String updateUrl;
        try {
            updateUrl = Variables.getCompilerVariable("sys.updatesUrl");
        } catch (IOException ex) {
            Logger.info(getClass().getName() + ".getUpdateDescriptor(): " + "Can't check update url: " + ex.getMessage());
            future.complete(null);
            error = true;
            return;
        }
        Logger.info(getClass().getName() + ".getUpdateDescriptor(): " + "Checking update: " + updateUrl);
        UpdateDescriptor updateDescriptor;
        try {
            updateDescriptor = UpdateChecker.getUpdateDescriptor(updateUrl, ApplicationDisplayMode.UNATTENDED);
        } catch (Exception ex) {
            Logger.info(getClass().getName() + ".getUpdateDescriptor(): " + "Can't get updates: " + ex.getMessage());
            future.complete(null);
            error = true;
            return;
        }
        // If getPossibleUpdateEntry returns a non-null value, the version number in the updates.xml file
        // is greater than the version number of the local installation.
        future.complete(updateDescriptor.getPossibleUpdateEntry());
    }
}
