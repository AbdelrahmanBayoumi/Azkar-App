package com.bayoumi.controllers.calendar;

import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.services.calendar.HijriCalendarService;
import com.bayoumi.services.calendar.HijriCalendarService.HijriDayCell;
import com.bayoumi.services.calendar.HijriCalendarService.HijriMonth;
import com.bayoumi.services.events.HijriEventsService;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.BuilderUI;
import com.bayoumi.util.gui.HelperMethods;
import com.bayoumi.util.gui.PopOverUtil;
import com.bayoumi.util.gui.load.Locations;
import com.bayoumi.util.time.Utilities;
import com.github.msarhan.ummalqura.calendar.DateTimeException;
import com.jfoenix.controls.JFXButton;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.net.URL;
import java.util.ResourceBundle;

public class HijriCalendarController implements Initializable {

    @FXML
    private VBox root;
    @FXML
    private Label hijriMonthYearLabel, gregorianSpanLabel;
    @FXML
    private JFXButton prevMonthButton, nextMonthButton, todayButton, upcomingEventsButton;
    @FXML
    private GridPane weekdayHeaderGrid, calendarGrid;

    private int displayedYear;
    private int displayedMonth;
    private int todayYear;
    private int todayMonth;
    private int todayDay;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        syncTodayAndDisplay();
        updateBundle(LanguageBundle.getInstance().getResourceBundle());
    }

    private void syncTodayAndDisplay() {
        final int[] today = HijriCalendarService.currentHijriDate(
                Utilities.getCurrentDate(),
                Settings.getInstance().getHijriOffset()
        );
        todayYear = today[0];
        todayMonth = today[1];
        todayDay = today[2];
        displayedYear = todayYear;
        displayedMonth = todayMonth;
    }

    private void updateBundle(ResourceBundle bundle) {
        final String dir = Utility.toUTF(bundle.getString("dir"));
        final boolean rtl = NodeOrientation.RIGHT_TO_LEFT.name().equals(dir);
        root.setNodeOrientation(NodeOrientation.valueOf(dir));
        prevMonthButton.setText(rtl ? "\u276F" : "\u276E");
        nextMonthButton.setText(rtl ? "\u276E" : "\u276F");
        todayButton.setText(Utility.toUTF(bundle.getString("hijriCalendar.today")));
        upcomingEventsButton.setText(Utility.toUTF(bundle.getString("hijriCalendar.upcomingEvents")));
        renderWeekdayHeaders();
        renderMonth();
    }

    private void renderWeekdayHeaders() {
        weekdayHeaderGrid.getChildren().clear();
        final String locale = Settings.getInstance().getLanguage().getLocale();
        final String[] weekdays = HijriCalendarService.weekdayShortNames(locale);
        for (int col = 0; col < weekdays.length; col++) {
            final Label header = new Label(weekdays[col]);
            header.getStyleClass().addAll("font-text-bold", "_13", "hijri-weekday-header");
            header.setAlignment(Pos.CENTER);
            header.setMaxWidth(Double.MAX_VALUE);
            weekdayHeaderGrid.add(header, col, 0);
        }
    }

    private void renderMonth() {
        renderMonth(HijriCalendarService.buildMonth(
                displayedYear, displayedMonth, todayYear, todayMonth, todayDay
        ));
    }

    private void renderMonth(HijriMonth month) {
        final String locale = Settings.getInstance().getLanguage().getLocale();
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();

        hijriMonthYearLabel.setText(HijriCalendarService.formatHijriMonthYear(displayedYear, displayedMonth, locale));
        gregorianSpanLabel.setText(HijriCalendarService.formatGregorianSpan(month, locale));

        calendarGrid.getChildren().clear();
        int cellIndex = month.getLeadingEmptyCells();
        for (HijriDayCell day : month.getDays()) {
            final int col = cellIndex % HijriCalendarService.DAYS_IN_WEEK;
            final int row = cellIndex / HijriCalendarService.DAYS_IN_WEEK;
            calendarGrid.add(createDayCell(day, bundle), col, row);
            cellIndex++;
        }
    }

    private VBox createDayCell(HijriDayCell day, ResourceBundle bundle) {
        final Label hijriLabel = new Label(String.valueOf(day.getHijriDay()));
        hijriLabel.getStyleClass().addAll("font-text-bold", "_16");

        final Label gregorianLabel = new Label(day.getGregorianDay() + "/" + day.getGregorianMonth());
        gregorianLabel.getStyleClass().addAll("font-text-medium", "_11");
        gregorianLabel.setOpacity(0.75);

        final VBox cell = new VBox(2.0, hijriLabel, gregorianLabel);
        cell.setAlignment(Pos.CENTER);
        cell.setMaxWidth(Double.MAX_VALUE);
        cell.setMaxHeight(Double.MAX_VALUE);
        cell.setMinHeight(52.0);
        GridPane.setHgrow(cell, Priority.ALWAYS);
        GridPane.setVgrow(cell, Priority.ALWAYS);

        final String eventKey = HijriEventsService.findEventKeyForHijriDate(displayedMonth + 1, day.getHijriDay());
        cell.getStyleClass().add("hijri-day-cell");
        if (day.isToday()) {
            cell.getStyleClass().add("hijri-day-today");
        } else if (eventKey != null) {
            cell.getStyleClass().add("hijri-day-event");
        }
        if (eventKey != null) {
            PopOverUtil.init(cell, Utility.toUTF(bundle.getString(eventKey)));
        }
        return cell;
    }

    @FXML
    private void previousMonth() {
        shiftDisplayedMonth(-1);
    }

    @FXML
    private void nextMonth() {
        shiftDisplayedMonth(1);
    }

    @FXML
    private void goToToday() {
        syncTodayAndDisplay();
        renderMonth();
    }

    @FXML
    private void openUpcomingEvents() {
        try {
            final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
            final FXMLLoader fxmlLoader = new FXMLLoader(getClass().getResource(Locations.HijriEvents.toString()));
            final Scene scene = new Scene(fxmlLoader.load());
            scene.getStylesheets().setAll(Settings.getInstance().getThemeFilesCSS());
            final Stage stage = BuilderUI.initStageDecorated(scene, Utility.toUTF(bundle.getString("hijriEvents.title")));
            HelperMethods.ExitKeyCodeCombination(stage.getScene(), stage);
            stage.showAndWait();
        } catch (Exception e) {
            Logger.error(null, e, getClass().getName() + ".openUpcomingEvents()");
        }
    }

    private void shiftDisplayedMonth(int delta) {
        final int[] next = HijriCalendarService.shiftMonth(displayedYear, displayedMonth, delta);
        try {
            final HijriMonth month = HijriCalendarService.buildMonth(next[0], next[1], todayYear, todayMonth, todayDay);
            displayedYear = next[0];
            displayedMonth = next[1];
            renderMonth(month);
        } catch (DateTimeException | IllegalArgumentException | IndexOutOfBoundsException ignored) {
            // Out of UmmalquraCalendar supported year range (1300–1600 AH)
        }
    }
}
