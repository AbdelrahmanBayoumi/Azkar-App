package com.bayoumi.util.web;

import com.bayoumi.models.Query;
import com.bayoumi.util.Logger;
import com.fasterxml.jackson.core.type.TypeReference;
import kong.unirest.*;
import kong.unirest.json.JSONArray;
import kong.unirest.json.JSONObject;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.nio.file.StandardCopyOption;
import java.util.List;

public class WebUtilities {

    public static JSONObject getJsonResponse(final String END_POINT, Query... query) throws Exception {
        try {
            GetRequest getRequest = Unirest.get(END_POINT);
            for (Query q : query) {
                getRequest = getRequest.queryString(q.getKey(), q.getValue());
            }
            Logger.debug("URL: " + getRequest.getUrl());
            return new JSONObject(getRequest.asJson().getBody().toString());
        } catch (UnirestException ue) {
            throw new Exception("Network error or host unreachable: " + END_POINT, ue);
        } catch (Exception e) {
            throw new Exception("Invalid JSON or unexpected server response from: " + END_POINT, e);
        }
    }
    public static <T> List<T> getDeserializeResponse(final String END_POINT, TypeReference<List<T>> typeRef) throws Exception {
        try {
            GetRequest getRequest = Unirest.get(END_POINT);
            String json = getRequest.asString().getBody();
            ObjectMapper mapper = new ObjectMapper();
            return mapper.readValue(json, typeRef);
        } catch (UnirestException ue) {
            throw new Exception("Network error or host unreachable: " + END_POINT, ue);
        } catch (Exception e) {
            throw new Exception("Invalid JSON or unexpected server response from: " + END_POINT, e);
        }
    }

    public static File downloadFile(String url, String downloadedFilePath, ProgressMonitor progressMonitor) throws UnirestException {
        Unirest.config().cookieSpec("STANDARD");
        GetRequest getRequest = Unirest.get(url);
        if (progressMonitor != null) {
            getRequest = getRequest.downloadMonitor(progressMonitor);
        }
        return getRequest.asFile(downloadedFilePath, StandardCopyOption.REPLACE_EXISTING).getBody();
    }


    public static String getLatestVersion(String repoURL) {
        HttpResponse<String> response = Unirest.get(repoURL)
                .header("Accept", "application/vnd.github.v3+json")
                .asString();

        final String tagName = extractLatestVersion(response.getStatus(), response.getBody());
        if (tagName != null) {
            Logger.debug("[WebUtilities] getLatestVersion: " + tagName);
        } else {
            Logger.debug("[WebUtilities] getLatestVersion skipped: HTTP " + response.getStatus());
        }
        return tagName;
    }

    static String extractLatestVersion(int statusCode, String body) {
        if (statusCode != 200 || body == null) {
            return null;
        }
        String normalized = body.startsWith("\uFEFF") ? body.substring(1).trim() : body.trim();
        if (!normalized.startsWith("[")) {
            return null;
        }
        try {
            final JSONArray releases = new JSONArray(normalized);
            if (!releases.isEmpty()) {
                return releases.getJSONObject(0).getString("tag_name");
            }
        } catch (Exception e) {
            String preview = normalized.length() > 200 ? normalized.substring(0, 200) + "..." : normalized;
            Logger.error("Failed to parse releases res.body:" + preview, e, WebUtilities.class.getName() + ".getLatestVersion()");
        }
        return null;
    }
}
