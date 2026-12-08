package com.thanghub.calendar;

import com.thanghub.core.AppProperties;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/calendar/google")
class GoogleController {
    record Consent(String url) {}

    private final GoogleSync sync;
    private final String frontendUrl;

    GoogleController(GoogleSync sync, AppProperties app) {
        this.sync = sync;
        this.frontendUrl = app.frontendUrl();
    }

    @GetMapping
    GoogleSync.Status status() {
        return sync.status();
    }

    @PostMapping("/connect")
    Consent connect() {
        return new Consent(sync.begin());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void disconnect() {
        sync.disconnect();
    }

    /** Reached by the browser coming back from Google, so without a bearer token: the one-time state guards it. */
    @GetMapping("/callback")
    ResponseEntity<Void> callback(@RequestParam(required = false) String code, @RequestParam(required = false) String state) {
        String outcome = sync.finish(code, state) ? "connected" : "failed";
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(frontendUrl + "/calendar?google=" + outcome)).build();
    }
}
