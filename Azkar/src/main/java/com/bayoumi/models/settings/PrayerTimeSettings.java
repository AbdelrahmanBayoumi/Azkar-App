package com.bayoumi.models.settings;

import com.bayoumi.models.Muezzin;
import com.bayoumi.models.location.LocationSelectionMode;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.storage.repository.PrayerMethodRepository;
import com.bayoumi.storage.preferences.Preferences;
import com.bayoumi.storage.preferences.PreferencesType;
import com.bayoumi.util.Logger;
import javafx.util.StringConverter;

import java.sql.SQLException;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Observable;

public class PrayerTimeSettings extends Observable {

    private String country;
    private String city;
    private Method method;
    private int asrJuristic; // 0 for standard, 1 for Hanafi
    private boolean summerTiming;
    private double latitude;
    private double longitude;
    private String adhanAudio;
    private boolean isManualLocationSelected;
    private LocationSelectionMode locationSelectionMode;
    private int fajrAdjustment;
    private int sunriseAdjustment;
    private int dhuhrAdjustment;
    private int asrAdjustment;
    private int maghribAdjustment;
    private int ishaAdjustment;
    private boolean isPrayersReminderStopped;


    protected PrayerTimeSettings() {
        loadSettings();
    }

    private void loadSettings() {
        this.country = Preferences.getInstance().get(PreferencesType.COUNTRY);
        this.city = Preferences.getInstance().get(PreferencesType.CITY);
        this.method = Method.getMethodByID(Preferences.getInstance().getInt(PreferencesType.METHOD));
        this.asrJuristic = Preferences.getInstance().getInt(PreferencesType.ASR_JURISTIC);
        this.summerTiming = Preferences.getInstance().getBoolean(PreferencesType.SUMMER_TIMING);
        this.latitude = Preferences.getInstance().getDouble(PreferencesType.LATITUDE);
        this.longitude = Preferences.getInstance().getDouble(PreferencesType.LONGITUDE);
        this.adhanAudio = Preferences.getInstance().get(PreferencesType.ADHAN_AUDIO);
        this.isManualLocationSelected = Preferences.getInstance().getBoolean(PreferencesType.IS_MANUAL_LOCATION_SELECTED);
        this.locationSelectionMode = LocationSelectionMode.fromPreference(
                Preferences.getInstance().get(PreferencesType.LOCATION_SELECTION_MODE),
                this.isManualLocationSelected
        );
        this.fajrAdjustment = Preferences.getInstance().getInt(PreferencesType.FAJR_ADJUSTMENT);
        this.sunriseAdjustment = Preferences.getInstance().getInt(PreferencesType.SUNRISE_ADJUSTMENT);
        this.dhuhrAdjustment = Preferences.getInstance().getInt(PreferencesType.DHUHR_ADJUSTMENT);
        this.asrAdjustment = Preferences.getInstance().getInt(PreferencesType.ASR_ADJUSTMENT);
        this.maghribAdjustment = Preferences.getInstance().getInt(PreferencesType.MAGHRIB_ADJUSTMENT);
        this.ishaAdjustment = Preferences.getInstance().getInt(PreferencesType.ISHAA_ADJUSTMENT);
        this.isPrayersReminderStopped = Preferences.getInstance().getBoolean(PreferencesType.IS_PRAYERS_REMINDER_STOPPED);
    }

    public void handleNotifyObservers() {
        // fire change event to all listeners to update their values
        setChanged();
        notifyObservers();
    }

    /**
     * Atomically persists location mode, manual flag, optional country/city, and coordinates.
     * In-memory fields are updated only after the database transaction commits.
     */
    public void saveLocation(LocationSelectionMode mode, String country, String city,
                             double latitude, double longitude) throws SQLException {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)) {
            throw new IllegalArgumentException("Coordinates must be finite numbers");
        }
        final LocationSelectionMode resolvedMode = mode != null ? mode : LocationSelectionMode.CITY_LIST;
        final boolean manualFlag = resolvedMode.isManualFlag();

        final Map<PreferencesType, String> updates = new EnumMap<>(PreferencesType.class);
        updates.put(PreferencesType.LOCATION_SELECTION_MODE, resolvedMode.name());
        updates.put(PreferencesType.IS_MANUAL_LOCATION_SELECTED, String.valueOf(manualFlag));
        if (country != null) {
            updates.put(PreferencesType.COUNTRY, country);
        }
        if (city != null) {
            updates.put(PreferencesType.CITY, city);
        }
        updates.put(PreferencesType.LATITUDE, String.valueOf(latitude));
        updates.put(PreferencesType.LONGITUDE, String.valueOf(longitude));

        Preferences.getInstance().setAllOrThrow(updates);

        this.locationSelectionMode = resolvedMode;
        this.isManualLocationSelected = manualFlag;
        if (country != null) {
            this.country = country;
        }
        if (city != null) {
            this.city = city;
        }
        this.latitude = latitude;
        this.longitude = longitude;
        handleNotifyObservers();
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        // 1. set value to local variable
        this.country = country;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.COUNTRY, country);
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        // 1. set value to local variable
        this.city = city;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.CITY, city);
    }

    public boolean isSummerTiming() {
        return summerTiming;
    }

    public void setSummerTiming(boolean summerTiming) {
        // 1. set value to local variable
        this.summerTiming = summerTiming;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.SUMMER_TIMING, summerTiming + "");
    }

    public Method getMethod() {
        return method;
    }

    public void setMethod(Method method) {
        // 1. set value to local variable
        this.method = method;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.METHOD, String.valueOf(method.getId()));
    }

    public int getAsrJuristic() {
        return asrJuristic;
    }

    public void setAsrJuristic(int asrJuristic) {
        // 1. set value to local variable
        this.asrJuristic = asrJuristic;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.ASR_JURISTIC, asrJuristic + "");
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        // 1. set value to local variable
        this.latitude = latitude;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.LATITUDE, latitude + "");
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        // 1. set value to local variable
        this.longitude = longitude;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.LONGITUDE, longitude + "");
    }

    public String getAdhanAudio() {
        if (Muezzin.getAdhanFilesNames().contains(adhanAudio)) {
            return adhanAudio;
        }
        return "";
    }

    public void setAdhanAudio(String adhanAudio) {
        // 1. set value to local variable
        this.adhanAudio = adhanAudio;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.ADHAN_AUDIO, adhanAudio);
    }

    public boolean isPrayersReminderStopped() {
        return isPrayersReminderStopped;
    }

    public void setPrayersReminderStopped(boolean prayersReminderStopped) {
        // 1. set value to local variable
        isPrayersReminderStopped = prayersReminderStopped;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.IS_PRAYERS_REMINDER_STOPPED, prayersReminderStopped + "");
        handleNotifyObservers();
    }

    public boolean isManualLocationSelected() {
        return isManualLocationSelected;
    }

    public void setManualLocationSelected(boolean manualLocationSelected) {
        // 1. set value to local variable
        isManualLocationSelected = manualLocationSelected;
        // 2. save value to DB
        Preferences.getInstance().set(PreferencesType.IS_MANUAL_LOCATION_SELECTED, manualLocationSelected + "");
        // 3. keep locationSelectionMode in sync
        if (!manualLocationSelected) {
            this.locationSelectionMode = LocationSelectionMode.AUTO;
            Preferences.getInstance().set(PreferencesType.LOCATION_SELECTION_MODE, LocationSelectionMode.AUTO.name());
        } else if (this.locationSelectionMode == null || this.locationSelectionMode == LocationSelectionMode.AUTO) {
            this.locationSelectionMode = LocationSelectionMode.CITY_LIST;
            Preferences.getInstance().set(PreferencesType.LOCATION_SELECTION_MODE, LocationSelectionMode.CITY_LIST.name());
        }
    }

    public LocationSelectionMode getLocationSelectionMode() {
        return locationSelectionMode != null ? locationSelectionMode : LocationSelectionMode.CITY_LIST;
    }

    public void setLocationSelectionMode(LocationSelectionMode mode) {
        LocationSelectionMode resolved = mode != null ? mode : LocationSelectionMode.CITY_LIST;
        this.locationSelectionMode = resolved;
        Preferences.getInstance().set(PreferencesType.LOCATION_SELECTION_MODE, resolved.name());
        boolean manualFlag = resolved.isManualFlag();
        this.isManualLocationSelected = manualFlag;
        Preferences.getInstance().set(PreferencesType.IS_MANUAL_LOCATION_SELECTED, manualFlag + "");
    }

    public int getFajrAdjustment() {
        return fajrAdjustment;
    }

    public void setFajrAdjustment(int fajrAdjustment) {

        this.fajrAdjustment = fajrAdjustment;
        Preferences.getInstance().set(PreferencesType.FAJR_ADJUSTMENT, fajrAdjustment + "");
    }

    public int getSunriseAdjustment() {
        return sunriseAdjustment;
    }

    public void setSunriseAdjustment(int sunriseAdjustment) {

        this.sunriseAdjustment = sunriseAdjustment;
        Preferences.getInstance().set(PreferencesType.SUNRISE_ADJUSTMENT, sunriseAdjustment + "");
    }

    public int getDhuhrAdjustment() {
        return dhuhrAdjustment;
    }

    public void setDhuhrAdjustment(int dhuhrAdjustment) {

        this.dhuhrAdjustment = dhuhrAdjustment;
        Preferences.getInstance().set(PreferencesType.DHUHR_ADJUSTMENT, dhuhrAdjustment + "");
    }

    public int getAsrAdjustment() {
        return asrAdjustment;
    }

    public void setAsrAdjustment(int asrAdjustment) {

        this.asrAdjustment = asrAdjustment;
        Preferences.getInstance().set(PreferencesType.ASR_ADJUSTMENT, asrAdjustment + "");
    }

    public int getMaghribAdjustment() {
        return maghribAdjustment;
    }

    public void setMaghribAdjustment(int maghribAdjustment) {

        this.maghribAdjustment = maghribAdjustment;
        Preferences.getInstance().set(PreferencesType.MAGHRIB_ADJUSTMENT, maghribAdjustment + "");
    }

    public int getIshaAdjustment() {
        return ishaAdjustment;
    }

    public void setIshaAdjustment(int ishaAdjustment) {

        this.ishaAdjustment = ishaAdjustment;
        Preferences.getInstance().set(PreferencesType.ISHAA_ADJUSTMENT, ishaAdjustment + "");
    }

    @Override
    public String toString() {
        return "PrayerTimeSettings{" +
                "country='" + country + '\'' +
                ", city='" + city + '\'' +
                ", method=" + method +
                ", asrJuristic=" + asrJuristic +
                ", summerTiming=" + summerTiming +
                ", latitude=" + latitude +
                ", longitude=" + longitude +
                ", adhanAudio='" + adhanAudio + '\'' +
                ", isManualLocationSelected=" + isManualLocationSelected +
                ", locationSelectionMode=" + locationSelectionMode +
                ", fajrAdjustment=" + fajrAdjustment +
                ", sunriseAdjustment=" + sunriseAdjustment +
                ", asrAdjustment=" + asrAdjustment +
                ", maghribAdjustment=" + maghribAdjustment +
                ", ishaAdjustment=" + ishaAdjustment +
                ", isPrayersReminderStopped=" + isPrayersReminderStopped +
                '}';
    }

    public static class Method {
        private int id;
        private String arabicName;
        private String englishName;
        private String value;

        public Method(int id, String arabicName, String englishName, String value) {
            this.id = id;
            this.arabicName = arabicName;
            this.englishName = englishName;
            this.value = value;
        }

        public static StringConverter<Method> getStringConverter() {
            return new StringConverter<Method>() {
                @Override
                public String toString(Method object) {
                    if (Settings.getInstance().getLanguage().equals(Language.Arabic)) {
                        return object.getArabicName();
                    }
                    return object.getEnglishName();
                }

                @Override
                public Method fromString(String string) {
                    return Method.getMethodByValue(string);
                }
            };
        }

        public static Method getMethodByValue(String value) {
            try {
                return new PrayerMethodRepository(() -> DatabaseManager.getInstance().con).findByValue(value);
            } catch (Exception ex) {
                Logger.error(null, ex, Method.class.getName() + ".getMethodByValue()");
            }
            return null;
        }

        public static Method getMethodByID(int id) {
            try {
                return new PrayerMethodRepository(() -> DatabaseManager.getInstance().con).findById(id);
            } catch (Exception ex) {
                Logger.error(null, ex, Method.class.getName() + ".getMethodByID()");
            }
            return null;
        }

        public static List<Method> getListOfMethods() {
            try {
                return new PrayerMethodRepository(() -> DatabaseManager.getInstance().con).findAllWithValue();
            } catch (Exception ex) {
                Logger.error(null, ex, Method.class.getName() + ".getListOfMethods()");
            }
            return Collections.emptyList();
        }

        @Override
        public boolean equals(Object obj) {
            if (obj instanceof Method) {
                return this.getId() == ((Method) obj).getId();
            }
            return false;
        }

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getArabicName() {
            return arabicName;
        }

        public void setArabicName(String arabicName) {
            this.arabicName = arabicName;
        }

        public String getEnglishName() {
            return englishName;
        }

        public void setEnglishName(String englishName) {
            this.englishName = englishName;
        }

        public String getValue() {
            return value;
        }

        public void setValue(String value) {
            this.value = value;
        }

        @Override
        public String toString() {
            return "Method{" +
                    "id=" + id +
                    ", arabicName='" + arabicName + '\'' +
                    ", englishName='" + englishName + '\'' +
                    '}';
        }
    }
}
