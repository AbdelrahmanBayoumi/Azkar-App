package com.bayoumi.models.azkar;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public class SebhaItem {

    private String id;
    private String text;
    private int targetCount;
    private int currentCount;

    public SebhaItem() {
        this.id = UUID.randomUUID().toString();
        this.text = "";
        this.targetCount = 33;
        this.currentCount = 0;
    }

    @JsonCreator
    public SebhaItem(
            @JsonProperty("id") String id,
            @JsonProperty("text") String text,
            @JsonProperty("targetCount") int targetCount,
            @JsonProperty("currentCount") int currentCount
    ) {
        this.id = (id == null || id.trim().isEmpty()) ? UUID.randomUUID().toString() : id;
        this.text = text == null ? "" : text.trim();
        this.targetCount = Math.max(1, targetCount);
        this.currentCount = Math.max(0, Math.min(currentCount, this.targetCount));
    }

    public void increment() {
        if (currentCount < targetCount) {
            currentCount++;
        }
    }

    public void reset() {
        currentCount = 0;
    }

    @JsonIgnore
    public boolean isCompleted() {
        return currentCount >= targetCount;
    }

    @JsonIgnore
    public double getProgress() {
        return (double) currentCount / Math.max(1, targetCount);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = (id == null || id.trim().isEmpty()) ? UUID.randomUUID().toString() : id;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text == null ? "" : text.trim();
    }

    public int getTargetCount() {
        return targetCount;
    }

    public void setTargetCount(int targetCount) {
        this.targetCount = Math.max(1, targetCount);
        if (this.currentCount > this.targetCount) {
            this.currentCount = this.targetCount;
        }
    }

    public int getCurrentCount() {
        return currentCount;
    }

    public void setCurrentCount(int currentCount) {
        this.currentCount = Math.max(0, Math.min(currentCount, Math.max(1, this.targetCount)));
    }
}
