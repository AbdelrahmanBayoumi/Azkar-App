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
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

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
     * @throws FileNotFoundException : If the required azkar files are missing
     * @throws IOException           : If the file is not found or can't be read
     */
    public static List<TimedZekrDTO> getTimedAzkar(String local, int type) throws IOException {
        if (!checkIfAllFilesExist()) {
            throw new FileNotFoundException("Files not found, please download the files first.");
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
                    final LoaderComponent popUp;
                    try {
                        popUp = Loader.getInstance().getPopUp(Locations.DownloadResources);
                    } catch (Exception ex) {
                        throw new IOException("Failed to open the download dialog", ex);
                    }
                    final DownloadResourcesController controller = (DownloadResourcesController) popUp.getController();
                    controller.setData(url, destination.toString(), popUp.getStage(), null);
                    popUp.showAndWait();
                    if (!controller.isTransferSucceeded()) {
                        throw new IOException("Release file download was cancelled or failed: " + url);
                    }
                });
        Preferences.getInstance().set(PreferencesType.TIMED_AZKAR_DATA_VERSION, latestVersion);
    }

    interface ReleaseFileDownloader {
        void download(String url, Path destination) throws IOException;
    }

    static void downloadAndReplaceReleaseFiles(String version, Path targetDir, List<String> locales,
                                               ReleaseFileDownloader downloader) throws IOException {
        Files.createDirectories(targetDir);
        final Path stagingDir = Files.createTempDirectory(targetDir, ".azkar-download-");
        try {
            downloadAndValidateReleaseFiles(version, stagingDir, locales, downloader);
            final List<Path> targets = new ArrayList<>();
            for (String locale : locales) {
                targets.add(targetDir.resolve(locale + ".json"));
            }
            FileUtils.replaceFiles(stagingDir, targets);
        } finally {
            FileUtils.deleteRecursively(stagingDir);
        }
    }

    private static void downloadAndValidateReleaseFiles(String version, Path stagingDir, List<String> locales,
                                                        ReleaseFileDownloader downloader) throws IOException {
        for (String locale : locales) {
            final String fileName = locale + ".json";
            final Path stagedFile = stagingDir.resolve(fileName);
            downloader.download("https://github.com/" + USER_AND_REPO + "/releases/download/" + version + "/" + fileName, stagedFile);
            validateReleaseFile(stagedFile, fileName);
        }
    }

    private static List<String> locales() {
        final List<String> locales = new ArrayList<>();
        for (Language language : Language.values()) {
            locales.add(language.getLocale());
        }
        return locales;
    }

    private static void validateReleaseFile(Path file, String fileName) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) == 0) {
            throw new IOException("Downloaded release file is missing or empty: " + fileName);
        }
        final ObjectMapper mapper = new ObjectMapper()
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
        final JsonNode root = mapper.readTree(file.toFile());
        if (root == null || !root.isArray()) {
            throw new IOException("Downloaded release file is not a JSON array: " + fileName);
        }
        final TimedZekrDTO[] entries = mapper.treeToValue(root, TimedZekrDTO[].class);
        validateReleaseCoverage(entries, root, fileName);
    }

    private static void validateReleaseCoverage(TimedZekrDTO[] entries, JsonNode root, String fileName) throws IOException {
        boolean hasMorning = false;
        boolean hasEvening = false;
        for (int i = 0; i < entries.length; i++) {
            final int type = validateReleaseEntry(entries[i], root.get(i), fileName);
            hasMorning |= type == 0 || type == 1;
            hasEvening |= type == 0 || type == 2;
        }
        if (!hasMorning || !hasEvening) {
            throw new IOException("Downloaded release file must contain morning and evening entries: " + fileName);
        }
    }

    private static int validateReleaseEntry(TimedZekrDTO entry, JsonNode rawEntry, String fileName) throws IOException {
        if (entry == null) {
            throw new IOException("Downloaded release file contains a null entry: " + fileName);
        }
        final JsonNode type = rawEntry.get("type");
        if (type == null || !type.isInt() || type.asInt() < 0 || type.asInt() > 2) {
            throw new IOException("Downloaded release file contains an entry with an invalid type: " + fileName);
        }
        if (entry.getContent() == null || entry.getContent().trim().isEmpty()) {
            throw new IOException("Downloaded release file contains an entry without content: " + fileName);
        }
        if (entry.getAudio() == null) {
            throw new IOException("Downloaded release file contains an entry without audio: " + fileName);
        }
        if (entry.getCount() <= 0) {
            throw new IOException("Downloaded release file contains an entry without a positive count: " + fileName);
        }
        return type.asInt();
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
