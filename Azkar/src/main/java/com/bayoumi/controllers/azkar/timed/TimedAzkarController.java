package com.bayoumi.controllers.azkar.timed;

import com.bayoumi.models.azkar.TimedZekrDTO;
import com.bayoumi.models.settings.Language;
import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.services.statistics.StatisticsService;
import com.bayoumi.storage.statistics.StatisticsType;
import com.bayoumi.util.Constants;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.audio.AudioPlayer;
import com.bayoumi.util.concurrent.AppExecutors;
import com.bayoumi.util.gui.BuilderUI;
import com.bayoumi.util.gui.PopOverUtil;
import com.bayoumi.util.gui.ScrollHandler;
import com.bayoumi.util.gui.load.Locations;
import com.bayoumi.util.web.FileDownloader;
import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXDialog;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIconView;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.ResourceBundle;

public class TimedAzkarController implements Initializable {
    private AudioPlayer audioPlayer;
    private File currentAudioFile;
    private volatile boolean isDownloading;
    private boolean closed;
    private boolean closingOnCompletion;
    private PauseTransition autoCloseTransition;
    private Stage stage;
    private ResourceBundle bundle;
    private List<TimedZekrDTO> timedAzkarList;
    private Image morningImage, nightImage;
    private FontAwesomeIconView pauseIcon, playIcon;
    private int currentIndex = 0;
    // =============== FXML Elements ===============
    @FXML
    private StackPane sp;
    @FXML
    private ScrollPane scrollPane;
    @FXML
    private VBox scrollPaneChild, progressBox;
    @FXML
    private TextFlow transliterationTextBox, translationTextBox;
    @FXML
    private Text content, transliteration, translation, fadl;
    @FXML
    private Label title, count, countDescription, paginationText;
    @FXML
    private ImageView image;
    @FXML
    private JFXButton settingsButton, playButton, copyButton, toggleZekrDescriptionButton, previousButton, nextButton;
    @FXML
    private Separator separator;
    @FXML
    private ProgressBar progress;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        progressBox.setVisible(false);

        morningImage = new Image("/com/bayoumi/images/sun_50px.png");
        nightImage = new Image("/com/bayoumi/images/night_50px.png");

        playIcon = new FontAwesomeIconView(FontAwesomeIcon.PLAY);
        playIcon.setGlyphSize(30);
        pauseIcon = new FontAwesomeIconView(FontAwesomeIcon.PAUSE);
        pauseIcon.setGlyphSize(30);

        settingsButton.setOnMouseEntered(event -> settingsButton.setContentDisplay(ContentDisplay.LEFT));
        settingsButton.setOnMouseExited(event -> settingsButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY));
        ScrollHandler.init(scrollPaneChild, scrollPane, 1);
        updateBundle(LanguageBundle.getInstance().getResourceBundle());

        scrollPaneChild.setOnMouseClicked(event -> onIncreaseCountClicked());

        PopOverUtil.init(copyButton, Utility.toUTF(bundle.getString("timedAzkarCopyTooltip")));
    }

    private void updateBundle(ResourceBundle bundle) {
        this.bundle = bundle;
        settingsButton.setText(Utility.toUTF(bundle.getString("settings")));
        copyButton.setText(Utility.toUTF(bundle.getString("copy")));
        playButton.setText(Utility.toUTF(bundle.getString("playAudio")));
        toggleZekrDescriptionButton.setText(Utility.toUTF(bundle.getString("toggleZekrDescription")));
    }

    public void setData(List<TimedZekrDTO> timedZekrDTOList, String type, Stage stage) {
        this.stage = stage;
        currentIndex = 0;
        closed = false;
        closingOnCompletion = false;
        stopAutoCloseTransition();
        if (type.toLowerCase().contains("morning")) {
            title.setText(Utility.toUTF(bundle.getString("morningAzkar")));
            image.setImage(morningImage);
            initAzkarContainer(timedZekrDTOList);
        } else {
            title.setText(Utility.toUTF(bundle.getString("nightAzkar")));
            image.setImage(nightImage);
            initAzkarContainer(timedZekrDTOList);
        }

        count.requestFocus();
        stage.setOnCloseRequest(event -> {
            closed = true;
            stopAutoCloseTransition();
            stopIfPlaying();
        });
    }

    @FXML
    private void onPreviousClicked() {
        final boolean isLTR = Utility.toUTF(bundle.getString("dir")).equals("LEFT_TO_RIGHT");
        if (isLTR) {
            goToNext();
        } else {
            goToPrevious();
        }
    }

    private void goToPrevious() {
        if (!closingOnCompletion && currentIndex > 0) {
            currentIndex--;
            setValuesForCurrentIndex();
        }
    }

    @FXML
    private void onNextClicked() {
        final boolean isLTR = Utility.toUTF(bundle.getString("dir")).equals("LEFT_TO_RIGHT");
        if (isLTR) {
            goToPrevious();
        } else {
            goToNext();
        }
    }

    private void goToNext() {
        if (!closingOnCompletion && currentIndex < timedAzkarList.size() - 1) {
            currentIndex++;
            setValuesForCurrentIndex();
        }
    }

    @FXML
    private void onIncreaseCountClicked() {
        if (closingOnCompletion || timedAzkarList == null || timedAzkarList.isEmpty()) {
            return;
        }
        final int zekrCount = timedAzkarList.get(currentIndex).getCount();
        final int currentCount = Integer.parseInt(count.getText());
        boolean isLastZekr = currentIndex == timedAzkarList.size() - 1;
        if (currentCount < zekrCount - 1 || (isLastZekr && currentCount < zekrCount)) {
            int newCount = currentCount + 1;
            count.setText(String.valueOf(newCount));
            progress.setProgress((double) newCount / zekrCount);
            if (isFinalZekrCompleted(currentIndex, timedAzkarList.size(), newCount, zekrCount)
                    && Settings.getInstance().getAzkarSettings().isCloseTimedAzkarOnCompletion()) {
                triggerAutoClose();
            }
        } else if (isFinalZekrCompleted(currentIndex, timedAzkarList.size(), currentCount, zekrCount)
                && Settings.getInstance().getAzkarSettings().isCloseTimedAzkarOnCompletion()) {
            triggerAutoClose();
        } else {
            goToNext();
        }
    }

    static boolean isFinalZekrCompleted(int currentIndex, int totalCount, int newCount, int targetCount) {
        return totalCount > 0 && currentIndex == totalCount - 1 && targetCount > 0 && newCount >= targetCount;
    }

    private void triggerAutoClose() {
        closingOnCompletion = true;
        stopAutoCloseTransition();
        autoCloseTransition = new PauseTransition(Duration.millis(250));
        autoCloseTransition.setOnFinished(event -> {
            closed = true;
            stopIfPlaying();
            if (stage != null) {
                stage.close();
            }
        });
        autoCloseTransition.play();
    }

    private void stopAutoCloseTransition() {
        if (autoCloseTransition != null) {
            autoCloseTransition.stop();
            autoCloseTransition = null;
        }
    }


    private void setValuesForCurrentIndex() {
        TimedZekrDTO zekrDTO = timedAzkarList.get(currentIndex);
        content.setText(zekrDTO.getContent());
        transliteration.setText(zekrDTO.getTransliteration());
        translation.setText(zekrDTO.getTranslation());
        fadl.setText(zekrDTO.getFadl());
        separator.setVisible(!fadl.getText().isEmpty());
        count.setText("0");
        progress.setProgress(0);
        countDescription.setText(zekrDTO.getCountDescription());
        paginationText.setText((currentIndex + 1) + " " + Utility.toUTF(bundle.getString("of")) + " " + timedAzkarList.size());
        final boolean isLTR = Utility.toUTF(bundle.getString("dir")).equals("LEFT_TO_RIGHT");
        if (isLTR) {
            previousButton.setDisable(currentIndex == timedAzkarList.size() - 1);
            countDescription.setCursor(previousButton.isDisable() ? Cursor.DEFAULT : Cursor.HAND);

            nextButton.setDisable(currentIndex == 0);
            paginationText.setCursor(nextButton.isDisable() ? Cursor.DEFAULT : Cursor.HAND);
        } else {
            previousButton.setDisable(currentIndex == 0);
            countDescription.setCursor(previousButton.isDisable() ? Cursor.DEFAULT : Cursor.HAND);

            nextButton.setDisable(currentIndex == timedAzkarList.size() - 1);
            paginationText.setCursor(nextButton.isDisable() ? Cursor.DEFAULT : Cursor.HAND);
        }


        playButton.setDisable(zekrDTO.getAudio().isEmpty());

        if (isMediaPlaying()) {
            pauseOrStopMedia(null);
        }
    }


    private void initAzkarContainer(List<TimedZekrDTO> timedZekrDTOList) {
        // start with the default font size
        updateFontSize();
        reset();
        try {
            final Language language = Settings.getInstance().getLanguage();
            if (language.equals(Language.Arabic)) {
                scrollPaneChild.getChildren().remove(transliterationTextBox);
                scrollPaneChild.getChildren().remove(translationTextBox);
                transliterationTextBox = null;
                translationTextBox = null;
            } else {
                if (!scrollPaneChild.getChildren().contains(transliterationTextBox)) {
                    scrollPaneChild.getChildren().add(0, transliterationTextBox);
                }
                if (!scrollPaneChild.getChildren().contains(translationTextBox)) {
                    scrollPaneChild.getChildren().add(1, translationTextBox);
                }
            }
            timedAzkarList = timedZekrDTOList;
            if (timedAzkarList.isEmpty()) {
                return;
            }
            setValuesForCurrentIndex();
        } catch (Exception ex) {
            Logger.error(null, ex, getClass().getName() + ".initAzkarContainer()");
        }
    }

    private void reset() {
        content.setText(null);
        transliteration.setText(null);
        translation.setText(null);
        fadl.setText(null);
        count.setText(null);
        countDescription.setText(null);
        paginationText.setText(null);
        progress.setProgress(0);
    }


    @FXML
    private void onCopyClicked() {
        Utility.copyToClipboard(content.getText());
    }

    @FXML
    private void onToggleZekrDescription() {
        try {
            final FXMLLoader loader = new FXMLLoader(getClass().getResource(Locations.Zekr_Description.toString()));
            final Region view = loader.load();
            // make width and height of the dialog to be 80% of the stage
            view.setPrefWidth(sp.getWidth() * 0.8);
            view.setMaxWidth(800);
            view.setPrefHeight(sp.getHeight() * 0.8);
            view.setMaxHeight(600);
            final JFXDialog dialog = new JFXDialog(sp, view, JFXDialog.DialogTransition.CENTER);
            final TimedZekrDTO zekrDTO = timedAzkarList.get(currentIndex);
            ((ZekrDescriptionController) loader.getController()).setData(dialog, zekrDTO.getHadithText(), zekrDTO.getExplanationOfHadithVocabulary());
            dialog.show();
        } catch (Exception ex) {
            Logger.error(null, ex, getClass().getName() + ".onToggleZekrDescription()");
        }
    }

    @FXML
    private void openSettings() {
        try {
            StatisticsService.getInstance().increment(StatisticsType.SETTINGS_TIMED_AZKAR_OPENED);
            final FXMLLoader loader = new FXMLLoader(getClass().getResource(Locations.TimedAzkar_Settings.toString()));
            final JFXDialog dialog = new JFXDialog(sp, loader.load(), JFXDialog.DialogTransition.TOP);
            ((SettingsController) loader.getController()).setData(dialog, this::updateFontSize);
            dialog.show();
        } catch (Exception ex) {
            Logger.error(null, ex, getClass().getName() + ".openSettings()");
        }
    }

    private void updateFontSize() {
        this.content.setStyle("-fx-font-family: 'Noto Naskh Arabic'; -fx-font-weight: BOLD; -fx-text-alignment: center;-fx-font-size: " + Settings.getInstance().getAzkarSettings().getTimedAzkarFontSize() + ";");
        this.transliteration.setStyle("-fx-font-family: 'Noto Naskh Arabic'; -fx-font-weight: BOLD; -fx-text-alignment: center;-fx-font-size: " + Settings.getInstance().getAzkarSettings().getTimedAzkarFontSize() + ";");
        this.translation.setStyle("-fx-font-family: 'Noto Naskh Arabic'; -fx-font-weight: BOLD; -fx-text-alignment: center;-fx-font-size: " + Settings.getInstance().getAzkarSettings().getTimedAzkarFontSize() + ";");
        this.fadl.setStyle("-fx-font-family: 'Noto Naskh Arabic'; -fx-font-weight: BOLD; -fx-text-alignment: center;-fx-font-size: " + (Settings.getInstance().getAzkarSettings().getTimedAzkarFontSize() - 6) + ";");
    }

    @FXML
    private void keyEventAction(KeyEvent keyEvent) {
        final KeyCode key = keyEvent.getCode();
        final boolean isLTR = Utility.toUTF(bundle.getString("dir")).equals("LEFT_TO_RIGHT");
        final boolean isNextKey = isLTR ? key.equals(KeyCode.RIGHT) : key.equals(KeyCode.LEFT);
        final boolean isPreviousKey = isLTR ? key.equals(KeyCode.LEFT) : key.equals(KeyCode.RIGHT);
        final boolean isIncreaseCountKey = key.equals(KeyCode.UP) || key.equals(KeyCode.SPACE);

        if (isNextKey) {
            goToNext();
        } else if (isPreviousKey) {
            goToPrevious();
        } else if (isIncreaseCountKey) {
            onIncreaseCountClicked();
        }
    }

    @FXML
    private void onPlayClicked() {
        if (isMediaPlaying()) {
            pauseOrStopMedia(currentAudioFile);
            return;
        }
        if (isDownloading) {
            return;
        }
        final int requestedIndex = currentIndex;
        final String audioPath = timedAzkarList.get(requestedIndex).getAudio();
        Logger.debug(audioPath);
        final File audioFile;
        try {
            audioFile = createTempAudioFile(Paths.get(System.getProperty("java.io.tmpdir"), Constants.APP_NAME));
        } catch (IOException e) {
            Logger.warn("Failed to create temp audio file", e);
            BuilderUI.showOkAlert(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("errorDownloadingAudio")), bundle);
            return;
        }
        isDownloading = true;
        progressBox.setVisible(true);
        final boolean submitted = AppExecutors.submitIo(() -> {
            boolean downloadSuccess = FileDownloader.downloadFile(audioPath, audioFile);
            Platform.runLater(() -> {
                isDownloading = false;
                if (closed || isWindowClosed()) {
                    deleteAudioFileQuietly(audioFile);
                } else if (currentIndex != requestedIndex) {
                    deleteAudioFileQuietly(audioFile);
                    progressBox.setVisible(false);
                } else {
                    if (downloadSuccess) {
                        playMedia(audioFile);
                    } else {
                        deleteAudioFileQuietly(audioFile);
                        BuilderUI.showOkAlert(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("errorDownloadingAudio")), bundle);
                    }
                    progressBox.setVisible(false);
                }
            });
        });
        if (!submitted) {
            isDownloading = false;
            deleteAudioFileQuietly(audioFile);
            progressBox.setVisible(false);
        }
    }

    static File createTempAudioFile(Path tempDir) throws IOException {
        Files.createDirectories(tempDir);
        return Files.createTempFile(tempDir, "azkar-audio-", ".mp3").toFile();
    }

    static void deleteAudioFileQuietly(File audioFile) {
        if (audioFile != null && audioFile.exists() && !audioFile.delete()) {
            audioFile.deleteOnExit();
            Logger.warn("Deferred deletion of temp audio file: " + audioFile.getName());
        }
    }

    private void pauseOrStopMedia(File audioFile) {
        if (audioFile != null && audioFile != currentAudioFile) {
            deleteAudioFileQuietly(audioFile);
            return;
        }
        if (audioPlayer != null) {
            audioPlayer.stop();
            audioPlayer = null;
        }
        File fileToDelete = audioFile != null ? audioFile : currentAudioFile;
        if (currentAudioFile == fileToDelete) {
            currentAudioFile = null;
        }
        deleteAudioFileQuietly(fileToDelete);
        playButton.setGraphic(playIcon);
        playButton.setPadding(new Insets(5, 11, 5, 11));
        playButton.setText(Utility.toUTF(bundle.getString("playAudio")));
    }

    private void playMedia(File audioFile) {
        if (closed || isWindowClosed()) {
            deleteAudioFileQuietly(audioFile);
            return;
        }
        try {
            audioPlayer = new AudioPlayer(audioFile);
        } catch (Exception e) {
            deleteAudioFileQuietly(audioFile);
            Logger.error(null, e, getClass().getName() + ".playMedia()");
            BuilderUI.showOkAlert(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("errorPlayingAudio")), bundle);
            return;
        }
        currentAudioFile = audioFile;
        audioPlayer.setVolume(1.0);
        audioPlayer.setOnEndOfMedia(() -> pauseOrStopMedia(audioFile));
        audioPlayer.setOnStopped(() -> pauseOrStopMedia(audioFile));
        audioPlayer.play();

        playButton.setGraphic(pauseIcon);
        playButton.setPadding(new Insets(5, 11, 5, 11));
        playButton.setText(Utility.toUTF(bundle.getString("stopAudio")));
    }

    private boolean isWindowClosed() {
        return progressBox == null || progressBox.getScene() == null || progressBox.getScene().getWindow() == null || !progressBox.getScene().getWindow().isShowing();
    }

    private void stopIfPlaying() {
        if (isMediaPlaying()) {
            audioPlayer.stop();
        }
    }

    private boolean isMediaPlaying() {
        return audioPlayer != null && audioPlayer.isPlaying();
    }
}
