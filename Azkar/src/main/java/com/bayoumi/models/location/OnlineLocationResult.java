package com.bayoumi.models.location;

import java.util.Locale;

public class OnlineLocationResult {
    private final String displayName;
    private final String cityName;
    private final String countryName;
    private final String countryCode;
    private final double latitude;
    private final double longitude;

    public OnlineLocationResult(String displayName,
                                String cityName,
                                String countryName,
                                String countryCode,
                                double latitude,
                                double longitude) {
        this.displayName = displayName != null ? displayName.trim() : "";
        this.cityName = cityName != null ? cityName.trim() : "";
        this.countryName = countryName != null ? countryName.trim() : "";
        this.countryCode = countryCode != null ? countryCode.trim().toUpperCase(Locale.US) : "";
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getCityName() {
        return cityName;
    }

    public String getCountryName() {
        return countryName;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public String getCoordinatesLabel() {
        return String.format(Locale.US, "%.4f, %.4f", latitude, longitude);
    }

    @Override
    public String toString() {
        return displayName;
    }
}
