package com.thanghub.course;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Connecting the owner's Google Drive once, and playing a part's Drive video through it. */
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

    /** Reached by a {@code <video>}, which cannot send the bearer token: the signed link in the URL is the proof. */
    @GetMapping("/stream/{driveId}")
    void stream(@PathVariable String driveId, @RequestParam long exp, @RequestParam String sig,
            @RequestHeader(value = "Range", required = false) String range, HttpServletResponse out) throws IOException {
        send("stream", driveId, exp, sig, range, false, out);
    }

    /** A PDF for the page's viewer: the same signed link, and the same one connection to Drive. */
    @GetMapping("/pdf/{driveId}")
    void pdf(@PathVariable String driveId, @RequestParam long exp, @RequestParam String sig,
            @RequestHeader(value = "Range", required = false) String range, HttpServletResponse out) throws IOException {
        send("pdf", driveId, exp, sig, range, true, out);
    }

    private void send(String kind, String driveId, long exp, String sig, String range, boolean pdf,
            HttpServletResponse out) throws IOException {
        if (!driveId.matches("[A-Za-z0-9_-]{10,100}") || !drive.valid(kind, driveId, exp, sig)) {
            out.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        drive.play(driveId, range, pdf, out);
    }
}
