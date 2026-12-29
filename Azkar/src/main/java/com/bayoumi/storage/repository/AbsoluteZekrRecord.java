package com.bayoumi.storage.repository;

public final class AbsoluteZekrRecord {
    private final int id;
    private final String text;

    public AbsoluteZekrRecord(int id, String text) {
        this.id = id;
        this.text = text;
    }

    public int getId() {
        return id;
    }

    public String getText() {
        return text;
    }
}
