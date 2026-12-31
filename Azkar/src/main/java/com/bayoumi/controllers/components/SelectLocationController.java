package com.bayoumi.controllers.components;

import com.bayoumi.models.location.City;
import com.bayoumi.models.location.Country;
import com.bayoumi.models.location.LocationSelectionMode;
import com.bayoumi.models.location.OnlineLocationResult;
import com.bayoumi.models.settings.Language;
import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.models.settings.PrayerTimeSettings;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.concurrent.AppExecutors;
import com.bayoumi.util.gui.ComboBoxAutoComplete;
import com.bayoumi.util.location.CoordinatesValidator;
import com.bayoumi.util.prayertimes.PrayerTimesUtil;
import com.bayoumi.util.time.Utilities;
import com.bayoumi.util.web.IpChecker;
import com.bayoumi.util.web.LocationSearchService;
import com.bayoumi.util.web.LocationService;
import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXComboBox;
import com.jfoenix.controls.JFXTextField;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.net.URL;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicLong;

public class SelectLocationController implements Initializable {
    private static final String ERROR_STYLE_CLASS = "status-error";
    private static final String SUCCESS_STYLE_CLASS = "status-success";

    private PrayerTimeSettings prayerTimeSettings;
    private ResourceBundle bundle;
    private LocationSelectionMode currentMode = LocationSelectionMode.CITY_LIST;
    private final AtomicLong searchRequestId = new AtomicLong(0);
    private final AtomicLong autoLocationRequestId = new AtomicLong(0);
    private boolean updatingCoordinateFields = false;
    private boolean coordinatesDirty = false;
    private OnlineLocationResult selectedOnlineResult;

    @FXML
    private Label enterCountryAndCity, statusLabel, manualStatusLabel;
    @FXML
    private Label searchTitleLabel, searchStatusLabel;
    @FXML
    private Label coordinatesTitleLabel, coordinatesHintLabel, coordinatesStatusLabel;
    @FXML
    public JFXComboBox<Country> countries;
    @FXML
    public JFXComboBox<City> cities;
    @FXML
    public JFXTextField manualLongitude, manualLatitude, autoCountry, autoCity, autoLongitude, autoLatitude;
    @FXML
    public JFXTextField searchQueryField, searchSelectedPlace, searchLatitude, searchLongitude;
    @FXML
    public JFXTextField customLatitude, customLongitude;
    @FXML
    public JFXButton autoLocationButton, autoSelectButton, searchSelectButton, manualSelectButton, coordinatesSelectButton;
    @FXML
    public JFXButton searchLocationButton, applyCoordinatesButton;
    public JFXButton selectedButton;
    private ComboBoxAutoComplete<City> cityComboBoxAutoComplete;
    private ComboBoxAutoComplete<Country> countryComboBoxAutoComplete;
    @FXML
    private VBox locationRoot, manualContainer, autoContainer, searchContainer, coordinatesContainer;
    private LocationSearchPopup searchResultsPopup;

    public void setData() {
        updateBundle(LanguageBundle.getInstance().getResourceBundle());
        final LocationSelectionMode savedMode = prayerTimeSettings.getLocationSelectionMode();

        resetAsyncRequests();
        resetTransientUi();
        initAutoFields(savedMode);
        initSearchFields(savedMode);
        initCountriesAndCities();
        syncCustomCoordinateFieldsFromSettings();
        showModeContainer(savedMode);
    }

    private void resetAsyncRequests() {
        // Increment request IDs so in-flight callbacks from before reopening are ignored
        searchRequestId.incrementAndGet();
        searchLocationButton.setDisable(false);
        autoLocationRequestId.incrementAndGet();
        setAutoControlsDisabled(false);
    }

    private void resetTransientUi() {
        statusLabel.setVisible(false);
        hideManualStatus();
        hideSearchStatus();
        hideSearchResults();
        coordinatesStatusLabel.setVisible(false);
        searchQueryField.clear();
    }

    private void initAutoFields(LocationSelectionMode savedMode) {
        if (savedMode == LocationSelectionMode.AUTO) {
            autoCountry.setText(prayerTimeSettings.getCountry());
            autoCity.setText(prayerTimeSettings.getCity());
            autoLatitude.setText(CoordinatesValidator.formatCoordinate(prayerTimeSettings.getLatitude()));
            autoLongitude.setText(CoordinatesValidator.formatCoordinate(prayerTimeSettings.getLongitude()));
        } else {
            clearAutoFields();
        }
    }

    private void clearAutoFields() {
        autoCountry.clear();
        autoCity.clear();
        autoLatitude.clear();
        autoLongitude.clear();
    }

    private void initSearchFields(LocationSelectionMode savedMode) {
        if (savedMode != LocationSelectionMode.ONLINE_SEARCH) {
            clearSearchFields();
            return;
        }
        String savedCountry = prayerTimeSettings.getCountry() != null ? prayerTimeSettings.getCountry().trim() : "";
        String savedCity = prayerTimeSettings.getCity() != null ? prayerTimeSettings.getCity().trim() : "";
        double savedLatitude = prayerTimeSettings.getLatitude();
        double savedLongitude = prayerTimeSettings.getLongitude();
        String displayName = formatSavedPlaceName(savedCity, savedCountry);
        String countryCode = savedCountry.length() == 2 ? savedCountry : "";
        String countryName = savedCountry.length() == 2 ? "" : savedCountry;
        selectedOnlineResult = new OnlineLocationResult(
                displayName,
                savedCity,
                countryName,
                countryCode,
                savedLatitude,
                savedLongitude
        );
        searchSelectedPlace.setText(displayName);
        searchLatitude.setText(CoordinatesValidator.formatCoordinate(savedLatitude));
        searchLongitude.setText(CoordinatesValidator.formatCoordinate(savedLongitude));
    }

    private void clearSearchFields() {
        selectedOnlineResult = null;
        searchSelectedPlace.clear();
        searchLatitude.clear();
        searchLongitude.clear();
    }

    private void updateBundle(ResourceBundle bundle) {
        this.bundle = bundle;
        NodeOrientation orientation = NodeOrientation.valueOf(Utility.toUTF(bundle.getString("dir")));
        locationRoot.setNodeOrientation(orientation);

        countries.setPromptText(Utility.toUTF(bundle.getString("country")));
        cities.setPromptText(Utility.toUTF(bundle.getString("city")));
        manualLongitude.setPromptText(Utility.toUTF(bundle.getString("longitude")));
        manualLatitude.setPromptText(Utility.toUTF(bundle.getString("latitude")));
        autoCountry.setPromptText(Utility.toUTF(bundle.getString("country")));
        autoCity.setPromptText(Utility.toUTF(bundle.getString("city")));
        autoLongitude.setPromptText(Utility.toUTF(bundle.getString("longitude")));
        autoLatitude.setPromptText(Utility.toUTF(bundle.getString("latitude")));
        autoLocationButton.setText(Utility.toUTF(bundle.getString("autoLocate")));
        enterCountryAndCity.setText(Utility.toUTF(bundle.getString("enterCountryAndCity")));

        autoSelectButton.setText(Utility.toUTF(bundle.getString("location.tab.auto")));
        searchSelectButton.setText(Utility.toUTF(bundle.getString("location.tab.search")));
        manualSelectButton.setText(Utility.toUTF(bundle.getString("location.tab.cityList")));
        coordinatesSelectButton.setText(Utility.toUTF(bundle.getString("location.tab.coordinates")));

        searchTitleLabel.setText(Utility.toUTF(bundle.getString("location.search.title")));
        searchQueryField.setPromptText(Utility.toUTF(bundle.getString("location.search.prompt")));
        searchLocationButton.setText(Utility.toUTF(bundle.getString("location.search.button")));
        searchSelectedPlace.setPromptText(Utility.toUTF(bundle.getString("location.search.selectedPlace")));
        searchLatitude.setPromptText(Utility.toUTF(bundle.getString("latitude")));
        searchLongitude.setPromptText(Utility.toUTF(bundle.getString("longitude")));

        coordinatesTitleLabel.setText(Utility.toUTF(bundle.getString("location.coordinates.title")));
        customLatitude.setPromptText(Utility.toUTF(bundle.getString("latitude")));
        customLongitude.setPromptText(Utility.toUTF(bundle.getString("longitude")));
        coordinatesHintLabel.setText(Utility.toUTF(bundle.getString("location.coordinates.hint")));
        applyCoordinatesButton.setText(Utility.toUTF(bundle.getString("location.coordinates.apply")));
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        LanguageBundle.getInstance().addObserver((o, arg) -> updateBundle(LanguageBundle.getInstance().getResourceBundle()));
        prayerTimeSettings = Settings.getInstance().getPrayerTimeSettings();
        statusLabel.setVisible(false);
        countryComboBoxAutoComplete = new ComboBoxAutoComplete<>(countries);
        cityComboBoxAutoComplete = new ComboBoxAutoComplete<>(cities);

        initComboBoxConverters();
        initSearchResultsList();
        initCoordinateFieldListeners();
    }

    private void initComboBoxConverters() {
        countries.setConverter(new StringConverter<Country>() {
            @Override
            public String toString(Country object) {
                if (Settings.getInstance().getLanguage().equals(Language.Arabic)) {
                    return object != null ? object.getArabicName() : "";
                }
                return object != null ? object.getEnglishName() : "";
            }

            @Override
            public Country fromString(String string) {
                if (Settings.getInstance().getLanguage().equals(Language.Arabic)) {
                    return countries.getItems().stream().filter(object ->
                            object.getArabicName().equals(string)).findFirst().orElse(null);
                }
                return countries.getItems().stream().filter(object ->
                        object.getEnglishName().equals(string)).findFirst().orElse(null);
            }
        });
        cities.setConverter(new StringConverter<City>() {
            @Override
            public String toString(City object) {
                if (object == null) {
                    return "";
                }
                if (Settings.getInstance().getLanguage().equals(Language.Arabic)) {
                    if (object.getArabicName() == null || object.getArabicName().trim().isEmpty()) {
                        return object.getEnglishName();
                    }
                    return object.getArabicName();
                }
                return object.getEnglishName();
            }

            @Override
            public City fromString(String string) {
                return null;
            }
        });
    }

    private void initSearchResultsList() {
        searchResultsPopup = new LocationSearchPopup(this::selectOnlineResult);
        searchQueryField.textProperty().addListener((obs, oldVal, newVal) -> cancelPendingSearch());
        searchQueryField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.DOWN && searchResultsPopup.isShowing()) {
                searchResultsPopup.focusFirstItem();
                event.consume();
            } else if (event.getCode() == KeyCode.ESCAPE && searchResultsPopup.isShowing()) {
                hideSearchResults();
                event.consume();
            }
        });
    }

    private void cancelPendingSearch() {
        searchRequestId.incrementAndGet();
        searchLocationButton.setDisable(false);
        hideSearchResults();
        hideSearchStatus();
    }

    private void initCoordinateFieldListeners() {
        customLatitude.textProperty().addListener((obs, oldVal, newVal) -> handleCoordinateInputChange(customLatitude, newVal));
        customLongitude.textProperty().addListener((obs, oldVal, newVal) -> handleCoordinateInputChange(customLongitude, newVal));
    }

    private void handleCoordinateInputChange(JFXTextField sourceField, String newVal) {
        if (updatingCoordinateFields) {
            return;
        }
        coordinatesDirty = true;
        coordinatesStatusLabel.setVisible(false);
        Optional<double[]> pair = CoordinatesValidator.parseCoordinatePair(newVal);
        if (pair.isPresent()) {
            double[] values = pair.get();
            Platform.runLater(() -> {
                if (coordinatesDirty && newVal.equals(sourceField.getText())) {
                    setCoordinateFieldsText(
                            CoordinatesValidator.formatCoordinate(values[0]),
                            CoordinatesValidator.formatCoordinate(values[1])
                    );
                }
            });
        }
    }

    private void syncCustomCoordinateFieldsFromSettings() {
        setCoordinateFieldsText(
                CoordinatesValidator.formatCoordinate(prayerTimeSettings.getLatitude()),
                CoordinatesValidator.formatCoordinate(prayerTimeSettings.getLongitude())
        );
        coordinatesDirty = false;
        coordinatesStatusLabel.setVisible(false);
    }

    private void setCoordinateFieldsText(String latText, String lonText) {
        updatingCoordinateFields = true;
        try {
            customLatitude.setText(latText);
            customLongitude.setText(lonText);
        } finally {
            updatingCoordinateFields = false;
        }
    }

    private void initCountriesAndCities() {
        cities.setOnAction(null);
        initCountries();
        initCities();
        cities.setOnAction((e) -> onManualLocationUpdate());
    }

    private void initCountries() {
        countries.setOnAction(null);
        final String local = Settings.getInstance().getLanguage().getLocale();
        countries.getItems().setAll(Country.getAll(local));
        countryComboBoxAutoComplete.setItems(countries.getItems());
        Country countryFormCode = Country.getCountryFromCodeOrName(prayerTimeSettings.getCountry());
        if (countryFormCode != null) {
            countries.setValue(countryFormCode);
        } else if (!countries.getItems().isEmpty()) {
            countries.setValue(countries.getItems().get(0));
        }
        countries.setOnAction((e) -> changeCountry(e, false));
    }

    private void changeCountry(ActionEvent event, boolean isInit) {
        cities.setOnAction(null);
        cities.getItems().clear();
        if (countries.getValue() != null) {
            cities.getItems().setAll(City.getCitiesInCountry(countries.getValue().getCode()));
            cityComboBoxAutoComplete.setItems(cities.getItems());
        }
        if (!cities.getItems().isEmpty() && event != null) {
            setCityComboBoxValue(cities.getItems().get(0));
        }
        if (!isInit) {
            onManualLocationUpdate();
        }
        if (event != null) {
            cities.setOnAction((e) -> onManualLocationUpdate());
        }
    }

    private void initCities() {
        if (!countries.getItems().isEmpty()) {
            changeCountry(null, true);
        }
        String countryCode = countries.getValue() != null ? countries.getValue().getCode() : prayerTimeSettings.getCountry();
        City cityFromEngName = City.getCityFromEngName(prayerTimeSettings.getCity(), countryCode);
        if (cityFromEngName != null) {
            setCityComboBoxValue(cityFromEngName);
        } else if (!cities.getItems().isEmpty()) {
            setCityComboBoxValue(cities.getItems().get(0));
        }
    }

    private void setCityComboBoxValue(City city) {
        if (city != null) {
            cities.setValue(city);
            manualLatitude.setText(CoordinatesValidator.formatCoordinate(city.getLatitude()));
            manualLongitude.setText(CoordinatesValidator.formatCoordinate(city.getLongitude()));
        }
    }

    @FXML
    private void getAutoLocation() {
        final long requestId = autoLocationRequestId.incrementAndGet();
        setAutoControlsDisabled(true);
        statusLabel.setVisible(true);
        statusLabel.setText(Utility.toUTF(bundle.getString("loading")) + "...");
        applyStatusClass(statusLabel, SUCCESS_STYLE_CLASS);
        final boolean submitted = AppExecutors.submitIo(() -> {
            try {
                City city = LocationService.getCity(IpChecker.getIp());
                Logger.debug("LocationService.getCity(IP): " + city);
                Platform.runLater(() -> {
                    if (requestId != autoLocationRequestId.get()) {
                        return;
                    }
                    autoCountry.setText(city.getCountryName());
                    autoCity.setText(city.getEnglishName());
                    autoLatitude.setText(CoordinatesValidator.formatCoordinate(city.getLatitude()));
                    autoLongitude.setText(CoordinatesValidator.formatCoordinate(city.getLongitude()));
                    statusLabel.setVisible(false);
                    if (currentMode == LocationSelectionMode.AUTO && isWindowShowing()) {
                        onAutoLocationUpdate();
                    }
                });
            } catch (Exception ex) {
                if (LocationService.isNetworkFailure(ex)) {
                    Logger.warn("Auto location lookup failed due to network error", ex);
                } else {
                    Logger.error(null, ex, getClass().getName() + ".getAutoLocation()");
                }
                Platform.runLater(() -> {
                    if (requestId != autoLocationRequestId.get()) {
                        return;
                    }
                    statusLabel.setVisible(true);
                    statusLabel.setText(Utility.toUTF(bundle.getString("autoSelectionError")));
                    applyStatusClass(statusLabel, ERROR_STYLE_CLASS);
                });
            } finally {
                Platform.runLater(() -> {
                    if (requestId == autoLocationRequestId.get()) {
                        setAutoControlsDisabled(false);
                    }
                });
            }
        });
        if (!submitted) {
            setAutoControlsDisabled(false);
        }
    }

    private boolean isWindowShowing() {
        return locationRoot.getScene() != null
                && locationRoot.getScene().getWindow() != null
                && locationRoot.getScene().getWindow().isShowing();
    }

    private void setAutoControlsDisabled(boolean disabled) {
        countries.setDisable(disabled);
        cities.setDisable(disabled);
        manualLatitude.setDisable(disabled);
        manualLongitude.setDisable(disabled);
        autoLocationButton.setDisable(disabled);
    }

    @FXML
    private void onSearchLocation() {
        if (searchLocationButton.isDisable()) {
            return;
        }
        String query = searchQueryField.getText() != null ? searchQueryField.getText().trim() : "";
        if (query.length() < 2) {
            cancelPendingSearch();
            showSearchError(Utility.toUTF(bundle.getString("location.search.minChars")));
            return;
        }

        final long requestId = searchRequestId.incrementAndGet();
        searchLocationButton.setDisable(true);
        hideSearchResults();
        showSearchSuccess(Utility.toUTF(bundle.getString("location.search.searching")));

        String lang = Settings.getInstance().getLanguage().getLocale();
        final boolean submitted = AppExecutors.submitIo(() -> {
            try {
                List<OnlineLocationResult> results = LocationSearchService.search(query, lang);
                Platform.runLater(() -> {
                    if (requestId != searchRequestId.get()) {
                        return;
                    }
                    searchLocationButton.setDisable(false);
                    if (currentMode != LocationSelectionMode.ONLINE_SEARCH || !isWindowShowing()) {
                        return;
                    }
                    if (results.isEmpty()) {
                        hideSearchResults();
                        showSearchError(Utility.toUTF(bundle.getString("location.search.noResults")));
                    } else {
                        hideSearchStatus();
                        searchResultsPopup.show(searchQueryField, results, locationRoot.getEffectiveNodeOrientation());
                    }
                });
            } catch (Exception ex) {
                if (LocationService.isNetworkFailure(ex)) {
                    Logger.warn("Online location search failed due to network error", ex);
                } else {
                    Logger.error(null, ex, getClass().getName() + ".onSearchLocation()");
                }
                Platform.runLater(() -> {
                    if (requestId != searchRequestId.get()) {
                        return;
                    }
                    searchLocationButton.setDisable(false);
                    hideSearchResults();
                    showSearchError(Utility.toUTF(bundle.getString("location.search.error")));
                });
            }
        });
        if (!submitted) {
            searchLocationButton.setDisable(false);
        }
    }

    private void selectOnlineResult(OnlineLocationResult result) {
        if (result == null) {
            return;
        }
        hideSearchResults();
        if (!PrayerTimesUtil.areCoordinatesSupported(prayerTimeSettings, result.getLatitude(), result.getLongitude(), Utilities.getCurrentDate())) {
            showSearchError(Utility.toUTF(bundle.getString("location.coordinates.unsupported")));
            return;
        }
        selectedOnlineResult = result;
        searchSelectedPlace.setText(result.getDisplayName());
        searchLatitude.setText(CoordinatesValidator.formatCoordinate(result.getLatitude()));
        searchLongitude.setText(CoordinatesValidator.formatCoordinate(result.getLongitude()));

        if (onSearchSelectionUpdate()) {
            showSearchSuccess(Utility.toUTF(bundle.getString("location.search.saved")));
        }
    }

    private boolean onSearchSelectionUpdate() {
        if (selectedOnlineResult == null) {
            return false;
        }
        String countryValue = !selectedOnlineResult.getCountryCode().isEmpty()
                ? selectedOnlineResult.getCountryCode()
                : selectedOnlineResult.getCountryName();
        String cityValue = !selectedOnlineResult.getCityName().isEmpty()
                ? selectedOnlineResult.getCityName()
                : selectedOnlineResult.getDisplayName();
        try {
            prayerTimeSettings.saveLocation(
                    LocationSelectionMode.ONLINE_SEARCH,
                    countryValue,
                    cityValue,
                    selectedOnlineResult.getLatitude(),
                    selectedOnlineResult.getLongitude()
            );
            syncCustomCoordinateFieldsFromSettings();
            return true;
        } catch (Exception ex) {
            Logger.error("Failed to save online search location", ex, getClass().getName() + ".onSearchSelectionUpdate()");
            showSearchError(Utility.toUTF(bundle.getString("location.save.error")));
            return false;
        }
    }

    @FXML
    private void onApplyCustomCoordinates() {
        applyCustomCoordinatesWithFeedback();
    }

    private boolean applyCustomCoordinatesWithFeedback() {
        String errorKey = saveCustomCoordinates();
        if (errorKey == null) {
            showCoordinatesSuccess(Utility.toUTF(bundle.getString("location.coordinates.saved")));
            return true;
        }
        showCoordinatesError(Utility.toUTF(bundle.getString(errorKey)));
        return false;
    }

    private void applyCustomCoordinatesSilently() {
        saveCustomCoordinates();
    }

    private String saveCustomCoordinates() {
        OptionalDouble latOpt = CoordinatesValidator.parseLatitude(customLatitude.getText());
        OptionalDouble lonOpt = CoordinatesValidator.parseLongitude(customLongitude.getText());
        if (!latOpt.isPresent() || !lonOpt.isPresent()) {
            return "location.coordinates.invalid";
        }
        double lat = latOpt.getAsDouble();
        double lon = lonOpt.getAsDouble();
        if (!PrayerTimesUtil.areCoordinatesSupported(prayerTimeSettings, lat, lon, Utilities.getCurrentDate())) {
            return "location.coordinates.unsupported";
        }
        if (!persistValidCoordinates(lat, lon)) {
            return "location.save.error";
        }
        return null;
    }

    private boolean persistValidCoordinates(double lat, double lon) {
        try {
            prayerTimeSettings.saveLocation(LocationSelectionMode.COORDINATES, null, null, lat, lon);
            setCoordinateFieldsText(
                    CoordinatesValidator.formatCoordinate(lat),
                    CoordinatesValidator.formatCoordinate(lon)
            );
            coordinatesDirty = false;
            return true;
        } catch (Exception ex) {
            Logger.error("Failed to save custom coordinates", ex, getClass().getName() + ".persistValidCoordinates()");
            showCoordinatesError(Utility.toUTF(bundle.getString("location.save.error")));
            return false;
        }
    }

    @FXML
    private void autoSelect(ActionEvent event) {
        selectTabMode(LocationSelectionMode.AUTO, autoSelectButton, event);
    }

    @FXML
    private void searchSelect(ActionEvent event) {
        selectTabMode(LocationSelectionMode.ONLINE_SEARCH, searchSelectButton, event);
    }

    @FXML
    private void manualSelect(ActionEvent event) {
        selectTabMode(LocationSelectionMode.CITY_LIST, manualSelectButton, event);
    }

    @FXML
    private void coordinatesSelect(ActionEvent event) {
        selectTabMode(LocationSelectionMode.COORDINATES, coordinatesSelectButton, event);
    }

    private void selectTabMode(LocationSelectionMode mode, JFXButton button, ActionEvent event) {
        if (selectedButton != null && selectedButton.equals(button)) {
            return;
        }
        if (event != null) {
            activateAndPersistMode(mode);
        } else {
            showModeContainer(mode);
        }
    }

    private void activateAndPersistMode(LocationSelectionMode mode) {
        showModeContainer(mode);
        persistCurrentModeSelection();
    }

    private void showModeContainer(LocationSelectionMode mode) {
        currentMode = mode != null ? mode : LocationSelectionMode.CITY_LIST;

        setContainerVisible(autoContainer, currentMode == LocationSelectionMode.AUTO);
        setContainerVisible(searchContainer, currentMode == LocationSelectionMode.ONLINE_SEARCH);
        setContainerVisible(manualContainer, currentMode == LocationSelectionMode.CITY_LIST);
        setContainerVisible(coordinatesContainer, currentMode == LocationSelectionMode.COORDINATES);

        if (currentMode != LocationSelectionMode.ONLINE_SEARCH) {
            cancelPendingSearch();
        }
        if (currentMode == LocationSelectionMode.COORDINATES && !coordinatesDirty) {
            syncCustomCoordinateFieldsFromSettings();
        }

        toggleSelectButtonStyle(getButtonForMode(currentMode));
    }

    private JFXButton getButtonForMode(LocationSelectionMode mode) {
        switch (mode) {
            case AUTO:
                return autoSelectButton;
            case ONLINE_SEARCH:
                return searchSelectButton;
            case COORDINATES:
                return coordinatesSelectButton;
            case CITY_LIST:
            default:
                return manualSelectButton;
        }
    }

    private void persistCurrentModeSelection() {
        switch (currentMode) {
            case AUTO:
                onAutoLocationUpdate();
                break;
            case ONLINE_SEARCH:
                if (isSearchSelectionValid()) {
                    onSearchSelectionUpdate();
                }
                break;
            case COORDINATES:
                break;
            case CITY_LIST:
            default:
                onManualLocationUpdate();
                break;
        }
    }

    private void setContainerVisible(VBox container, boolean visible) {
        container.setVisible(visible);
        container.setManaged(visible);
    }

    static boolean hasValidManualSelection(Country country, City city) {
        return country != null && city != null;
    }

    @FXML
    private void onManualLocationUpdate() {
        persistManualLocation();
    }

    private boolean persistManualLocation() {
        if (!hasValidManualSelection(countries.getValue(), cities.getValue())) {
            return false;
        }
        hideManualStatus();
        String formattedLat = CoordinatesValidator.formatCoordinate(cities.getValue().getLatitude());
        String formattedLon = CoordinatesValidator.formatCoordinate(cities.getValue().getLongitude());
        try {
            prayerTimeSettings.saveLocation(
                    LocationSelectionMode.CITY_LIST,
                    countries.getValue().getCode(),
                    cities.getValue().getEnglishName(),
                    Double.parseDouble(formattedLat),
                    Double.parseDouble(formattedLon)
            );
            manualLatitude.setText(formattedLat);
            manualLongitude.setText(formattedLon);
            syncCustomCoordinateFieldsFromSettings();
            return true;
        } catch (Exception ex) {
            Logger.error("Failed to save manual location", ex, getClass().getName() + ".persistManualLocation()");
            showManualError(Utility.toUTF(bundle.getString("location.save.error")));
            return false;
        }
    }

    private boolean onAutoLocationUpdate() {
        if (!isAutoDetectionValid()) {
            return false;
        }
        try {
            prayerTimeSettings.saveLocation(
                    LocationSelectionMode.AUTO,
                    autoCountry.getText(),
                    autoCity.getText(),
                    Double.parseDouble(autoLatitude.getText()),
                    Double.parseDouble(autoLongitude.getText())
            );
            syncCustomCoordinateFieldsFromSettings();
            return true;
        } catch (Exception ex) {
            Logger.error("Failed to save auto location", ex, getClass().getName() + ".onAutoLocationUpdate()");
            statusLabel.setVisible(true);
            statusLabel.setText(Utility.toUTF(bundle.getString("location.save.error")));
            applyStatusClass(statusLabel, ERROR_STYLE_CLASS);
            return false;
        }
    }

    public boolean saveSelectedLocation() {
        switch (currentMode) {
            case COORDINATES:
                return applyCustomCoordinatesWithFeedback();
            case ONLINE_SEARCH:
                if (isSearchSelectionValid()) {
                    return onSearchSelectionUpdate();
                }
                showSearchError(Utility.toUTF(bundle.getString("location.search.selectFirst")));
                return false;
            case AUTO:
                if (isAutoDetectionValid()) {
                    return onAutoLocationUpdate();
                }
                if (hasValidManualSelection(countries.getValue(), cities.getValue())) {
                    return persistManualLocation();
                }
                statusLabel.setText(Utility.toUTF(bundle.getString("location.cityList.selectFirst")));
                applyStatusClass(statusLabel, ERROR_STYLE_CLASS);
                statusLabel.setVisible(true);
                return false;
            case CITY_LIST:
            default:
                if (!hasValidManualSelection(countries.getValue(), cities.getValue())) {
                    showManualError(Utility.toUTF(bundle.getString("location.cityList.selectFirst")));
                    return false;
                }
                return persistManualLocation();
        }
    }

    public void commitPendingChangesIfValid() {
        if (currentMode == LocationSelectionMode.COORDINATES && coordinatesDirty) {
            applyCustomCoordinatesSilently();
        }
    }

    private void toggleSelectButtonStyle(JFXButton newButton) {
        if (selectedButton != null) {
            selectedButton.getStyleClass().remove("primary-button");
        }
        selectedButton = newButton;
        if (selectedButton != null && !selectedButton.getStyleClass().contains("primary-button")) {
            selectedButton.getStyleClass().add("primary-button");
        }
    }

    private void applyStatusClass(Label label, String styleClass) {
        label.getStyleClass().removeAll(ERROR_STYLE_CLASS, SUCCESS_STYLE_CLASS);
        label.getStyleClass().add(styleClass);
    }

    private void showSearchError(String text) {
        showSearchStatus(text, ERROR_STYLE_CLASS);
    }

    private void showSearchSuccess(String text) {
        showSearchStatus(text, SUCCESS_STYLE_CLASS);
    }

    private void showSearchStatus(String text, String styleClass) {
        searchStatusLabel.setText(text);
        applyStatusClass(searchStatusLabel, styleClass);
        searchStatusLabel.setManaged(true);
        searchStatusLabel.setVisible(true);
    }

    private void showCoordinatesError(String text) {
        showCoordinatesStatus(text, ERROR_STYLE_CLASS);
    }

    private void showCoordinatesSuccess(String text) {
        showCoordinatesStatus(text, SUCCESS_STYLE_CLASS);
    }

    private void showCoordinatesStatus(String text, String styleClass) {
        coordinatesStatusLabel.setText(text);
        applyStatusClass(coordinatesStatusLabel, styleClass);
        coordinatesStatusLabel.setVisible(true);
    }

    private void showManualError(String text) {
        manualStatusLabel.setText(text);
        applyStatusClass(manualStatusLabel, ERROR_STYLE_CLASS);
        manualStatusLabel.setVisible(true);
        manualStatusLabel.setManaged(true);
    }

    private void hideManualStatus() {
        manualStatusLabel.setText("");
        manualStatusLabel.setVisible(false);
        manualStatusLabel.setManaged(false);
    }

    private void hideSearchStatus() {
        searchStatusLabel.setText("");
        searchStatusLabel.setVisible(false);
        searchStatusLabel.setManaged(false);
    }

    private void hideSearchResults() {
        if (searchResultsPopup != null) {
            searchResultsPopup.hide();
        }
    }

    private String formatSavedPlaceName(String city, String country) {
        String cleanCity = city != null ? city.trim() : "";
        String cleanCountry = country != null ? country.trim() : "";
        String resolvedCountry = cleanCountry;
        if (cleanCountry.length() == 2) {
            Country match = Country.getCountryFromCodeOrName(cleanCountry);
            if (match != null) {
                resolvedCountry = match.getName();
            }
        }
        if (!cleanCity.isEmpty() && !resolvedCountry.isEmpty() && !cleanCity.equalsIgnoreCase(resolvedCountry)) {
            return cleanCity + ", " + resolvedCountry;
        }
        return !cleanCity.isEmpty() ? cleanCity : resolvedCountry;
    }

    public boolean isSearchSelectionValid() {
        return selectedOnlineResult != null;
    }

    public boolean isAutoDetectionValid() {
        return !autoCountry.getText().trim().isEmpty()
                && !autoCity.getText().trim().isEmpty()
                && !autoLatitude.getText().trim().isEmpty()
                && !autoLongitude.getText().trim().isEmpty();
    }
}
