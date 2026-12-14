package com.thanghub.course;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Connecting the owner's Google Drive once, so the AI can read a part's PDF. */
@RestController
@RequestMapping("/api/v1/course/drive")
class DriveController {
    record Consent(String url) {}

    record ConnectBody(String returnTo) {}

    private final DriveAccess drive;

    DriveController(DriveAccess drive) {
        this.drive = drive;
    }

    @GetMapping
    DriveAccess.Status status() {
        return drive.status();
    }

    @PostMapping("/connect")
    Consent connect(@RequestBody(required = false) ConnectBody body) {
        return new Consent(drive.begin(body == null ? null : body.returnTo()));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void disconnect() {
        drive.disconnect();
    }

    /** Reached by the browser coming back from Google, so without a bearer token: the one-time state guards it. */
    @GetMapping("/callback")
    ResponseEntity<Void> callback(@RequestParam(required = false) String code,
            @RequestParam(required = false) String state) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(drive.finish(code, state))).build();
    }

}
