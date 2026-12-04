package com.thanghub.expense;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/expense")
class BackupController {
    record FileView(LocalDate day, Instant createdAt, long size, int entries) {}

    record FailureView(String reason, Instant at) {}

    record StatusView(boolean configured, boolean auto, boolean upToDate, FailureView failure, List<FileView> files) {}

    private final BackupService service;

    BackupController(BackupService service) {
        this.service = service;
    }

    @GetMapping("/export")
    ResponseEntity<byte[]> export() {
        return download(service.current());
    }

    @GetMapping("/backup")
    StatusView status() {
        return view(service.status());
    }

    @PostMapping("/backup")
    StatusView backUpNow() {
        return view(service.backUpNow());
    }

    @GetMapping("/backup/{day}")
    ResponseEntity<byte[]> stored(@PathVariable LocalDate day) {
        return download(service.stored(day));
    }

    private static ResponseEntity<byte[]> download(BackupService.File file) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(ExportWorkbook.TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("chi-tieu-" + file.day() + ".xlsx").build().toString())
                .cacheControl(CacheControl.noStore())
                .body(file.content());
    }

    private static StatusView view(BackupService.Status s) {
        return new StatusView(s.configured(), s.auto(), s.upToDate(),
                s.failure() == null ? null : new FailureView(s.failure().reason(), s.failure().at()),
                s.files().stream().map(b -> new FileView(b.getDay(), b.getCreatedAt(), b.getSizeBytes(), b.getEntries()))
                        .toList());
    }
}
