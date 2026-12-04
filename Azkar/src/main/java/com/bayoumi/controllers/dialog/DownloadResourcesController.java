package com.bayoumi.controllers.dialog;

import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.util.ByteUtil;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.BuilderUI;
import com.bayoumi.util.web.WebUtilities;
import com.jfoenix.controls.JFXProgressBar;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.util.Locale;
import java.util.ResourceBundle;

public class DownloadResourcesController {
    @FXML
    private Label title, fileName, progressText;
    @FXML
    private JFXProgressBar progressbar;
    private final Locale locale = Locale.getDefault();
    private boolean isFinished;
    private int attemptId;
    private boolean transferSucceeded;

    public boolean isTransferSucceeded() {
        return transferSucceeded;
    }

    public void updateBundle(ResourceBundle bundle) {
        title.setText(Utility.toUTF(bundle.getString("downloadingProgramResources")));
    }

    public void setData(String url, String downloadedFilePath, Stage stage, Runnable onClosedAndNotFinished) {
        setData(url, downloadedFilePath, null, stage, onClosedAndNotFinished);
    }

    public void setData(String url, String downloadedFilePath, String errorMsgKey, Stage stage, Runnable onClosedAndNotFinished) {
        final int attempt = ++attemptId;
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        resetDialog(bundle);
        setCloseHandler(stage, onClosedAndNotFinished);
        new Thread(() -> {
            try {
                WebUtilities.downloadFile(url, downloadedFilePath, (field, fileName, bytesWritten, totalBytes) ->
                        Platform.runLater(() -> updateProgress(attempt, fileName, bytesWritten, totalBytes)));
                Platform.runLater(() -> completeIfCurrent(attempt, stage));
            } catch (Exception e) {
                Platform.runLater(() -> showErrorIfCurrent(attempt, stage, bundle, errorMsgKey));
            }
        }).start();
    }

    private void resetDialog(ResourceBundle bundle) {
        isFinished = false;
        transferSucceeded = false;
        updateBundle(bundle);
        progressbar.setProgress(0);
        fileName.setText("");
        progressText.setText("");
    }

    private void setCloseHandler(Stage stage, Runnable onClosedAndNotFinished) {
        stage.setOnCloseRequest(event -> {
            if (!isFinished && onClosedAndNotFinished != null) {
                onClosedAndNotFinished.run();
            }
        });
    }

    private void updateProgress(int attempt, String downloadedFileName, long bytesWritten, long totalBytes) {
        if (attempt != attemptId) {
            return;
        }
        fileName.setText(downloadedFileName);
        progressbar.setProgress(bytesWritten / (totalBytes * 2.0));
        progressText.setText(ByteUtil.format((bytesWritten / 2), locale) + "/" + ByteUtil.format(totalBytes, locale)
                + " (" + Utility.formatNum((bytesWritten / (totalBytes * 2.0)) * 100) + "%)");
    }

    private void completeIfCurrent(int attempt, Stage stage) {
        if (attempt == attemptId) {
            transferSucceeded = true;
            stage.close();
        }
    }

    private void showErrorIfCurrent(int attempt, Stage stage, ResourceBundle bundle, String errorMsgKey) {
        if (attempt != attemptId) {
            return;
        }
        if (errorMsgKey != null) {
            BuilderUI.showOkAlert(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString(errorMsgKey)), bundle);
        }
        stage.close();
    }
}
