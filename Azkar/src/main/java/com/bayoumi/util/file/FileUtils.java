package com.bayoumi.util.file;

import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;

public class FileUtils {

    /**
     * Add files names From the given folder to the given list
     *
     * @param folder the folder that contains the files
     * @param list   the list that will contain the files names
     */
    public static void addFilesNameToList(File folder, List<String> list) {
        File[] listOfFiles = folder.listFiles();
        if (listOfFiles != null) {
            for (File file : listOfFiles) {
                if (file.isFile()) {
                    list.add(file.getName());
                }
            }
        }
    }

    public static String removeExtension(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            return fileName;
        }
        return fileName.substring(0, fileName.lastIndexOf('.'));
    }

    /**
     * @param path where directory needed to be created
     */
    public static void createDirectory(String path) {
        try {
            Files.createDirectories(Paths.get(path));
        } catch (Exception e) {
            Logger.error(null, e, Utility.class.getName() + ".createDirectory()");
        }
    }

    /**
     * Copy file from source to destination if the destination file is not exist or not a directory
     * if the destination file is exist and not a directory the file will not be copied
     *
     * @param from source path to copy from
     * @param to   destination path to copy to
     * @throws IOException if the file is not found or can't be read
     */
    public static void copyIfNotExist(Path from, Path to) throws IOException {
        File f = new File(to.toString());
        if (f.exists() && !f.isDirectory()) {
            return;
        }
        Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * Shared seed validation rule: when source and destination differ and source exists,
     * copy without overwriting.
     *
     * @param from source path
     * @param to   destination path
     * @return true if destination exists after copy attempt, false otherwise
     * @throws IOException if copy fails
     */
    public static boolean copySeedIfNotExist(Path from, Path to) throws IOException {
        if (!from.equals(to) && Files.exists(from)) {
            copyIfNotExist(from, to);
        }
        return Files.exists(to);
    }

    /**
     * Replaces the given target files with the matching files from the staging directory.
     * Existing targets are snapshotted first; if a move fails, the targets already replaced
     * are restored and targets that did not exist before are removed. Targets whose move was
     * never attempted are left untouched.
     *
     * @param stagingDir directory containing the fresh files
     * @param targets    target files to replace; sources are resolved by file name in stagingDir
     * @throws IOException if a move fails; targets are rolled back best-effort
     */
    public static void replaceFiles(Path stagingDir, List<Path> targets) throws IOException {
        final Map<Path, byte[]> previousFiles = new HashMap<>();
        final List<Path> absentTargets = new ArrayList<>();
        for (Path target : targets) {
            if (Files.isRegularFile(target)) {
                previousFiles.put(target, Files.readAllBytes(target));
            } else if (!Files.exists(target)) {
                absentTargets.add(target);
            }
        }
        final List<Path> replacedTargets = new ArrayList<>();
        try {
            for (Path target : targets) {
                moveReplacing(stagingDir.resolve(target.getFileName()), target);
                replacedTargets.add(target);
            }
        } catch (IOException ex) {
            restorePreviousFiles(previousFiles, absentTargets, replacedTargets);
            throw ex;
        }
    }

    /**
     * Deletes a directory tree best-effort. Missing paths are ignored; individual delete
     * failures do not abort the remaining cleanup, and a walk failure is logged.
     *
     * @param root directory to delete
     */
    public static void deleteRecursively(Path root) {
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
            Logger.warn("Failed to delete directory tree: " + root);
        }
    }

    private static void restorePreviousFiles(Map<Path, byte[]> previousFiles, List<Path> absentTargets,
                                             List<Path> replacedTargets) {
        for (Path target : replacedTargets) {
            final byte[] previous = previousFiles.get(target);
            if (previous == null) {
                continue;
            }
            try {
                Files.write(target, previous);
            } catch (IOException ex) {
                Logger.error("Failed to restore previous file: " + target, ex, FileUtils.class.getName() + ".restorePreviousFiles()");
            }
        }
        for (Path target : replacedTargets) {
            if (!absentTargets.contains(target)) {
                continue;
            }
            try {
                Files.deleteIfExists(target);
            } catch (IOException ex) {
                Logger.error("Failed to remove partially installed file: " + target, ex, FileUtils.class.getName() + ".restorePreviousFiles()");
            }
        }
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static Properties getConfig() throws Exception {
        final Properties properties = new Properties();
        try (InputStream input = FileUtils.class.getResourceAsStream("/config.properties")) {
            if (input == null) {
                throw new Exception("Could not find config.properties");
            }
            properties.load(input);
            return properties;
        }
    }
}
