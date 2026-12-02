package com.thanghub.core.auth;

import com.thanghub.core.AppProperties;
import com.thanghub.core.common.UuidV7;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** After Google confirms who the person is: let in only the allowed, verified email. */
@Component
public class OidcLoginSuccessHandler implements AuthenticationSuccessHandler {
    private static final Logger log = LoggerFactory.getLogger(OidcLoginSuccessHandler.class);
    static final String REFRESH_COOKIE = "refresh_token";
    static final String COOKIE_PATH = "/api/v1/auth";

    private final AppProperties props;
    private final CoreUserRepository users;
    private final SessionService sessions;

    public OidcLoginSuccessHandler(AppProperties props, CoreUserRepository users, SessionService sessions) {
        this.props = props;
        this.users = users;
        this.sessions = sessions;
    }

    @Override
    @Transactional
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        // The Google login only proves identity; we keep our own session, not the HTTP session.
        SecurityContextHolder.clearContext();
        HttpSession http = request.getSession(false);
        if (http != null) {
            http.invalidate();
        }

        if (!(authentication.getPrincipal() instanceof OidcUser oidc) || !isAllowed(oidc)) {
            log.warn("Login rejected: email not allowed or not verified");
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.TEXT_HTML_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("<!doctype html><meta charset=utf-8><title>403</title>"
                    + "<h1>403 — Tài khoản này không được phép truy cập</h1>"
                    + "<p><a href=\"" + props.frontendUrl() + "\">Quay lại</a></p>");
            return;
        }

        CoreUser user = users.findByEmail(oidc.getEmail().toLowerCase(Locale.ROOT)).orElseGet(
                () -> new CoreUser(UuidV7.next(), oidc.getEmail().toLowerCase(Locale.ROOT), oidc.getFullName()));
        user.setName(oidc.getFullName());
        users.save(user);

        SessionService.Started started = sessions.start(user.getId());
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, started.rawToken())
                .httpOnly(true)
                .secure(props.refresh().cookieSecure())
                .sameSite("Lax")
                .path(COOKIE_PATH)
                .maxAge(props.refresh().ttl())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        response.sendRedirect(props.frontendUrl());
    }

    private boolean isAllowed(OidcUser oidc) {
        String allowed = props.allowedEmail();
        return allowed != null
                && !allowed.isBlank()
                && oidc.getEmail() != null
                && Boolean.TRUE.equals(oidc.getEmailVerified())
                && allowed.trim().equalsIgnoreCase(oidc.getEmail());
    }
}
