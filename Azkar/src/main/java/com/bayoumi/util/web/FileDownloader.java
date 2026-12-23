package com.bayoumi.util.web;

import com.bayoumi.util.Logger;
import kong.unirest.HttpResponse;
import kong.unirest.Unirest;
import kong.unirest.UnirestException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class FileDownloader {
    public static boolean downloadFile(String fileURL, File destinationFile) {
        if (destinationFile == null || fileURL == null || fileURL.isEmpty()) {
            Logger.debug("Invalid file URL or destination file");
            return false;
        }
        try {
            if (!ensureParentDirectory(destinationFile)) {
                return false;
            }
            HttpResponse<File> response = Unirest.get(fileURL)
                    .asFile(destinationFile.getPath(), StandardCopyOption.REPLACE_EXISTING);
            if (isDownloadedFileValid(response.getStatus(), destinationFile)) {
                return true;
            } else {
                Logger.debug("Download failed or returned empty file. HTTP status: " + response.getStatus());
                deleteQuietly(destinationFile);
                return false;
            }
        } catch (UnirestException e) {
            Logger.warn("Failed to download file '" + fileURL + "' to '" + destinationFile.getPath() + "'", e);
            deleteQuietly(destinationFile);
            return false;
        } catch (Exception e) {
            Logger.error(null, e, FileDownloader.class.getName() + ".downloadFile('" + fileURL + "', '" + destinationFile.getPath() + "')");
            deleteQuietly(destinationFile);
            return false;
        }
    }

    static boolean ensureParentDirectory(File destinationFile) {
        if (destinationFile == null) {
            return false;
        }
        Path parent = destinationFile.toPath().toAbsolutePath().getParent();
        if (parent == null || Files.isDirectory(parent)) {
            return true;
        }
        try {
            Files.createDirectories(parent);
            return true;
        } catch (IOException e) {
            Logger.warn("Failed to create parent directory: " + parent, e);
            return false;
        }
    }

    static boolean isDownloadedFileValid(int statusCode, File destinationFile) {
        return statusCode == 200 && destinationFile != null && destinationFile.isFile() && destinationFile.length() > 0;
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            if (!file.delete()) {
                file.deleteOnExit();
            }
        }
    }
}
