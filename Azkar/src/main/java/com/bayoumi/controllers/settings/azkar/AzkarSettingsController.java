package com.bayoumi.controllers.settings.azkar;

import com.bayoumi.controllers.settings.SettingsInterface;
import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.models.settings.*;
import com.bayoumi.services.statistics.StatisticsService;
import com.bayoumi.storage.statistics.StatisticsType;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.audio.AudioPlayer;
import com.bayoumi.util.gui.*;
import com.bayoumi.util.gui.load.Loader;
import com.bayoumi.util.gui.load.LoaderComponent;
import com.bayoumi.util.gui.load.Locations;
import com.bayoumi.util.gui.notfication.Notification;
import com.bayoumi.util.gui.notfication.NotificationAudio;
import com.bayoumi.util.gui.notfication.NotificationContent;
import com.bayoumi.util.time.ArabicNumeralDiscrimination;
import com.jfoenix.controls.*;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIconView;
import de.jensd.fx.glyphs.octicons.OctIcon;
import de.jensd.fx.glyphs.octicons.OctIconView;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.net.URL;
import java.util.Objects;
import java.util.Random;
import java.util.ResourceBundle;

public class AzkarSettingsController implements Initializable, SettingsInterface {

    private ResourceBundle bundle;
    private FontAwesomeIconView pauseIcon;
    private FontAwesomeIconView playIcon;
    private AzkarSettings azkarSettings;
    private NotificationSettings notificationSettings;
    private JFXButton currentFrequency;
    private AudioPlayer audioPlayer;
    private double previousValue = 50;
    private boolean isMuted = false;
    @FXML
    private ScrollPane scrollPane;
    @FXML
    private VBox root, periodBox;
    @FXML
    private JFXComboBox<Pos> posComboBox;
    @FXML
    private JFXButton highFrequency, midFrequency, lowFrequency, rearFrequency;
    @FXML
    private Spinner<Integer> azkarPeriod, azkarPeriod_hour, morningAzkarTimeSpinner, nightAzkarTimeSpinner, azkarDuration;
    @FXML
    private JFXCheckBox stopAzkar;
    @FXML
    private JFXComboBox<String> azkarAlarmComboBox;
    @FXML
    private JFXButton playButton, showZekrButton, goToAzkarDBButton, notificationColorButton;
    @FXML
    private OctIconView volume;
    @FXML
    private JFXSlider volumeSlider;
    @FXML
    private HBox volumeBox, azkarDurationBox;
    @FXML
    private JFXToggleButton morningAzkarTimeToggle, nightAzkarTimeToggle;
    @FXML
    private Label minPlurality, hourPlurality, choosePeriod, zakrAppearEvery, theSoundAndLocationOfTheAlertForAzkar,
            morningAndNightAzkarTitle, reminderOfMorningAzkarLabel, afterFajrPrayerLabel, reminderOfNightAzkarLabel,
            afterAsrPrayerLabel, minuteLabelForMorningAzkar, minuteLabelForNightAzkar, secondPlurality, zekrDurationEvery;


    public void updateBundle(ResourceBundle bundle) {
        this.bundle = bundle;
        hourPlurality.setText(Utility.toUTF(bundle.getString("oneHour")));
        minPlurality.setText(Utility.toUTF(bundle.getString("oneMinute")));
        choosePeriod.setText(Utility.toUTF(bundle.getString("settings.azkar.choosePeriod")));
        highFrequency.setText(Utility.toUTF(bundle.getString("azkar.period.high")));
        midFrequency.setText(Utility.toUTF(bundle.getString("azkar.period.mid")));
        lowFrequency.setText(Utility.toUTF(bundle.getString("azkar.period.low")));
        rearFrequency.setText(Utility.toUTF(bundle.getString("azkar.period.rare")));
        zakrAppearEvery.setText(Utility.toUTF(bundle.getString("settings.azkar.zakrAppearEvery")) + ":");
        zekrDurationEvery.setText(Utility.toUTF(bundle.getString("settings.azkar.zekrDurationEvery")) + ":");
        stopAzkar.setText(Utility.toUTF(bundle.getString("settings.azkar.stopTheAutomaticAppearanceOfAzkar")));
        goToAzkarDBButton.setText(Utility.toUTF(bundle.getString("settings.azkar.azkarDatabase")));
        showZekrButton.setText(Utility.toUTF(bundle.getString("settings.azkar.showZekr")));
        notificationColorButton.setText(Utility.toUTF(bundle.getString("settings.azkar.notificationColor")));
        posComboBox.setPromptText(Utility.toUTF(bundle.getString("settings.azkar.notificationLocation")));
        azkarAlarmComboBox.setPromptText(Utility.toUTF(bundle.getString("settings.azkar.alarmSound")));
        theSoundAndLocationOfTheAlertForAzkar.setText(Utility.toUTF(bundle.getString("settings.azkar.theSoundAndLocationOfTheAlertForAzkar")));
        morningAndNightAzkarTitle.setText(Utility.toUTF(bundle.getString("settings.azkar.morningAndNightAzkar")));
        reminderOfMorningAzkarLabel.setText(Utility.toUTF(bundle.getString("settings.azkar.reminderOfMorningAzkar")));
        reminderOfNightAzkarLabel.setText(Utility.toUTF(bundle.getString("settings.azkar.reminderOfNightAzkar")));
        afterFajrPrayerLabel.setText(Utility.toUTF(bundle.getString("settings.azkar.afterFajrPrayer")));
        afterAsrPrayerLabel.setText(Utility.toUTF(bundle.getString("settings.azkar.afterAsrPrayer")));
        minuteLabelForMorningAzkar.setText(Utility.toUTF(bundle.getString("oneMinute")));
        minuteLabelForNightAzkar.setText(Utility.toUTF(bundle.getString("oneMinute")));

        int currentDuration = azkarSettings != null ? azkarSettings.getAzkarDuration() : 10;
        secondPlurality.setText(ArabicNumeralDiscrimination.secondsArabicPlurality(bundle, currentDuration));
        PopOverUtil.init(goToAzkarDBButton, (Utility.toUTF(bundle.getString("settings.azkar.azkarDatabaseButtonNote"))));
    }


    @Override
    public void initialize(URL location, ResourceBundle resources) {
        updateBundle(LanguageBundle.getInstance().getResourceBundle());

        playIcon = new FontAwesomeIconView(FontAwesomeIcon.PLAY);
        playIcon.setStyle("-fx-fill: -fx-reverse-secondary;");
        playIcon.setGlyphSize(30);
        pauseIcon = new FontAwesomeIconView(FontAwesomeIcon.PAUSE);
        pauseIcon.setGlyphSize(30);
        pauseIcon.setStyle("-fx-fill: -fx-reverse-secondary;");

        periodBox.disableProperty().bind(stopAzkar.selectedProperty());
        azkarDurationBox.disableProperty().bind(stopAzkar.selectedProperty());
        // init Spinner Values
        IntegerSpinner.init(azkarPeriod);
        IntegerSpinner.init(azkarPeriod_hour);
        azkarPeriod.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 59, 1));
        azkarPeriod_hour.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 23, 0));
        IntegerSpinner.init(azkarDuration);
        azkarDuration.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                AzkarSettings.MIN_AZKAR_DURATION_SECONDS,
                AzkarSettings.MAX_AZKAR_DURATION_SECONDS,
                10,
                1
        ));
        azkarPeriod.valueProperty().addListener((observable, oldValue, newValue) -> minPlurality.setText(ArabicNumeralDiscrimination.minutesArabicPlurality(bundle, Integer.parseInt(azkarPeriod.getEditor().getText()))));
        azkarPeriod_hour.valueProperty().addListener((observable, oldValue, newValue) -> hourPlurality.setText(ArabicNumeralDiscrimination.hoursArabicPlurality(bundle, Integer.parseInt(azkarPeriod_hour.getEditor().getText()))));
        azkarPeriod.setOnKeyReleased(event -> minPlurality.setText(ArabicNumeralDiscrimination.minutesArabicPlurality(bundle, Integer.parseInt(azkarPeriod.getEditor().getText()))));
        azkarPeriod_hour.setOnKeyReleased(event -> hourPlurality.setText(ArabicNumeralDiscrimination.hoursArabicPlurality(bundle, Integer.parseInt(azkarPeriod_hour.getEditor().getText()))));
        morningAzkarTimeSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 120, 30, 10));
        nightAzkarTimeSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 120, 30, 10));


        // init Saved data form DB
        azkarSettings = Settings.getInstance().getAzkarSettings();
        azkarAlarmComboBox.setValue(azkarSettings.getAudioName());
        azkarAlarmComboBox.setItems(NotificationAudio.getAudioList());
        playButton.setDisable(azkarAlarmComboBox.getValue().equals("بدون صوت"));
        azkarAlarmComboBox.setOnAction(event -> {
            playButton.setDisable(azkarAlarmComboBox.getValue().equals("بدون صوت"));
            volumeBox.setDisable(azkarAlarmComboBox.getValue().equals("بدون صوت"));
            if (audioPlayer != null && audioPlayer.isPlaying()) {
                audioPlayer.stop();
                audioPlayer = null;
                playButton.setGraphic(playIcon);
                playButton.setPadding(new Insets(5, 14, 5, 8));
            }
            onAzkarAlarmChange();
        });
        volumeSlider.setValue(azkarSettings.getVolume());
        // init volume
        volumeBox.setDisable(azkarAlarmComboBox.getValue().equals("بدون صوت"));
        // volume config
        volumeSlider.valueProperty().addListener((observable, oldValue, newValue) -> {
            azkarSettings.setVolume((int) volumeSlider.getValue());
            playButton.requestFocus();
            previousValue = (double) oldValue;
            // multiply duration by percentage calculated by
            // slider position
            if (volumeSlider.getValue() > 0) {
                volume.setIcon(OctIcon.UNMUTE);
            } else if (volumeSlider.getValue() == 0) {
                volume.setIcon(OctIcon.MUTE);
            }
            if (null != audioPlayer) {
                audioPlayer.setVolume(azkarSettings.getVolume() / 100.0);
            }
        });

        notificationSettings = Settings.getInstance().getNotificationSettings();
        posComboBox.setItems(FXCollections.observableArrayList(Pos.TOP_RIGHT, Pos.BOTTOM_RIGHT, Pos.TOP_LEFT, Pos.BOTTOM_LEFT, Pos.CENTER));
        posComboBox.setValue(notificationSettings.getPosition());
        if (Settings.getInstance().getLanguage().equals(Language.Arabic)) {
            posComboBox.setConverter(NotificationSettings.posArabicConverter());
        } else {
            posComboBox.setConverter(NotificationSettings.posEnglishConverter());
        }

        azkarPeriod.getValueFactory().setValue(azkarSettings.getHighPeriod() % 60);
        azkarPeriod_hour.getValueFactory().setValue(azkarSettings.getHighPeriod() / 60);
        azkarDuration.getValueFactory().setValue(azkarSettings.getAzkarDuration());
        int currentDuration = azkarSettings != null ? azkarSettings.getAzkarDuration() : 10;
        secondPlurality.setText(ArabicNumeralDiscrimination.secondsArabicPlurality(bundle, currentDuration));
        azkarDuration.valueProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                updateAzkarDuration(newValue);
            }
        });
        azkarDuration.setOnKeyReleased(event -> {
            int parsedSeconds = Utility.parseIntOrZero(azkarDuration.getEditor().getText());
            if (parsedSeconds >= AzkarSettings.MIN_AZKAR_DURATION_SECONDS) {
                updateAzkarDuration(AzkarSettings.clampAzkarDuration(parsedSeconds));
            }
        });
        azkarDuration.focusedProperty().addListener((obs, wasFocused, isNowFocused) -> {
            if (!isNowFocused) {
                commitTypedDuration();
            }
        });

        morningAzkarTimeSpinner.getValueFactory().setValue(Settings.getInstance().getAzkarSettings().getMorningAzkarReminder());
        nightAzkarTimeSpinner.getValueFactory().setValue(Settings.getInstance().getAzkarSettings().getNightAzkarReminder());

        morningAzkarTimeToggle.setSelected(morningAzkarTimeSpinner.getValueFactory().getValue() != 0);
        morningAzkarTimeSpinner.setDisable(morningAzkarTimeSpinner.getValueFactory().getValue() == 0);
        toggleAction(morningAzkarTimeToggle);

        nightAzkarTimeToggle.setSelected(nightAzkarTimeSpinner.getValueFactory().getValue() != 0);
        nightAzkarTimeSpinner.setDisable(nightAzkarTimeSpinner.getValueFactory().getValue() == 0);
        toggleAction(nightAzkarTimeToggle);

        stopAzkar.setSelected(azkarSettings.isStopped());
        currentFrequency = highFrequency;
        currentFrequency.getStyleClass().add("frequency-btn-selected");

        ScrollHandler.init(root, scrollPane, 3);
    }

    @FXML
    private void play() {
        if (audioPlayer != null && audioPlayer.isPlaying()) {
            audioPlayer.stop();
            audioPlayer = null;
            playButton.setGraphic(playIcon);
        } else {
            String fileName = azkarAlarmComboBox.getValue();
            Logger.debug(fileName);
            if (!fileName.equals("بدون صوت")) {
                File audioFile = NotificationAudio.resolveAudioFile(fileName);
                if (audioFile == null) {
                    BuilderUI.showOkAlert(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("errorPlayingAudio")), bundle);
                    return;
                }
                try {
                    audioPlayer = new AudioPlayer(audioFile);
                } catch (Exception e) {
                    Logger.error(null, e, getClass().getName() + ".play()");
                    BuilderUI.showOkAlert(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("errorPlayingAudio")), bundle);
                    return;
                }
                audioPlayer.setVolume(azkarSettings.getVolume() / 100.0);
                audioPlayer.setOnEndOfMedia(() -> playButton.setGraphic(playIcon));
                audioPlayer.play();
                // playing
                playButton.setGraphic(pauseIcon);
                playButton.setPadding(new Insets(5, 11, 5, 11));
            }
        }
    }

    @FXML
    private void highFrequencyAction() {
        toggleFrequencyBTN(highFrequency);
        azkarPeriod.getValueFactory().setValue(azkarSettings.getHighPeriod() % 60);
        azkarPeriod_hour.getValueFactory().setValue(azkarSettings.getHighPeriod() / 60);
    }

    @FXML
    private void lowFrequencyAction() {
        toggleFrequencyBTN(lowFrequency);
        azkarPeriod.getValueFactory().setValue(azkarSettings.getLowPeriod() % 60);
        azkarPeriod_hour.getValueFactory().setValue(azkarSettings.getLowPeriod() / 60);
    }

    @FXML
    private void midFrequencyAction() {
        toggleFrequencyBTN(midFrequency);
        azkarPeriod.getValueFactory().setValue(azkarSettings.getMidPeriod() % 60);
        azkarPeriod_hour.getValueFactory().setValue(azkarSettings.getMidPeriod() / 60);
    }

    @FXML
    private void rearFrequencyAction() {
        toggleFrequencyBTN(rearFrequency);
        azkarPeriod.getValueFactory().setValue(azkarSettings.getRearPeriod() % 60);
        azkarPeriod_hour.getValueFactory().setValue(azkarSettings.getRearPeriod() / 60);
    }

    private void toggleFrequencyBTN(JFXButton b) {
        azkarPeriod.getValueFactory().setValue(Integer.valueOf(azkarPeriod.getEditor().getText()));
        azkarPeriod_hour.getValueFactory().setValue(Integer.valueOf(azkarPeriod_hour.getEditor().getText()));
        if (azkarPeriod.getEditor().getText().equals("0") && azkarPeriod_hour.getEditor().getText().equals("0")) {
            azkarPeriod.getValueFactory().setValue(1);
        }
        // save data
        saveCurrentFrequency();
        // toggle style to selected button
        currentFrequency.getStyleClass().remove("frequency-btn-selected");
        currentFrequency = b;
        currentFrequency.getStyleClass().add("frequency-btn-selected");
    }

    private void saveCurrentFrequency() {
        int currentPeriodValue = azkarPeriod.getValueFactory().getValue() + azkarPeriod_hour.getValueFactory().getValue() * 60;
        if (currentFrequency.equals(highFrequency)) {
            if (currentPeriodValue == azkarSettings.getHighPeriod()) return;
            azkarSettings.setHighPeriod(currentPeriodValue);
        } else if (currentFrequency.equals(midFrequency)) {
            if (currentPeriodValue == azkarSettings.getMidPeriod()) return;
            azkarSettings.setMidPeriod(currentPeriodValue);
        } else if (currentFrequency.equals(lowFrequency)) {
            if (currentPeriodValue == azkarSettings.getLowPeriod()) return;
            azkarSettings.setLowPeriod(currentPeriodValue);
        } else if (currentFrequency.equals(rearFrequency)) {
            if (currentPeriodValue == azkarSettings.getRearPeriod()) return;
            azkarSettings.setRearPeriod(currentPeriodValue);
        }
    }


    @FXML
    private void goToNotificationColor() {
        try {
            StatisticsService.getInstance().increment(StatisticsType.SETTINGS_NOTIFICATION_COLORS_OPENED);
            final LoaderComponent popUp = Loader.getInstance().getPopUp(Locations.ChooseNotificationColor);
            ((ChooseNotificationColorController) popUp.getController()).setData();
            popUp.showAndWait();
        } catch (Exception e) {
            Logger.error(null, e, getClass().getName() + ".goToNotificationColor()");
        }
    }

    @FXML
    private void goToAzkar() {
        try {
            StatisticsService.getInstance().increment(StatisticsType.SETTINGS_AZKAR_DB_OPENED);
            final Stage stage = new Stage();
            final Scene scene = new Scene(FXMLLoader.load(Objects.requireNonNull(getClass().getResource(Locations.AbsoluteAzkar.toString()))));
            scene.getStylesheets().setAll(Settings.getInstance().getThemeFilesCSS());
            stage.setScene(scene);
            HelperMethods.SetIcon(stage);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();
        } catch (Exception e) {
            Logger.error(null, e, getClass().getName() + ".goToAzkar()");
        }
    }

    @Override
    public void saveToDB() {
        try {
            commitTypedDuration();
            highFrequency.fire();
            azkarSettings.notifyObservers();
        } catch (Exception ex) {
            Logger.error(null, ex, getClass().getName() + ".saveToDB()");
        }
    }

    @FXML
    private void selectPosition() {
        notificationSettings.setPosition(posComboBox.getValue());
    }

    @FXML
    private void onStopAzkarChange() {
        azkarSettings.setStopped(stopAzkar.isSelected());
    }

    private void onAzkarAlarmChange() {
        azkarSettings.setAudioName(azkarAlarmComboBox.getValue());
    }


    @FXML
    private void showZekr() {
        if (AbsoluteZekr.absoluteZekrObservableList.isEmpty()) {
            return;
        }
        commitTypedDuration();
        Platform.runLater(() -> {
            Image image = null;
            if (new Random().nextInt(999) % 2 == 0) {
                image = new Image("/com/bayoumi/images/Kaaba.png");
            }
            try {
                Notification.create(new NotificationContent(AbsoluteZekr.absoluteZekrObservableList.get(
                                new Random().nextInt(AbsoluteZekr.absoluteZekrObservableList.size())).getText(),
                                image),
                        azkarSettings.getAzkarDuration(),
                        notificationSettings.getPosition(),
                        null,
                        new NotificationAudio(Settings.getInstance().getAzkarSettings().getAudioName(), Settings.getInstance().getAzkarSettings().getVolume()));
            } catch (Exception ex) {
                Logger.error("createControlsFX", ex, getClass().getName() + "showZekr().runLater => createControlsFX()");
            }
        });
    }

    @FXML
    private void muteUnmute() {
        if (isMuted) {
            // umMute
            isMuted = false;
            volumeSlider.setValue(previousValue);
        } else {
            // mute
            isMuted = true;
            previousValue = volumeSlider.getValue();
            volumeSlider.setValue(0);
        }
    }


    @FXML
    private void onMorningAzkarTimeChange() {
        azkarSettings.setMorningAzkarReminder(morningAzkarTimeSpinner.getValueFactory().getValue());
        if (morningAzkarTimeSpinner.getValueFactory().getValue() == 0) {
            morningAzkarTimeToggle.setSelected(false);
            morningAzkarTimeSpinner.setDisable(true);
            toggleAction(morningAzkarTimeToggle);
        }
    }

    @FXML
    private void onNightAzkarTimeChange() {
        azkarSettings.setNightAzkarReminder(nightAzkarTimeSpinner.getValueFactory().getValue());
        if (nightAzkarTimeSpinner.getValueFactory().getValue() == 0) {
            nightAzkarTimeToggle.setSelected(false);
            nightAzkarTimeSpinner.setDisable(true);
            toggleAction(nightAzkarTimeToggle);
        }
    }

    @FXML
    private void onMorningAzkarTimeToggle() {
        toggleAction(morningAzkarTimeToggle);
        if (morningAzkarTimeToggle.isSelected()) {
            morningAzkarTimeSpinner.setDisable(false);
            morningAzkarTimeSpinner.getValueFactory().setValue(30);
            azkarSettings.setMorningAzkarReminder(30);
        } else {
            morningAzkarTimeSpinner.setDisable(true);
            morningAzkarTimeSpinner.getValueFactory().setValue(0);
            azkarSettings.setMorningAzkarReminder(0);
        }
    }

    @FXML
    private void onNightAzkarTimeToggle() {
        toggleAction(nightAzkarTimeToggle);
        if (nightAzkarTimeToggle.isSelected()) {
            nightAzkarTimeSpinner.setDisable(false);
            nightAzkarTimeSpinner.getValueFactory().setValue(30);
            azkarSettings.setNightAzkarReminder(30);
        } else {
            nightAzkarTimeSpinner.setDisable(true);
            nightAzkarTimeSpinner.getValueFactory().setValue(0);
            azkarSettings.setNightAzkarReminder(0);
        }
    }

    private void toggleAction(JFXToggleButton toggleButton) {
        if (toggleButton.isSelected()) {
            toggleButton.setText(Utility.toUTF(bundle.getString("enabled")));
        } else {
            toggleButton.setText(Utility.toUTF(bundle.getString("settings.azkar.noReminder")));
        }
    }

    private void commitTypedDuration() {
        String raw = azkarDuration.getEditor().getText() == null
                ? ""
                : azkarDuration.getEditor().getText().trim();
        int fallbackSeconds = azkarDuration.getValue() != null
                ? azkarDuration.getValue()
                : AzkarSettings.MIN_AZKAR_DURATION_SECONDS;
        int resolvedSeconds;
        if (raw.isEmpty()) {
            resolvedSeconds = fallbackSeconds;
        } else {
            try {
                resolvedSeconds = AzkarSettings.clampAzkarDuration(Integer.parseInt(raw));
            } catch (NumberFormatException ex) {
                resolvedSeconds = fallbackSeconds;
            }
        }
        azkarDuration.getValueFactory().setValue(resolvedSeconds);
        updateAzkarDuration(resolvedSeconds);
    }

    private void updateAzkarDuration(int seconds) {
        int clampedSeconds = AzkarSettings.clampAzkarDuration(seconds);
        secondPlurality.setText(ArabicNumeralDiscrimination.secondsArabicPlurality(bundle, clampedSeconds));
        azkarSettings.setAzkarDuration(clampedSeconds);
    }

}
