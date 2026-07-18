package com.dailycollection.util;

import com.dailycollection.common.constants.RequestConstants;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
public class RequestContext {

    private final ObjectProvider<HttpServletRequest> requestProvider;

    public RequestContext(ObjectProvider<HttpServletRequest> requestProvider) {
        this.requestProvider = requestProvider;
    }

    public String requestId() {
        HttpServletRequest request = requestProvider.getIfAvailable();
        if (request == null) {
            return "system";
        }
        return Optional.ofNullable(request.getAttribute(RequestConstants.REQUEST_ID_HEADER))
            .map(String::valueOf)
            .orElse("system");
    }

    public String ipAddress() {
        HttpServletRequest request = requestProvider.getIfAvailable();
        if (request == null) {
            return "";
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    public String userAgent() {
        HttpServletRequest request = requestProvider.getIfAvailable();
        if (request == null) {
            return "";
        }
        return Optional.ofNullable(request.getHeader("User-Agent")).orElse("");
    }

    public String path() {
        HttpServletRequest request = requestProvider.getIfAvailable();
        if (request == null) {
            return "";
        }
        return request.getRequestURI();
    }
}
