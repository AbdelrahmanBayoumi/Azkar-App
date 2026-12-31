package com.bayoumi.controllers.feedback;

import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.util.AppPropertiesUtil;
import com.bayoumi.util.Logger;
import com.bayoumi.util.OSUtil;
import com.bayoumi.util.Utility;
import com.bayoumi.util.concurrent.AppExecutors;
import com.bayoumi.util.web.forms.Feedback;
import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXTextArea;
import com.jfoenix.controls.JFXTextField;
import com.jfoenix.validation.RegexValidator;
import com.jfoenix.validation.RequiredFieldValidator;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIconView;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.controlsfx.control.Notifications;

import java.net.URL;
import java.util.ResourceBundle;

public class FeedbackController implements Initializable {

    @FXML
    private Label title;
    @FXML
    private JFXButton suggestion;
    @FXML
    private JFXButton problem;
    @FXML
    private JFXButton other;
    @FXML
    private JFXTextField email;
    @FXML
    private JFXTextField subject;
    @FXML
    private JFXTextArea details;
    @FXML
    private JFXButton sendBtn;
    @FXML
    private ProgressIndicator progress;
    @FXML
    private StackPane root;
    private JFXButton focusedButton;
    private ResourceBundle bundle;

    private void reset() {
        subject.setText("");
        email.setText("");
        details.setText("");
    }

    public void updateBundle(ResourceBundle bundle) {
        this.bundle = bundle;
        title.setText(Utility.toUTF(bundle.getString("notes")));
        suggestion.setText(Utility.toUTF(bundle.getString("suggestion")));
        problem.setText(Utility.toUTF(bundle.getString("reportProblem")));
        other.setText(Utility.toUTF(bundle.getString("otherFeedback")));
        email.setPromptText(Utility.toUTF(bundle.getString("email")));
        subject.setPromptText(Utility.toUTF(bundle.getString("theNote")));
        details.setPromptText(Utility.toUTF(bundle.getString("moreDetails")));
        sendBtn.setText(Utility.toUTF(bundle.getString("send")));
        root.setNodeOrientation(NodeOrientation.valueOf(Utility.toUTF(bundle.getString("dir"))));
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        updateBundle(LanguageBundle.getInstance().getResourceBundle());

        focusedButton = suggestion;
        progress.setVisible(false);
        sendBtn.disableProperty().bindBidirectional(progress.visibleProperty());

        initValidation();
    }

    private FontAwesomeIconView getErrorIcon() {
        FontAwesomeIconView errorIcon = new FontAwesomeIconView(FontAwesomeIcon.EXCLAMATION_TRIANGLE);
        errorIcon.setStyle("-fx-fill: red;-fx-font-size: 20;-fx-font-family: \"FontAwesome\"");
        return errorIcon;
    }

    private RequiredFieldValidator generateRequiredFieldValidator() {
        RequiredFieldValidator requiredFieldValidator = new RequiredFieldValidator();
        requiredFieldValidator.setMessage(Utility.toUTF(bundle.getString("requiredField")));
        requiredFieldValidator.setIcon(getErrorIcon());
        return requiredFieldValidator;
    }

    private void initValidation() {
        subject.setValidators(generateRequiredFieldValidator());
        subject.focusedProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue) {
                subject.validate();
            }
        });

        email.setValidators(generateRequiredFieldValidator());
        email.focusedProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue) {
                email.validate();
            }
        });
        RegexValidator emailValidator = new RegexValidator();
        emailValidator.setMessage(Utility.toUTF(bundle.getString("emailIsNotCorrect")) + "!");
        emailValidator.setRegexPattern("^[_A-Za-z0-9-+]+(\\.[_A-Za-z0-9-]+)*@"
                + "[A-Za-z0-9-]+(\\.[A-Za-z0-9]+)*(\\.[A-Za-z]{2,})$");
        emailValidator.setIcon(getErrorIcon());
        email.setValidators(emailValidator);
    }


    private String getType() {
        if (focusedButton.equals(suggestion)) {
            return "Suggestion";
        }
        if (focusedButton.equals(problem)) {
            return "Problem";
        }
        return "Other";
    }

    @FXML
    private void send() {
        progress.setVisible(true);
        if (!subject.validate() || !email.validate()) {
            progress.setVisible(false);
            return;
        }
        final String feedbackType = getType();
        final String feedbackSubject = subject.getText();
        final String feedbackEmail = email.getText();
        final String feedbackDetails = details.getText();
        final boolean submitted = AppExecutors.submitIo(() -> {
            try {
                final Feedback feedback = new Feedback(
                        feedbackType,
                        feedbackSubject,
                        feedbackEmail,
                        feedbackDetails,
                        OSUtil.getOSName(),
                        AppPropertiesUtil.getAllAppPropsAsJsonString()
                );
                feedback.submitFeedback();
                Platform.runLater(() -> {
                    VBox vBox = new VBox(10);
                    vBox.setAlignment(Pos.CENTER);
                    vBox.setPadding(new Insets(10));
                    Label label = new Label(Utility.toUTF(bundle.getString("sentSuccess")));
                    label.setStyle("-fx-font-size: 25px");
                    FontAwesomeIconView checkIcon = new FontAwesomeIconView(FontAwesomeIcon.CHECK_CIRCLE);
                    checkIcon.setStyle("-fx-fill: green;-fx-font-size: 50;-fx-font-family: \"FontAwesome\"");
                    vBox.getChildren().addAll(checkIcon, label);
                    Notifications.create().graphic(vBox).show();
                });
            } catch (Exception ex) {
                Logger.error(null, ex, getClass().getName() + ".send()");
                Platform.runLater(() -> {
                    VBox vBox = new VBox(10);
                    vBox.setAlignment(Pos.CENTER);
                    vBox.setPadding(new Insets(10));
                    Label label = new Label(Utility.toUTF(bundle.getString("sendFailedTryAgain")));
                    label.setStyle("-fx-font-size: 25px");
                    FontAwesomeIconView checkIcon = new FontAwesomeIconView(FontAwesomeIcon.WARNING);
                    checkIcon.setStyle("-fx-fill: orange;-fx-font-size: 50;-fx-font-family: \"FontAwesome\"");
                    vBox.getChildren().addAll(checkIcon, label);
                    Notifications.create().graphic(vBox).show();
                });
            }
            Platform.runLater(() -> {
                progress.setVisible(false);
                reset();
            });
        });
        if (!submitted) {
            progress.setVisible(false);
        }
    }


    @FXML
    private void toggleButton(ActionEvent event) {
        focusedButton.getStyleClass().remove("primary-button");
        focusedButton = (JFXButton) event.getSource();
        focusedButton.getStyleClass().add("primary-button");
    }
}
