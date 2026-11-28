package com.example.is_lab1.services;

import com.example.is_lab1.entities.importHistory.ImportType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.UUID;

@Slf4j
@Service
public class ImportUploadJournal {
    private static final String RECORD_FAILURE = """
            RETURNING user_id, import_type, started_at
            )
            INSERT INTO import_history (user_id, status, import_type, started_at)
            SELECT user_id, 'FAILED', import_type, started_at FROM aborted
            """;

    private final JdbcTemplate jdbc;
    private final ImportFileStorage storage;
    private final Duration abandonAfter;

    public ImportUploadJournal(JdbcTemplate jdbc, ImportFileStorage storage,
                               @Value("${app.import.abandon-after}") Duration abandonAfter) {
        this.jdbc = jdbc;
        this.storage = storage;
        this.abandonAfter = abandonAfter;
    }

    public String prepare(long userId, ImportType type, LocalDateTime startedAt) {
        String key = ImportFileStorage.PREFIX + UUID.randomUUID() + ".json";
        jdbc.update("""
                INSERT INTO import_uploads (object_key, state, user_id, import_type, started_at)
                VALUES (?, 'PENDING', ?, ?, ?)
                """, key, userId, type.name(), startedAt);
        return key;
    }

    public void complete(String key) {
        // JdbcTemplate uses the same bound connection as the import's EclipseLink transaction.
        int updated = jdbc.update("""
                UPDATE import_uploads SET state = 'COMMITTED'
                WHERE object_key = ? AND state = 'PENDING'
                """, key);
        if (updated != 1) {
            throw new IllegalStateException("Срок подготовки импорта истёк");
        }
    }

    public void abort(String key) {
        int updated = jdbc.update("""
                WITH aborted AS (
                UPDATE import_uploads SET state = 'ABORTED'
                WHERE object_key = ? AND state = 'PENDING'
                """ + RECORD_FAILURE, key);
        if (updated == 1) {
            deleteAborted(key);
        }
    }

    @Scheduled(fixedDelayString = "${app.import.cleanup-interval}")
    public void reconcile() {
        jdbc.update("""
                WITH aborted AS (
                UPDATE import_uploads SET state = 'ABORTED'
                WHERE state = 'PENDING' AND created_at < ?
                """ + RECORD_FAILURE, OffsetDateTime.now().minus(abandonAfter));
        var aborted = new HashSet<>(jdbc.queryForList(
                "SELECT object_key FROM import_uploads WHERE state = 'ABORTED'", String.class));
        if (aborted.isEmpty()) {
            return;
        }
        // Keep cancellation records so a PUT that finishes after a client timeout is also collected.
        for (S3Object object : storage.listImports()) {
            if (aborted.contains(object.key())) {
                deleteAborted(object.key());
            }
        }
    }

    private void deleteAborted(String key) {
        try {
            storage.delete(key);
        } catch (RuntimeException exception) {
            log.warn("Could not delete aborted import {}, will retry", key, exception);
        }
    }
}
