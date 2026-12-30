package com.bayoumi;

import com.bayoumi.controllers.components.audio.ChooseAudioController;
import com.bayoumi.controllers.dialog.DownloadResourcesController;
import com.bayoumi.controllers.home.HomeController;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.preloader.CustomPreloaderMain;
import com.bayoumi.storage.repository.OnboardingRepository;
import com.bayoumi.services.TimedAzkarService;
import com.bayoumi.services.update.UpdateService;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.storage.LocationsDBManager;
import com.bayoumi.storage.preferences.Preferences;
import com.bayoumi.storage.preferences.PreferencesType;
import com.bayoumi.util.Constants;
import com.bayoumi.util.Logger;
import com.bayoumi.util.SentryUtil;
import com.bayoumi.util.Utility;
import com.bayoumi.util.file.FileUtils;
import com.bayoumi.util.gui.ArabicTextSupport;
import com.bayoumi.util.gui.BuilderUI;
import com.bayoumi.util.gui.HelperMethods;
import com.bayoumi.util.gui.load.Loader;
import com.bayoumi.util.gui.load.LoaderComponent;
import com.bayoumi.util.gui.load.Locations;
import com.bayoumi.util.gui.tray.TrayUtil;
import com.bayoumi.util.validation.SingleInstance;
import com.bayoumi.util.web.server.ServerService;
import com.install4j.api.launcher.StartupNotification;
import com.sun.javafx.application.LauncherImpl;
import javafx.application.Application;
import javafx.application.Preloader;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import kong.unirest.Unirest;

import java.util.Objects;


public class Launcher extends Application {
    // preloader flags
    public static final SimpleBooleanProperty workFine = new SimpleBooleanProperty(true);
    public static double preloaderProgress = 0;
    private boolean locationsDBError = false;
    // for logging purpose
    public static Long startTime;
    // GUI Object
    public static HomeController homeController;
    // GUI Object
    private Scene scene = null;

    public static void main(String[] args) {
        ArabicTextSupport.fix();
        LauncherImpl.launchApplication(Launcher.class, CustomPreloaderMain.class, args);
    }

    @Override
    public void stop() {
        Logger.debug("stop()...");
        Utility.exitProgramAction();
    }

    @Override
    public void init() {
        startTime = System.currentTimeMillis();
        Runtime.getRuntime().addShutdownHook(new Thread(Utility::shutdownResources, "Azkar-ShutdownHook"));
        // if anything in loading goes wrong => terminate the program
        workFine.addListener((observable, oldValue, newValue) -> {
            if (!newValue) {
                Utility.exitProgramAction();
            }
        });
        incrementPreloader();

        try {
            // --- Create Needed Folder if not exist ---
            FileUtils.createDirectory(Constants.assetsPath + "/logs");
            FileUtils.createDirectory(Constants.assetsPath + "/db");
            FileUtils.createDirectory(Constants.assetsPath + "/audio/adhan");
            FileUtils.createDirectory(Constants.assetsPath + "/azkar");

            // To save the audio file in the temp directory to be able to play it
            FileUtils.createDirectory(System.getProperty("java.io.tmpdir") + "/" + Constants.APP_NAME);
            incrementPreloader();

            // --- initialize Logger ---
            Logger.init();
            Logger.info("App Launched");
            incrementPreloader();

            // --- initialize Unirest ---
            Unirest.config().connectTimeout(30_000).socketTimeout(120_000);

            // --- initialize database connection ---
            DatabaseManager databaseManager = DatabaseManager.getInstance();
            if (!databaseManager.init()) {
                workFine.setValue(false);
            }
            incrementPreloader();

            // --- initialize Preferences ---
            Preferences.init();
            incrementPreloader();

            // --- initialize Auto Update Check ---
            UpdateService.checkForUpdate();

            // --- initialize database connection (locationsDB) ---
            try {
                LocationsDBManager.getInstance();
            } catch (Exception ex) {
                locationsDBError = true;
            }
            incrementPreloader();

            // --- initialize Sentry for error tracking ---
            try {
                SentryUtil.init();
            } catch (Exception ex) {
                Logger.debug(ex.getLocalizedMessage());
            }
            incrementPreloader();
            if (Constants.RUNNING_MODE.equals(Constants.Mode.PRODUCTION)) ServerService.init();
            incrementPreloader();

            TimedAzkarService.init();
            incrementPreloader();
        } catch (Exception ex) {
            Logger.error(ex.getLocalizedMessage(), ex, getClass().getName() + ".init()");
            workFine.setValue(false);
        }
    }

    /**
     * notify the Preloader to increment
     * the ProgressBar by 10%
     */
    private void incrementPreloader() {
        preloaderProgress = Math.min(1.0, preloaderProgress + (1.0 / 9.0));
        LauncherImpl.notifyPreloader(this, new Preloader.ProgressNotification(preloaderProgress));
    }

    private void handleLocationDBError() {
        if (!locationsDBError) return;

        try {
            final LoaderComponent popUp = Loader.getInstance().getPopUp(Locations.DownloadResources);
            ((DownloadResourcesController) popUp.getController())
                    .setData(Constants.LOCATIONS_DB_URL, Constants.assetsPath + "/db/locations.db", "locationsDBErrorInDownload", popUp.getStage(), Utility::exitProgramAction);
            popUp.showAndWait();
        } catch (Exception ex) {
            Logger.error(ex.getLocalizedMessage(), ex, getClass().getName() + ".start() => show locationsDB download");
        }
    }

    private void showOnboardingIfFirstTimeOpened(boolean isFirstTimeOpened) {
        if (!isFirstTimeOpened) return;

        try {
            final Scene onboardingScene = new Scene(FXMLLoader.load(Objects.requireNonNull(getClass().getResource(Locations.Onboarding.toString()))));
            onboardingScene.getStylesheets().setAll(Settings.getInstance().getThemeFilesCSS());
            final Stage onboardingStage = BuilderUI.initStageDecorated(onboardingScene, "Onboarding - " + Constants.APP_NAME);
            onboardingStage.show();
            onboardingStage.setOnCloseRequest(event -> ChooseAudioController.stopIfPlaying());
            Preferences.getInstance().set(PreferencesType.APP_VERSION, Constants.VERSION);
        } catch (Exception ex) {
            Logger.error(ex.getLocalizedMessage(), ex, getClass().getName() + "start() => show Onboarding stage");
        }
    }

    private void showVersionInstalled(boolean isFirstTimeOpened, boolean isNewVersion) {
        if (isFirstTimeOpened || !isNewVersion) {
            return;
        }

        try {
            final Scene versionScene = new Scene(FXMLLoader.load(Objects.requireNonNull(getClass().getResource(Locations.VersionInstalled.toString()))));
            versionScene.getStylesheets().setAll(Settings.getInstance().getThemeFilesCSS());
            final Stage stage = BuilderUI.initStageDecorated(versionScene, Constants.APP_NAME + " - " + Constants.VERSION);
            stage.show();
            Preferences.getInstance().set(PreferencesType.APP_VERSION, Constants.VERSION);
        } catch (Exception ex) {
            Logger.error(ex.getLocalizedMessage(), ex, getClass().getName() + "start() => show VersionInstalled stage");
        }
    }

    public void start(Stage primaryStage) throws Exception {
        // Load Homepage FXML/Scene on the JavaFX Application Thread (required by JavaFX 8 lifecycle).
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(Locations.Home.toString()));
            scene = new Scene(loader.load());
            scene.getStylesheets().setAll(Settings.getInstance().getThemeFilesCSS());
            homeController = loader.getController();
        } catch (Exception ex) {
            Logger.error(ex.getLocalizedMessage(), ex, getClass().getName() + ".start() => load Home.fxml");
            workFine.setValue(false);
            return;
        }

        handleLocationDBError();
        // initialize tray icon
        TrayUtil.init(primaryStage);
        // add loaded scene to primaryStage
        primaryStage.setScene(scene);

        // set Title and Icon to primaryStage
        HelperMethods.SetAppDecoration(primaryStage);

        // show primaryStage
        final boolean isFirstTimeOpened = OnboardingRepository.isFirstTimeOpened();
        final boolean isNewVersion = !Constants.VERSION.equals(Preferences.getInstance().get(PreferencesType.APP_VERSION));
        if (isFirstTimeOpened || isNewVersion || !Settings.getInstance().getMinimized()) {
            primaryStage.show();
        }

        // assign current primaryStage to SingleInstance Class
        SingleInstance.getInstance().setCurrentStage(primaryStage);

        // show Onboarding stage
        showOnboardingIfFirstTimeOpened(isFirstTimeOpened);

        // show VersionInstalled stage
        showVersionInstalled(isFirstTimeOpened, isNewVersion);

        StartupNotification.registerStartupListener(s ->
                SingleInstance.getInstance().openCurrentStage());
    }
}
