package com.bayoumi.util.web;

import com.bayoumi.models.location.OnlineLocationResult;
import com.bayoumi.util.Constants;
import com.bayoumi.util.Logger;
import com.bayoumi.util.location.CoordinatesValidator;
import kong.unirest.GetRequest;
import kong.unirest.HttpResponse;
import kong.unirest.Unirest;
import kong.unirest.json.JSONArray;
import kong.unirest.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.Set;

public class LocationSearchService {

    private static final String NOMINATIM_ENDPOINT = "https://nominatim.openstreetmap.org/search";
    private static final String PHOTON_ENDPOINT = "https://photon.komoot.io/api/";
    private static final int CONNECT_TIMEOUT_MS = 6000;
    private static final int SOCKET_TIMEOUT_MS = 8000;
    private static final int RESULT_LIMIT = 5;
    private static final String USER_AGENT = "Azkar-App/" + Constants.VERSION
            + " (+https://github.com/AbdelrahmanBayoumi/Azkar-App)";

    private LocationSearchService() {
    }

    public static List<OnlineLocationResult> search(String query, String languageCode) throws Exception {
        if (query == null || query.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String trimmedQuery = query.trim();
        String lang = normalizeLang(languageCode);

        try {
            return searchNominatim(trimmedQuery, lang);
        } catch (Exception e1) {
            Logger.error("Nominatim search failed: " + e1.getMessage(), e1,
                    LocationSearchService.class.getName() + ".search()");
            try {
                return searchPhoton(trimmedQuery, lang);
            } catch (Exception e2) {
                Logger.error("Photon search failed: " + e2.getMessage(), e2,
                        LocationSearchService.class.getName() + ".search()");
                throw e2;
            }
        }
    }

    private static List<OnlineLocationResult> searchNominatim(String query, String lang) throws Exception {
        HttpResponse<String> response = Unirest.get(NOMINATIM_ENDPOINT)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .queryString("q", query)
                .queryString("format", "json")
                .queryString("limit", RESULT_LIMIT)
                .queryString("addressdetails", 1)
                .queryString("accept-language", lang)
                .connectTimeout(CONNECT_TIMEOUT_MS)
                .socketTimeout(SOCKET_TIMEOUT_MS)
                .asString();

        if (response.getStatus() != 200 || response.getBody() == null) {
            throw new Exception("Nominatim HTTP " + response.getStatus());
        }
        return parseNominatimResponse(response.getBody());
    }

    private static List<OnlineLocationResult> searchPhoton(String query, String lang) throws Exception {
        GetRequest request = Unirest.get(PHOTON_ENDPOINT)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .queryString("q", query)
                .queryString("limit", RESULT_LIMIT)
                .connectTimeout(CONNECT_TIMEOUT_MS)
                .socketTimeout(SOCKET_TIMEOUT_MS);

        // Photon does not support lang=ar and returns HTTP 400 for it.
        if ("en".equals(lang)) {
            request = request.queryString("lang", "en");
        }

        HttpResponse<String> response = request.asString();
        if (response.getStatus() != 200 || response.getBody() == null) {
            throw new Exception("Photon HTTP " + response.getStatus());
        }
        return parsePhotonResponse(response.getBody());
    }

    static List<OnlineLocationResult> parseNominatimResponse(String body) throws Exception {
        if (body == null || body.trim().isEmpty()) {
            throw new IllegalArgumentException("Empty Nominatim response");
        }
        String normalized = body.trim();
        if (!normalized.startsWith("[")) {
            throw new IllegalArgumentException("Unexpected Nominatim response root type");
        }

        List<OnlineLocationResult> results = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        JSONArray array = new JSONArray(normalized);
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.optJSONObject(i);
            if (item == null) {
                continue;
            }
            OptionalDouble latOpt = CoordinatesValidator.parseLatitude(item.optString("lat", ""));
            OptionalDouble lonOpt = CoordinatesValidator.parseLongitude(item.optString("lon", ""));
            if (!latOpt.isPresent() || !lonOpt.isPresent()) {
                continue;
            }

            JSONObject address = item.optJSONObject("address");
            String rootName = item.optString("name", "").trim();
            String rawDisplayName = item.optString("display_name", "").trim();

            String cityName = extractNominatimCity(address, rootName, rawDisplayName);
            String state = address != null ? address.optString("state", "").trim() : "";
            String countryName = address != null ? address.optString("country", "").trim() : "";
            String countryCode = address != null ? address.optString("country_code", "").trim().toUpperCase(Locale.US) : "";

            String primary = !rootName.isEmpty() ? rootName : cityName;
            String displayName = buildDisplayName(primary, state, countryName, rawDisplayName);
            if (displayName.isEmpty()) {
                continue;
            }

            addIfUnique(results, seenKeys, new OnlineLocationResult(
                    displayName,
                    cityName,
                    countryName,
                    countryCode,
                    latOpt.getAsDouble(),
                    lonOpt.getAsDouble()
            ));
        }
        return results;
    }

    static List<OnlineLocationResult> parsePhotonResponse(String body) throws Exception {
        if (body == null || body.trim().isEmpty()) {
            throw new IllegalArgumentException("Empty Photon response");
        }
        String normalized = body.trim();
        if (!normalized.startsWith("{")) {
            throw new IllegalArgumentException("Unexpected Photon response root type");
        }

        JSONObject root = new JSONObject(normalized);
        JSONArray features = root.optJSONArray("features");
        if (features == null) {
            throw new IllegalArgumentException("Missing or invalid Photon features array");
        }

        List<OnlineLocationResult> results = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        for (int i = 0; i < features.length(); i++) {
            JSONObject feature = features.optJSONObject(i);
            if (feature == null) {
                continue;
            }
            JSONObject geometry = feature.optJSONObject("geometry");
            JSONArray coords = geometry != null ? geometry.optJSONArray("coordinates") : null;
            if (coords == null || coords.length() < 2) {
                continue;
            }
            // GeoJSON coordinate order is [longitude, latitude]
            OptionalDouble lonOpt = parseGeoJsonCoordinate(
                    coords.opt(0), CoordinatesValidator.MIN_LONGITUDE, CoordinatesValidator.MAX_LONGITUDE, false);
            OptionalDouble latOpt = parseGeoJsonCoordinate(
                    coords.opt(1), CoordinatesValidator.MIN_LATITUDE, CoordinatesValidator.MAX_LATITUDE, true);
            if (!latOpt.isPresent() || !lonOpt.isPresent()) {
                continue;
            }

            JSONObject props = feature.optJSONObject("properties");
            if (props == null) {
                continue;
            }
            String name = props.optString("name", "").trim();
            String city = props.optString("city", "").trim();
            String state = props.optString("state", "").trim();
            String countryName = props.optString("country", "").trim();
            String countryCode = props.optString("countrycode", "").trim().toUpperCase(Locale.US);

            String cityName = !city.isEmpty() ? city : (!name.isEmpty() ? name : state);
            String primary = !name.isEmpty() ? name : cityName;
            String displayName = buildDisplayName(primary, state, countryName, cityName);
            if (displayName.isEmpty()) {
                continue;
            }

            addIfUnique(results, seenKeys, new OnlineLocationResult(
                    displayName,
                    cityName,
                    countryName,
                    countryCode,
                    latOpt.getAsDouble(),
                    lonOpt.getAsDouble()
            ));
        }
        return results;
    }

    private static OptionalDouble parseGeoJsonCoordinate(Object raw, double min, double max, boolean isLatitude) {
        if (raw instanceof Number) {
            double value = ((Number) raw).doubleValue();
            if (!Double.isFinite(value) || value < min || value > max) {
                return OptionalDouble.empty();
            }
            return OptionalDouble.of(value == 0.0 ? 0.0 : value);
        }
        if (raw == null) {
            return OptionalDouble.empty();
        }
        String text = String.valueOf(raw);
        return isLatitude ? CoordinatesValidator.parseLatitude(text) : CoordinatesValidator.parseLongitude(text);
    }

    private static String extractNominatimCity(JSONObject address, String rootName, String rawDisplayName) {
        if (address != null) {
            String[] keys = {"city", "town", "village", "municipality", "county", "state"};
            for (String key : keys) {
                String value = address.optString(key, "").trim();
                if (!value.isEmpty()) {
                    return value;
                }
            }
        }
        if (!rootName.isEmpty()) {
            return rootName;
        }
        if (!rawDisplayName.isEmpty()) {
            int commaIdx = rawDisplayName.indexOf(',');
            return (commaIdx > 0 ? rawDisplayName.substring(0, commaIdx) : rawDisplayName).trim();
        }
        return "";
    }

    private static String buildDisplayName(String primary, String state, String country, String fallback) {
        List<String> parts = new ArrayList<>();
        appendDistinct(parts, primary);
        appendDistinct(parts, state);
        appendDistinct(parts, country);
        if (!parts.isEmpty()) {
            return String.join(", ", parts);
        }
        return fallback != null ? fallback.trim() : "";
    }

    private static void appendDistinct(List<String> parts, String candidate) {
        if (candidate == null) {
            return;
        }
        String trimmed = candidate.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        for (String existing : parts) {
            if (existing.equalsIgnoreCase(trimmed)) {
                return;
            }
        }
        parts.add(trimmed);
    }

    private static void addIfUnique(List<OnlineLocationResult> results, Set<String> seenKeys, OnlineLocationResult candidate) {
        String key = candidate.getDisplayName().toLowerCase(Locale.US)
                + "|" + Math.round(candidate.getLatitude() * 1000.0)
                + "|" + Math.round(candidate.getLongitude() * 1000.0);
        if (seenKeys.add(key)) {
            results.add(candidate);
        }
    }

    private static String normalizeLang(String languageCode) {
        if (languageCode != null && languageCode.trim().toLowerCase(Locale.US).startsWith("ar")) {
            return "ar";
        }
        return "en";
    }
}
