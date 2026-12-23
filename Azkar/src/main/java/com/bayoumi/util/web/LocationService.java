package com.bayoumi.util.web;

import com.bayoumi.models.Query;
import com.bayoumi.models.location.City;
import com.bayoumi.util.Logger;
import com.bayoumi.util.file.FileUtils;
import kong.unirest.UnirestException;
import kong.unirest.json.JSONObject;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.TimeZone;

public class LocationService {

    private static String getIp2locationAPIKEY() throws Exception {
        return FileUtils.getConfig().getProperty("ip2location.apiKey");
    }

    public static City getCityWithIP_API(final String IP) throws Exception {
        JSONObject jsonRoot = WebUtilities.getJsonResponse("http://ip-api.com/json/" + IP);
        if (jsonRoot.has("status") && jsonRoot.getString("status").equals("success")) {
            TimeZone tz = TimeZone.getTimeZone(jsonRoot.getString("timezone"));
            return new City(jsonRoot.getString("countryCode"),
                    jsonRoot.getString("country"),
                    jsonRoot.getString("city"),
                    null,
                    jsonRoot.getDouble("lat"),
                    jsonRoot.getDouble("lon"),
                    (tz.toZoneId().getRules().getStandardOffset(Instant.now()).getTotalSeconds() / 3600.0)
            );
        } else {
            throw new Exception("Error in fetching city data, ENDPOINT: " + "http://ip-api.com/json/" + IP);
        }
    }

    public static City getCityWithIp2location(final String IP) throws Exception {
        JSONObject jsonRoot = WebUtilities.getJsonResponse(
                "https://api.ip2location.io/",
                new Query("key", getIp2locationAPIKEY()),
                new Query("ip", IP)
        );
        Logger.debug("jsonRoot: " + jsonRoot);
        if (!jsonRoot.isEmpty()) {
            TimeZone tz = TimeZone.getTimeZone(ZoneOffset.of(jsonRoot.getString("time_zone")));
            return new City(jsonRoot.getString("country_code"),
                    jsonRoot.getString("country_name"),
                    jsonRoot.getString("region_name"),
                    jsonRoot.getString("region_name"),
                    jsonRoot.getDouble("latitude"),
                    jsonRoot.getDouble("longitude"),
                    (tz.toZoneId().getRules().getStandardOffset(Instant.now()).getTotalSeconds() / 3600.0)
            );
        } else {
            throw new Exception("Error in fetching city data from https://api.ip2location.io/");
        }
    }

    public static City getCity(final String IP) throws Exception {
        try {
            return getCityWithIP_API(IP);
        } catch (Exception e1) {
            Logger.warn("IP-API failed, trying IP2Location fallback", e1);
            try {
                return getCityWithIp2location(IP);
            } catch (Exception e2) {
                if (isNetworkFailure(e2)) {
                    Logger.warn("IP2Location fallback failed due to network error", e2);
                } else {
                    Logger.warn("IP2Location fallback failed: " + e2.getMessage(), e2);
                }
                throw new Exception(categorizeError(e2), e2);
            }
        }
    }

    public static boolean isNetworkFailure(Throwable e) {
        Throwable current = e;
        int depth = 0;
        while (current != null && depth < 20) {
            if (current instanceof UnirestException || current instanceof IOException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && message.contains("Network error")) {
                return true;
            }
            Throwable next = current.getCause();
            if (next == current) {
                break;
            }
            current = next;
            depth++;
        }
        return false;
    }

    static String categorizeError(Throwable e) {
        String message = e != null ? e.getMessage() : null;
        if (isNetworkFailure(e)) {
            return "No internet connection or endpoint unreachable.";
        } else if (message != null && message.contains("Invalid JSON")) {
            return "Server returned unexpected response format.";
        } else {
            return "Unknown error while fetching city data.";
        }
    }

}
