package com.example.is_lab1.services;

import com.example.is_lab1.dto.flat.FlatResponse;
import com.example.is_lab1.dto.house.HouseResponse;
import com.example.is_lab1.entities.User;
import com.example.is_lab1.entities.importHistory.ImportType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class ImportCoordinator {
    private final HouseService houseService;
    private final ImportHistoryService importHistoryService;
    private final FlatService flatService;
    private final ImportFileStorage storage;
    private final ImportUploadJournal uploads;
    private final Duration pauseAfterUpload;

    public ImportCoordinator(HouseService houseService, ImportHistoryService importHistoryService,
                             FlatService flatService, ImportFileStorage storage, ImportUploadJournal uploads,
                             @Value("${app.import.demo.pause-after-upload:0s}") Duration pauseAfterUpload) {
        this.houseService = houseService;
        this.importHistoryService = importHistoryService;
        this.flatService = flatService;
        this.storage = storage;
        this.uploads = uploads;
        this.pauseAfterUpload = pauseAfterUpload;
    }

    public List<HouseResponse> importHousesFromFile(User user, MultipartFile file) throws IOException {
        return run(user, ImportType.HOUSE, file,
                (startedAt, key, name) -> houseService.importHousesFromFile(user, file, startedAt, key, name));
    }

    public List<FlatResponse> importFlatsFromFile(User user, MultipartFile file) throws IOException {
        return run(user, ImportType.FLAT, file,
                (startedAt, key, name) -> flatService.importFlatsFromFile(user, file, startedAt, key, name));
    }

    private <T> List<T> run(User user, ImportType type, MultipartFile file, ImportWork<T> work) throws IOException {
        LocalDateTime startedAt = LocalDateTime.now();
        String key = null;
        try {
            byte[] original = file.getBytes();
            String filename = attachmentName(file.getOriginalFilename());
            key = uploads.prepare(user.getId(), type, startedAt);
            storage.put(key, original);
            pauseForDemo(key);
            return work.execute(startedAt, key, filename);
        } catch (IOException | RuntimeException exception) {
            try {
                // An ambiguous commit can leave the row COMMITTED. Keep the file in that case.
                if (key == null) {
                    importHistoryService.saveFailedImport(user, type, startedAt);
                } else {
                    uploads.abort(key);
                }
            } catch (RuntimeException recoveryError) {
                log.warn("Could not resolve failed import {}", key, recoveryError);
                exception.addSuppressed(recoveryError);
            }
            throw exception;
        }
    }

    private void pauseForDemo(String key) {
        if (pauseAfterUpload.isZero()) {
            return;
        }
        log.info("Demo pause after uploading {}", key);
        try {
            Thread.sleep(pauseAfterUpload.toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Импорт прерван", exception);
        }
    }

    private String attachmentName(String original) {
        if (original == null) {
            return "import.json";
        }
        String path = original.replace('\\', '/');
        String name = path.substring(path.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").strip();
        return name.isBlank() || name.length() > 255 ? "import.json" : name;
    }

    @FunctionalInterface
    private interface ImportWork<T> {
        List<T> execute(LocalDateTime startedAt, String key, String filename) throws IOException;
    }
}
