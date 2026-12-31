package com.bayoumi.services.azkar;

import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.storage.repository.AbsoluteZekrRecord;
import com.bayoumi.storage.repository.AbsoluteZekrRepository;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Pure Java service managing absolute azkar persistence and an immutable notification snapshot.
 */
public class AbsoluteAzkarService {

    private static AbsoluteAzkarService instance;

    private final AbsoluteZekrRepository repository;
    private volatile List<AbsoluteZekr> snapshot = Collections.emptyList();
    private int currentIndex = 0;

    public AbsoluteAzkarService(AbsoluteZekrRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository must not be null");
    }

    public static synchronized AbsoluteAzkarService getInstance() {
        if (instance == null) {
            instance = new AbsoluteAzkarService(new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con));
        }
        return instance;
    }

    public List<AbsoluteZekr> reload() throws SQLException {
        final List<AbsoluteZekrRecord> records = repository.findAll();
        final List<AbsoluteZekr> loaded = new ArrayList<>(records.size());
        for (AbsoluteZekrRecord record : records) {
            loaded.add(new AbsoluteZekr(record.getId(), record.getText()));
        }
        final List<AbsoluteZekr> immutable = Collections.unmodifiableList(loaded);
        synchronized (this) {
            this.snapshot = immutable;
            if (immutable.isEmpty()) {
                this.currentIndex = 0;
            } else if (this.currentIndex >= immutable.size()) {
                this.currentIndex = 0;
            }
        }
        return immutable;
    }

    public List<AbsoluteZekr> getSnapshot() {
        return snapshot;
    }

    public synchronized Optional<AbsoluteZekr> nextZekr() {
        final List<AbsoluteZekr> current = snapshot;
        if (current.isEmpty()) {
            return Optional.empty();
        }
        if (currentIndex < 0 || currentIndex >= current.size()) {
            currentIndex = 0;
        }
        final AbsoluteZekr item = current.get(currentIndex);
        currentIndex = (currentIndex + 1) % current.size();
        return Optional.of(item);
    }

    public Optional<AbsoluteZekr> randomZekr(Random random) {
        final List<AbsoluteZekr> current = snapshot;
        if (current.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(current.get(random.nextInt(current.size())));
    }

    public void add(String text) throws SQLException {
        repository.insert(text);
    }

    public void update(int id, String text) throws SQLException {
        repository.updateText(id, text);
    }

    public void delete(int id) throws SQLException {
        repository.deleteById(id);
    }

    public void deleteAll() throws SQLException {
        repository.deleteAll();
    }

    public void restoreDefaults() throws SQLException {
        repository.restoreDefaults();
    }
}
