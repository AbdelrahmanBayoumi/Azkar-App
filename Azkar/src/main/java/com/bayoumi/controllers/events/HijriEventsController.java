package com.bayoumi.controllers.events;

import com.bayoumi.models.events.HijriEvent;
import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.models.settings.Settings;
import com.bayoumi.services.events.HijriEventsService;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.ScrollHandler;
import com.bayoumi.util.time.Utilities;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

public class HijriEventsController implements Initializable {

    @FXML
    private VBox root;
    @FXML
    private Label titleLabel, subtitleLabel;
    @FXML
    private ScrollPane scrollPane;
    @FXML
    private VBox eventsContainer;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        ScrollHandler.init(eventsContainer, scrollPane, 3);
        refreshEvents();
    }

    public void refreshEvents() {
        ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        Locale locale = new Locale(Settings.getInstance().getLanguage().getLocale());
        root.setNodeOrientation(NodeOrientation.valueOf(Utility.toUTF(bundle.getString("dir"))));
        titleLabel.setText(Utility.toUTF(bundle.getString("hijriEvents.title")));
        subtitleLabel.setText(Utility.toUTF(bundle.getString("hijriEvents.subtitle")));

        eventsContainer.getChildren().clear();
        LocalDate today = Utilities.getCurrentDate().toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();
        List<HijriEvent> events = HijriEventsService.getUpcomingEvents(
                today,
                Settings.getInstance().getHijriOffset()
        );
        for (HijriEvent event : events) {
            eventsContainer.getChildren().add(createEventCard(event, bundle, locale));
        }
    }

    private HBox createEventCard(HijriEvent event, ResourceBundle bundle, Locale locale) {
        HBox card = new HBox(16);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(14, 20, 14, 20));
        card.getStyleClass().add("white-box");
        card.setStyle("-fx-background-radius: 18;");

        VBox detailsBox = createDetailsBox(event, bundle, locale);
        HBox.setHgrow(detailsBox, Priority.ALWAYS);

        Label countdownBadge = createCountdownBadge(event.getDaysRemaining(), bundle);
        card.getChildren().addAll(detailsBox, countdownBadge);
        return card;
    }

    private VBox createDetailsBox(HijriEvent event, ResourceBundle bundle, Locale locale) {
        Label nameLabel = new Label(Utility.toUTF(bundle.getString(event.getNameKey())));
        nameLabel.getStyleClass().addAll("font-text-bold", "_19");
        nameLabel.setStyle("-fx-text-fill: -fx-primary-text;");

        String datesText = HijriEventsService.formatHijriDate(event, locale)
                + "  •  "
                + HijriEventsService.formatGregorianDate(event.getGregorianDate(), locale);
        Label datesLabel = new Label(datesText);
        datesLabel.getStyleClass().addAll("font-text-medium", "_15");
        datesLabel.setStyle("-fx-text-fill: -fx-primary-text; -fx-opacity: 0.78;");

        VBox detailsBox = new VBox(4, nameLabel, datesLabel);
        detailsBox.setAlignment(Pos.CENTER_LEFT);
        return detailsBox;
    }

    private Label createCountdownBadge(long daysRemaining, ResourceBundle bundle) {
        Label badge = new Label(HijriEventsService.formatCountdown(daysRemaining, bundle));
        badge.getStyleClass().addAll("font-text-bold", "_15");
        badge.setMinWidth(115);
        badge.setAlignment(Pos.CENTER);
        badge.setPadding(new Insets(8, 14, 8, 14));
        if (daysRemaining == 0) {
            badge.setStyle("-fx-background-color: -fx-primary; -fx-text-fill: -fx-primary-button-text; -fx-background-radius: 14;");
        } else {
            badge.setStyle("-fx-background-color: -fx-third-light; -fx-text-fill: #1c2b3a; -fx-background-radius: 14;");
        }
        return badge;
    }
}
