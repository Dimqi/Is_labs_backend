package com.example.is_lab1.controllers;

import com.example.is_lab1.dto.importHistory.ImportHistoryResponse;
import com.example.is_lab1.entities.User;
import com.example.is_lab1.services.ImportHistoryService;
import com.example.is_lab1.services.ImportFileStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/importHistory")
@RequiredArgsConstructor
public class ImportHistoryController {

    private final ImportHistoryService importHistoryService;
    private final ImportFileStorage storage;

    @GetMapping
    public Page<ImportHistoryResponse> getImportHistory(@AuthenticationPrincipal User user, Pageable pageable
    ) {
        return importHistoryService.getImportHistory(user, pageable);
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<InputStreamResource> download(@AuthenticationPrincipal User user, @PathVariable Long id) {
        var attachment = importHistoryService.getFile(user, id);
        var contents = storage.get(attachment.objectKey());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(attachment.filename(), StandardCharsets.UTF_8).build().toString())
                .contentLength(contents.response().contentLength())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new InputStreamResource(contents));
    }
}
