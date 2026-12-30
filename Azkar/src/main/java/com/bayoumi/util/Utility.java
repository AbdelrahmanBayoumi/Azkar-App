package com.bayoumi.util;

import com.bayoumi.Launcher;
import com.bayoumi.services.statistics.StatisticsService;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.storage.LocationsDBManager;
import com.bayoumi.util.concurrent.AppExecutors;

import java.awt.*;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Helper methods
 */
public class Utility {
    private static final Object SHUTDOWN_LOCK = new Object();
    private static boolean shutdownCompleted = false;

    public static void printAllRunningThreads() {
        Set<Thread> threadSet = Thread.getAllStackTraces().keySet();
        threadSet.forEach(thread -> Logger.debug(thread.getName()));
    }

    public static String toUTF(String val) {
        try {
            return new String(val.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            Logger.error(null, ex, com.bayoumi.util.time.Utilities.class.getName() + ".toUTF()");
        }
        return val;
    }

    /**
     * Idempotent ordered shutdown for application-owned executors, database connections, and logs.
     */
    public static void shutdownResources() {
        synchronized (SHUTDOWN_LOCK) {
            if (shutdownCompleted) {
                return;
            }
            AppExecutors.shutdown();
            StatisticsService.shutdownIfInitialized();
            DatabaseManager.closeIfInitialized();
            LocationsDBManager.closeIfInitialized();
            long exitTime = System.currentTimeMillis();
            long usedMs = Launcher.startTime != null ? (exitTime - Launcher.startTime) : 0L;
            Logger.infoSync("App closed - Used for " + usedMs + " ms\n");
            Logger.shutdown();
            shutdownCompleted = true;
        }
    }

    /**
     * this method is used in exiting the program
     */
    public static void exitProgramAction() {
        shutdownResources();
        System.exit(0);
    }

    /**
     * copy text to Clipboard
     *
     * @param text to be copied
     */
    public static void copyToClipboard(String text) {
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        clipboard.setContents(new StringSelection(text), null);
    }

    /**
     * @param i number
     * @return number as String formatted as two digits
     */
    public static String formatIntToTwoDigit(int i) {
        return String.format("%02d", i);
    }

    public static double formatNum(double num) {
        double returnedVal = Double.parseDouble(String.format("%.3f", num));
        return Math.abs(returnedVal) == 0 ? 0 : returnedVal;
    }

    public static int parseIntOrZero(String s) {
        if (s == null) return 0;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

}
