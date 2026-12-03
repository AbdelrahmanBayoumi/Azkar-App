package com.bayoumi.services;

import com.bayoumi.controllers.dialog.DownloadResourcesController;
import com.bayoumi.models.azkar.TimedZekrDTO;
import com.bayoumi.models.settings.Language;
import com.bayoumi.storage.preferences.Preferences;
import com.bayoumi.storage.preferences.PreferencesType;
import com.bayoumi.util.Constants;
import com.bayoumi.util.Logger;
import com.bayoumi.util.VersionComparator;
import com.bayoumi.util.file.AppPathManager;
import com.bayoumi.util.file.FileUtils;
import com.bayoumi.util.gui.load.Loader;
import com.bayoumi.util.gui.load.LoaderComponent;
import com.bayoumi.util.gui.load.Locations;
import com.bayoumi.util.web.WebUtilities;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class TimedAzkarService {

    private static final String FOLDER_NAME = "azkar";
    private static final String USER_AND_REPO = "Seen-Arabic/Morning-And-Evening-Adhkar-DB";

    /**
     * Initialize the TimedAzkarService by copying the files to the assets path and checking for updates
     */
    public static void init() {
        try {
            copyAzkarFilesToAssetsPath();
            scheduleUpdateCheck();
        } catch (IOException e) {
            Logger.error("IOException during initialization", e, TimedAzkarService.class.getName() + ".init()");
        }
    }

    /**
     * Get the timed azkar from the file and filter them based on the type of Dhikr
     *
     * @param local : Language of the Dhikr (ar for Arabic, en for English)
     * @param type  : Type of Dhikr (0 for both morning and evening, 1 for morning only, 2 for evening only)
     * @return List of TimedZekrDTO objects
     * @throws IOException : If the URI is invalid or the file is not found or can't be read
     */
    public static List<TimedZekrDTO> getTimedAzkar(String local, int type) throws Exception {
        if (!checkIfAllFilesExist()) {
            throw new Exception("Files not found, please download the files first.");
        }
        TimedZekrDTO[] timedZekrDTOS = readTimedAzkarFromFile(local);
        return filterTimedAzkarByType(timedZekrDTOS, type);
    }

    public static void downloadLatestReleaseFiles() throws Exception {
        final String latestVersion = WebUtilities.getLatestVersion("https://api.github.com/repos/" + USER_AND_REPO + "/releases");
        if (latestVersion == null) {
            Logger.debug("[TimedAzkarService] Skipping download: latestVersion is unavailable.");
            return;
        }
        downloadAndReplaceReleaseFiles(latestVersion, Paths.get(Constants.assetsPath, FOLDER_NAME), locales(),
                (url, destination) -> {
                    final LoaderComponent popUp = Loader.getInstance().getPopUp(Locations.DownloadResources);
                    ((DownloadResourcesController) popUp.getController())
                            .setData(url, destination.toString(), "timedAzkarErrorInDownload", popUp.getStage(), null);
                    popUp.showAndWait();
                });
        Preferences.getInstance().set(PreferencesType.TIMED_AZKAR_DATA_VERSION, latestVersion);
    }

    interface ReleaseFileDownloader {
        void download(String url, Path destination) throws Exception;
    }

    static void downloadAndReplaceReleaseFiles(String version, Path targetDir, List<String> locales,
                                               ReleaseFileDownloader downloader) throws Exception {
        Files.createDirectories(targetDir);
        final Path stagingDir = Files.createTempDirectory(targetDir, ".azkar-download-");
        try {
            for (String locale : locales) {
                final Path stagedFile = stagingDir.resolve(locale + ".json");
                downloader.download(releaseFileUrl(version, locale), stagedFile);
                validateReleaseFile(stagedFile, locale);
            }
            for (String locale : locales) {
                moveReplacing(stagingDir.resolve(locale + ".json"), targetDir.resolve(locale + ".json"));
            }
        } finally {
            deleteRecursively(stagingDir);
        }
    }

    private static String releaseFileUrl(String version, String locale) {
        return "https://github.com/" + USER_AND_REPO + "/releases/download/" + version + "/" + locale + ".json";
    }

    private static List<String> locales() {
        final List<String> locales = new ArrayList<>();
        for (Language language : Language.values()) {
            locales.add(language.getLocale());
        }
        return locales;
    }

    private static void validateReleaseFile(Path file, String locale) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) == 0) {
            throw new IOException("Downloaded release file is missing or empty: " + locale + ".json");
        }
        final JsonNode root = new ObjectMapper().readTree(file.toFile());
        if (root == null || !root.isArray()) {
            throw new IOException("Downloaded release file is not a JSON array: " + locale + ".json");
        }
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteRecursively(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best-effort cleanup; stale staging files are retried on the next download.
                }
            });
        } catch (IOException ex) {
            Logger.warn("[TimedAzkarService] Failed to clean temporary download directory: " + root);
        }
    }

    private static TimedZekrDTO[] readTimedAzkarFromFile(String local) throws IOException {
        final ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(Paths.get(Constants.assetsPath + "/" + FOLDER_NAME + "/" + local + ".json").toFile(), TimedZekrDTO[].class);
    }

    private static List<TimedZekrDTO> filterTimedAzkarByType(TimedZekrDTO[] timedZekrDTOS, int type) {
        final ArrayList<TimedZekrDTO> list = new ArrayList<>();
        for (TimedZekrDTO timedZekrDTO : timedZekrDTOS) {
            if (timedZekrDTO.getType() == 0 || timedZekrDTO.getType() == type) {
                list.add(timedZekrDTO);
            }
        }
        return list;
    }

    private static void checkForUpdateSilent() throws Exception {
        final boolean exists = checkIfAllFilesExist();
        final String latestVersion = WebUtilities.getLatestVersion("https://api.github.com/repos/" + USER_AND_REPO + "/releases");
        if (latestVersion == null) {
            Logger.debug("[TimedAzkarService] Skipping update check: latestVersion is unavailable.");
            return;
        }
        final String storedVersion = Preferences.getInstance().get(PreferencesType.TIMED_AZKAR_DATA_VERSION);

        if (!exists) {
            Logger.debug("[TimedAzkarService] Files not found, downloading latest release files.");
            downloadLatestReleaseFilesSilent(latestVersion);
        } else if (VersionComparator.isNewerVersion(latestVersion, storedVersion)) {
            Logger.debug("[TimedAzkarService] New version available: " + latestVersion);
            downloadLatestReleaseFilesSilent(latestVersion);
            Preferences.getInstance().set(PreferencesType.TIMED_AZKAR_DATA_VERSION, latestVersion);
        } else {
            Logger.debug("[TimedAzkarService] No new version available.");
        }
    }

    private static void copyAzkarFilesToAssetsPath() throws IOException {
        for (Language language : Language.values()) {
            final Path from = AppPathManager.getAppInstallDir().resolve("jarFiles" + "/" + FOLDER_NAME + "/" + language.getLocale() + ".json").toAbsolutePath();
            final Path to = Paths.get(Constants.assetsPath + "/" + FOLDER_NAME + "/" + language.getLocale() + ".json").toAbsolutePath();
            if (!FileUtils.copySeedIfNotExist(from, to)) {
                Logger.warn("[TimedAzkarService] Required azkar seed JSON missing: " + to);
            }
        }
    }

    private static boolean checkIfAllFilesExist() {
        for (Language language : Language.values()) {
            if (!Files.exists(Paths.get(Constants.assetsPath + "/" + FOLDER_NAME + "/" + language.getLocale() + ".json"))) {
                return false;
            }
        }
        return true;
    }

    private static void downloadLatestReleaseFilesSilent(String version) throws Exception {
        downloadAndReplaceReleaseFiles(version, Paths.get(Constants.assetsPath, FOLDER_NAME), locales(),
                (url, destination) -> {
                    Logger.debug("[TimedAzkarService] Downloading " + destination.getFileName());
                    WebUtilities.downloadFile(url, destination.toString(), null);
                    Logger.debug("[TimedAzkarService] Downloaded " + destination.getFileName());
                });
    }

    private static void scheduleUpdateCheck() {
        new java.util.Timer().schedule(
                new java.util.TimerTask() {
                    @Override
                    public void run() {
                        try {
                            checkForUpdateSilent();
                        } catch (IOException e) {
                            Logger.error("IOException during update check", e, TimedAzkarService.class.getName() + ".scheduleUpdateCheck()");
                        } catch (Exception e) {
                            Logger.error("Exception during update check", e, TimedAzkarService.class.getName() + ".scheduleUpdateCheck()");
                        }
                    }
                },
                1000 * 60 * 15 // 15 minutes
        );
    }
}
