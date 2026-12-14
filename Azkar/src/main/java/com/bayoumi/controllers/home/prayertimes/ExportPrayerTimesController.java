package com.bayoumi.controllers.home.prayertimes;

import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.models.settings.PrayerTimeSettings;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.services.prayertimes.PrayerTimesIcsExporter;
import com.bayoumi.services.prayertimes.PrayerTimesIcsExporter.DateRange;
import com.bayoumi.services.prayertimes.PrayerTimesIcsExporter.ExportRequest;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.BuilderUI;
import com.jfoenix.controls.JFXButton;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.Alert;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.ResourceBundle;

public class ExportPrayerTimesController implements Initializable {

    @FXML
    private VBox root;
    @FXML
    private Label titleLabel, startDateLabel, endDateLabel, errorLabel;
    @FXML
    private DatePicker startDatePicker, endDatePicker;
    @FXML
    private JFXButton exportButton, cancelButton;

    private ResourceBundle bundle;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        LocalDate today = LocalDate.now();
        startDatePicker.setValue(today);
        endDatePicker.setValue(today.plusDays(30));

        startDatePicker.valueProperty().addListener((obs, oldVal, newVal) -> clearError());
        endDatePicker.valueProperty().addListener((obs, oldVal, newVal) -> clearError());
        startDatePicker.getEditor().textProperty().addListener((obs, oldVal, newVal) -> clearError());
        endDatePicker.getEditor().textProperty().addListener((obs, oldVal, newVal) -> clearError());

        updateBundle(LanguageBundle.getInstance().getResourceBundle());
    }

    private void updateBundle(ResourceBundle bundle) {
        this.bundle = bundle;
        root.setNodeOrientation(NodeOrientation.valueOf(Utility.toUTF(bundle.getString("dir"))));
        titleLabel.setText(Utility.toUTF(bundle.getString("prayerTimesExport.title")));
        startDateLabel.setText(Utility.toUTF(bundle.getString("prayerTimesExport.startDate")));
        endDateLabel.setText(Utility.toUTF(bundle.getString("prayerTimesExport.endDate")));
        exportButton.setText(Utility.toUTF(bundle.getString("prayerTimesExport.exportButton")));
        cancelButton.setText(Utility.toUTF(bundle.getString("prayerTimesExport.cancel")));
    }

    @FXML
    private void onExportClicked() {
        DateRange dateRange = validateDateRange();
        if (dateRange == null) {
            return;
        }
        File targetFile = chooseOutputFile();
        if (targetFile == null) {
            return;
        }
        writeCalendarFile(dateRange, targetFile);
    }

    private DateRange validateDateRange() {
        if (!commitDatePickerInput(startDatePicker) || !commitDatePickerInput(endDatePicker)) {
            showError(Utility.toUTF(bundle.getString("prayerTimesExport.errorInvalidRange")));
            return null;
        }
        LocalDate start = startDatePicker.getValue();
        LocalDate end = endDatePicker.getValue();
        if (start == null || end == null || end.isBefore(start)) {
            showError(Utility.toUTF(bundle.getString("prayerTimesExport.errorInvalidRange")));
            return null;
        }
        long totalDays = ChronoUnit.DAYS.between(start, end) + 1;
        if (totalDays > PrayerTimesIcsExporter.MAX_RANGE_DAYS) {
            showError(Utility.toUTF(bundle.getString("prayerTimesExport.errorRangeTooLong")));
            return null;
        }
        return DateRange.of(start, end);
    }

    private boolean commitDatePickerInput(DatePicker picker) {
        String text = picker.getEditor().getText();
        if (text == null || text.trim().isEmpty()) {
            picker.setValue(null);
            return false;
        }
        try {
            LocalDate parsed = picker.getConverter().fromString(text.trim());
            if (parsed == null) {
                picker.setValue(null);
                return false;
            }
            picker.setValue(parsed);
            return true;
        } catch (RuntimeException ex) {
            picker.setValue(null);
            return false;
        }
    }

    private File chooseOutputFile() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(Utility.toUTF(bundle.getString("prayerTimesExport.title")));
        fileChooser.setInitialFileName("prayer-times.ics");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("iCalendar (*.ics)", "*.ics")
        );
        File selected = fileChooser.showSaveDialog(root.getScene().getWindow());
        if (selected == null || selected.getName().toLowerCase(Locale.ROOT).endsWith(".ics")) {
            return selected;
        }
        File resolved = new File(selected.getParentFile(), selected.getName() + ".ics");
        if (resolved.exists()) {
            String message = String.format(
                    Utility.toUTF(bundle.getString("prayerTimesExport.overwriteConfirm")),
                    resolved.getName()
            );
            if (!BuilderUI.showConfirmAlert(true, message)) {
                return null;
            }
        }
        return resolved;
    }

    private void writeCalendarFile(DateRange dateRange, File targetFile) {
        PrayerTimeSettings settings = Settings.getInstance().getPrayerTimeSettings();
        String locationName = PrayerTimesIcsExporter.formatLocation(settings.getCity(), settings.getCountry());
        ExportRequest request = new ExportRequest(dateRange, ZoneId.systemDefault(), locationName, bundle);
        try {
            PrayerTimesIcsExporter.exportToFile(settings, request, targetFile);
            BuilderUI.showOkAlert(Alert.AlertType.INFORMATION, Utility.toUTF(bundle.getString("prayerTimesExport.success")), bundle);
            closeStage();
        } catch (IOException ex) {
            Logger.error(null, ex, getClass().getName() + ".writeCalendarFile()");
            BuilderUI.showOkAlert(Alert.AlertType.ERROR, Utility.toUTF(bundle.getString("prayerTimesExport.errorWriteFailed")), bundle);
        }
    }

    @FXML
    private void onCancelClicked() {
        closeStage();
    }

    private void closeStage() {
        ((Stage) root.getScene().getWindow()).close();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
        resizeStageToScene();
    }

    private void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        resizeStageToScene();
    }

    private void resizeStageToScene() {
        if (root.getScene() != null && root.getScene().getWindow() instanceof Stage) {
            ((Stage) root.getScene().getWindow()).sizeToScene();
        }
    }
}
