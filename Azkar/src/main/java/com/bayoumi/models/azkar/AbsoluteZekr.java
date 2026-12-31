package com.bayoumi.models.azkar;

import java.util.Objects;

/**
 * Pure domain model representing a user-configurable absolute zekr entry.
 */
public class AbsoluteZekr {
    private int id;
    private String text;

    public AbsoluteZekr(int id, String text) {
        this.id = id;
        this.text = text;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AbsoluteZekr)) {
            return false;
        }
        AbsoluteZekr that = (AbsoluteZekr) o;
        return id == that.id && Objects.equals(text, that.text);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, text);
    }

    @Override
    public String toString() {
        return "AbsoluteZekr{" +
                "id=" + id +
                ", text='" + text + '\'' +
                '}';
    }
}
