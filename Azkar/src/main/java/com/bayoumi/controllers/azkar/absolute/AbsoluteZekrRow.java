package com.bayoumi.controllers.azkar.absolute;

import com.bayoumi.models.azkar.AbsoluteZekr;
import com.jfoenix.controls.datamodels.treetable.RecursiveTreeObject;

/**
 * JFoenix presentation row for {@link AbsoluteZekr}.
 */
public class AbsoluteZekrRow extends RecursiveTreeObject<AbsoluteZekrRow> {
    private final int id;
    private final String text;

    public AbsoluteZekrRow(AbsoluteZekr zekr) {
        this.id = zekr.getId();
        this.text = zekr.getText();
    }

    public int getId() {
        return id;
    }

    public String getText() {
        return text;
    }
}
