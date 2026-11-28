package com.example.is_lab1.services;

import com.example.is_lab1.dto.importHistory.ImportHistoryResponse;
import com.example.is_lab1.entities.Role;
import com.example.is_lab1.entities.User;
import com.example.is_lab1.entities.importHistory.ImportHistory;
import com.example.is_lab1.entities.importHistory.ImportStatus;
import com.example.is_lab1.entities.importHistory.ImportType;
import com.example.is_lab1.repositories.ImportHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ImportHistoryService {
    private final ImportHistoryRepository importHistoryRepository;
    private final ImportUploadJournal uploads;

    @Value("${app.import.demo.fail-after-flush:false}")
    private boolean failAfterFlush;

    @Transactional(readOnly = true)
    public Page<ImportHistoryResponse> getImportHistory(User user, Pageable pageable) {
        if (user.getRole() == Role.ADMIN) {
            return importHistoryRepository.findAllByOrderByStartedAtDesc(pageable)
                    .map(ImportHistoryResponse::fromEntity);
        }

        return importHistoryRepository
                .findAllByUser_IdOrderByStartedAtDesc(user.getId(), pageable)
                .map(ImportHistoryResponse::fromEntity);
    }



    @Transactional(readOnly = true)
    public FileAttachment getFile(User user, Long id) {
        return importHistoryRepository.findById(id)
                .filter(history -> user.getRole() == Role.ADMIN || user.getId().equals(history.getUser().getId()))
                .filter(history -> history.getStatus() == ImportStatus.SUCCESS && history.getObjectKey() != null)
                .map(history -> new FileAttachment(history.getObjectKey(), history.getFileName()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Файл импорта не найден"));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void saveSuccessfullyImport(User user, ImportType importType, int recordsCount, LocalDateTime startedAt,
                                      String objectKey, String filename) {
        ImportHistory history = new ImportHistory();
        history.setUser(user);
        history.setImportType(importType);
        history.setStatus(ImportStatus.SUCCESS);
        history.setRecordsCount(recordsCount);
        history.setStartedAt(startedAt);
        history.setObjectKey(objectKey);
        history.setFileName(filename);

        importHistoryRepository.save(history);
        if (failAfterFlush) {
            importHistoryRepository.flush();
            throw new IllegalStateException("Демонстрационный сбой после записи в БД");
        }
        uploads.complete(objectKey);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveFailedImport(
            User user,
            ImportType importType,
            LocalDateTime startedAt
    ) {
        ImportHistory history = new ImportHistory();

        history.setUser(user);
        history.setImportType(importType);
        history.setStatus(ImportStatus.FAILED);
        history.setRecordsCount(null);
        history.setStartedAt(startedAt);

        importHistoryRepository.save(history);
    }

    public record FileAttachment(String objectKey, String filename) {
    }
}
