package com.bayoumi.models.location;

import com.bayoumi.models.settings.Language;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.storage.LocationsDBManager;
import com.bayoumi.storage.repository.CountryRepository;
import com.bayoumi.util.Logger;

import java.sql.Connection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class Country {
    private String code;
    private String englishName;
    private String arabicName;
    private boolean summerTiming;

    public Country(String code, String englishName, String arabicName, boolean summerTiming) {
        this.code = code;
        this.englishName = englishName;
        this.arabicName = arabicName;
        this.summerTiming = summerTiming;
    }

    public static List<Country> getAll(String locale) {
        try {
            final Connection con = LocationsDBManager.getInstance().con;
            return new CountryRepository(() -> con).findAll(locale);
        } catch (Exception ex) {
            Logger.error(null, ex, Country.class.getName() + ".getAllData()");
        }
        return Collections.emptyList();
    }

    public static Country getCountryFromCodeOrName(String input) {
        try {
            final Connection con = LocationsDBManager.getInstance().con;
            return new CountryRepository(() -> con).findByCodeOrName(input);
        } catch (Exception ex) {
            Logger.error(null, ex, Country.class.getName() + ".getCountryFromCodeOrName()");
        }
        return null;
    }


    public static String getCountryNameFormCode(String code) {
        try {
            final Connection con = LocationsDBManager.getInstance().con;
            return new CountryRepository(() -> con).findDisplayNameByCode(code);
        } catch (Exception ex) {
            Logger.error(null, ex, Country.class.getName() + ".getCountryNameFormCode()");
        }
        return null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Country country = (Country) o;
        return summerTiming == country.summerTiming &&
                code.equals(country.code) &&
                Objects.equals(englishName, country.englishName) &&
                Objects.equals(arabicName, country.arabicName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, englishName, arabicName, summerTiming);
    }

    @Override
    public String toString() {
        return "Country{" +
                "code='" + code + '\'' +
                ", englishName='" + englishName + '\'' +
                ", arabicName='" + arabicName + '\'' +
                ", summerTiming=" + summerTiming +
                '}';
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getEnglishName() {
        return englishName;
    }

    public void setEnglishName(String englishName) {
        this.englishName = englishName;
    }

    public String getName() {
        if (Settings.getInstance().getLanguage().equals(Language.Arabic)) {
            return this.getArabicName() == null || this.getArabicName().equals("") ? this.getEnglishName() : this.getArabicName();
        }
        return this.getEnglishName();
    }

    public String getArabicName() {
        return arabicName;
    }

    public void setArabicName(String arabicName) {
        this.arabicName = arabicName;
    }

    public boolean isSummerTiming() {
        return summerTiming;
    }

    public void setSummerTiming(boolean summerTiming) {
        this.summerTiming = summerTiming;
    }

}
/*
CREATE TABLE "Countries" (
	"Code"	VARCHAR NOT NULL,
	"Continent_Code"	VARCHAR,
	"En_Name"	VARCHAR,
	"iso3"	VARCHAR,
	"Number"	VARCHAR,
	"En_Full_Name"	VARCHAR,
	"mazhab"	INTEGER,
	"way"	INTEGER,
	"dls"	INTEGER,
	"Ar_Name"	VARCHAR,
	"islamic"	INTEGER,
	PRIMARY KEY("Code")
)
* */
