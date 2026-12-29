package com.bayoumi.util.web;

import com.bayoumi.util.Constants;
import com.bayoumi.util.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

public class IpChecker {

    private static final List<String> DEFAULT_ENDPOINTS = Collections.unmodifiableList(Arrays.asList(
            "https://api.ipify.org",
            "https://checkip.amazonaws.com",
            "https://ifconfig.me/ip"
    ));

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1?\\d?\\d)$"
    );
    private static final Pattern IPV6_PATTERN = Pattern.compile("^[0-9a-fA-F:.]+$");

    interface IpFetcher {
        String fetch(String endpoint) throws IOException;
    }

    public static String getIp() throws IOException {
        return getIp(DEFAULT_ENDPOINTS, IpChecker::fetchFromUrl);
    }

    static String getIp(List<String> endpoints, IpFetcher fetcher) throws IOException {
        IOException lastError = null;
        for (String endpoint : endpoints) {
            try {
                String candidate = fetcher.fetch(endpoint);
                if (isValidIp(candidate)) {
                    return candidate.trim();
                }
                lastError = new IOException("Invalid IP response from " + endpoint);
                Logger.warn("Invalid IP response from " + endpoint + ", trying next provider.");
            } catch (IOException e) {
                lastError = e;
                Logger.warn("Failed to fetch IP from " + endpoint + ", trying next provider.", e);
            }
        }
        if (lastError != null) {
            throw lastError;
        }
        throw new IOException("No IP checker endpoints configured");
    }

    static boolean isValidIp(String value) {
        if (value == null) {
            return false;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.length() > 45) {
            return false;
        }
        if (IPV4_PATTERN.matcher(trimmed).matches()) {
            return true;
        }
        if (!trimmed.contains(":") || !IPV6_PATTERN.matcher(trimmed).matches()) {
            return false;
        }
        try {
            InetAddress.getByName("[" + trimmed + "]");
            return true;
        } catch (UnknownHostException e) {
            return false;
        }
    }

    private static String fetchFromUrl(String endpoint) throws IOException {
        final URL url = new URL(endpoint);
        final HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        try {
            conn.setConnectTimeout(5_000);
            conn.setReadTimeout(5_000);
            conn.setRequestProperty("User-Agent", "Azkar-Desktop/" + Constants.VERSION);
            final int status = conn.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("Server returned HTTP response code: " + status + " for URL: " + endpoint);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                return reader.readLine();
            }
        } finally {
            conn.disconnect();
        }
    }

}
