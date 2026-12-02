package com.thanghub.core.auth;

import com.thanghub.core.AppProperties;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final SessionService sessions;
    private final JwtService jwt;
    private final CoreUserRepository users;
    private final AppProperties props;

    public AuthController(SessionService sessions, JwtService jwt, CoreUserRepository users, AppProperties props) {
        this.sessions = sessions;
        this.jwt = jwt;
        this.users = users;
        this.props = props;
    }

    @PostMapping("/auth/refresh")
    public ResponseEntity<?> refresh(
            @CookieValue(name = OidcLoginSuccessHandler.REFRESH_COOKIE, required = false) String raw) {
        return sessions.findActive(raw)
                .filter(s -> users.findById(s.getUserId()).map(u -> isAllowed(u.getEmail())).orElse(false))
                .<ResponseEntity<?>>map(s -> ResponseEntity.ok(
                        Map.of("accessToken", jwt.accessToken(s.getUserId(), s.getId()),
                                "expiresIn", props.jwt().accessTtl().toSeconds())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Phiên không hợp lệ hoặc đã hết hạn")));
    }

    /** The owner may change ALLOWED_EMAIL; sessions of anyone else stop refreshing. */
    private boolean isAllowed(String email) {
        String allowed = props.allowedEmail();
        return allowed != null && !allowed.isBlank() && allowed.trim().equalsIgnoreCase(email);
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = OidcLoginSuccessHandler.REFRESH_COOKIE, required = false) String raw,
            HttpServletResponse response) {
        sessions.revoke(raw);
        ResponseCookie clear = ResponseCookie.from(OidcLoginSuccessHandler.REFRESH_COOKIE, "")
                .httpOnly(true)
                .secure(props.refresh().cookieSecure())
                .sameSite("Lax")
                .path(OidcLoginSuccessHandler.COOKIE_PATH)
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, clear.toString());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal Jwt token) {
        return users.findById(java.util.UUID.fromString(token.getSubject()))
                .<ResponseEntity<?>>map(u -> ResponseEntity.ok(Map.of("email", u.getEmail(),
                        "name", u.getName() == null ? "" : u.getName())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Người dùng không tồn tại")));
    }
}
