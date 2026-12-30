package com.bayoumi.util.web.server;

import com.bayoumi.models.settings.Settings;
import com.bayoumi.services.statistics.WeeklyStats;
import com.bayoumi.services.statistics.WeeklyStatsManager;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.util.Logger;
import com.bayoumi.util.file.FileUtils;
import com.bayoumi.util.web.RetryTask;
import io.sentry.Sentry;
import io.sentry.SentryLevel;
import kong.unirest.HttpResponse;
import kong.unirest.JsonNode;

import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class ServerService {

    public static void init() {
        Thread initThread = new Thread(() -> {
            try {
                Logger.debug("[ServerService] Starting...");
                final Properties config = FileUtils.getConfig();
                final ClientUsageService usageService = new ClientUsageService(config);
                final boolean sendUsageData = Settings.getInstance().getSendUsageData();


                final WeeklyStats oldWeekStats = WeeklyStatsManager.oldWeekIfRolling(sendUsageData);
                if (oldWeekStats != null) {
                    // send last week’s data before it vanishes
                    sendRequest(usageService, oldWeekStats, config);
                }

                // now send *this* week’s accumulating stats as usual
                final WeeklyStats currentWeekStats = WeeklyStatsManager.getCurrentWeekStats(sendUsageData);
                sendRequest(usageService, currentWeekStats, config);
            } catch (Exception e) {
                Logger.error("Exception during server init", e, ServerService.class.getName() + ".init()");
            }
        }, "ServerService-Init-Thread");
        initThread.setDaemon(true);
        initThread.start();
    }

    static boolean isTransientHttpStatus(int status) {
        return status <= 0 || status == 408 || status == 429 || status == 502 || status == 503 || status == 504;
    }

    static String formatApiError(HttpResponse<JsonNode> res) {
        if (res == null) {
            return "no response";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("HTTP ").append(res.getStatus());
        if (res.getStatusText() != null && !res.getStatusText().trim().isEmpty()) {
            sb.append(' ').append(res.getStatusText().trim());
        }
        if (res.getBody() != null) {
            String body = res.getBody().toString();
            if (body.length() > 300) {
                body = body.substring(0, 300) + "...";
            }
            sb.append(" | body=").append(body);
        }
        if (res.getParsingError().isPresent()) {
            sb.append(" | parseError=").append(res.getParsingError().get().getMessage());
        }
        return sb.toString();
    }

    private static void sendRequest(ClientUsageService usage, WeeklyStats weeklyStats, Properties config) throws Exception {
        final String id = DatabaseManager.getInstance().getID();
        final AtomicReference<String> lastNonTransientError = new AtomicReference<>();

        final Consumer<HttpResponse<JsonNode>> successCallback = (res) -> Logger.debug("[ServerService] Success: " + res.getBody());
        final Consumer<HttpResponse<JsonNode>> failCallback = (res) -> {
            final String detail = formatApiError(res);
            Logger.warn("[ServerService] API Error: " + detail);
            if (res != null && !isTransientHttpStatus(res.getStatus())) {
                lastNonTransientError.set(detail);
            }
        };

        final boolean isFirstTimeOpened = (id == null || id.isEmpty());
        final boolean succeeded;
        if (isFirstTimeOpened) {
            succeeded = RetryTask.builder(() -> usage.createUsage(weeklyStats, config, successCallback, failCallback))
                    .threadName("ServerService-CreateUsage-Thread")
                    .enableJitter(true).execute();
        } else {
            succeeded = RetryTask.builder(() -> usage.updateUsage(id, weeklyStats, config, successCallback, failCallback))
                    .threadName("ServerService-UpdateUsage-Thread")
                    .enableJitter(true).execute();
        }

        if (!succeeded && lastNonTransientError.get() != null) {
            Sentry.captureMessage("API Error: " + lastNonTransientError.get(), SentryLevel.ERROR);
        }
    }
}
