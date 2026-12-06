package kz.kbtu.onlinecourses.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import org.slf4j.MDC;

import java.io.IOException;
import java.util.UUID;

/** Preserve the Gateway's UUID correlation id; create one for direct/local requests. */
public class CorrelationIdFilter extends OncePerRequestFilter {
    public static final String HEADER = "X-Correlation-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String correlationId;
        try {
            correlationId = UUID.fromString(request.getHeader(HEADER)).toString();
        } catch (RuntimeException missingOrInvalid) {
            correlationId = UUID.randomUUID().toString();
        }
        response.setHeader(HEADER, correlationId);
        MDC.put("correlationId", correlationId);
        try {
            chain.doFilter(new CorrelationRequest(request, correlationId), response);
        } finally {
            MDC.remove("correlationId");
        }
    }

    private static final class CorrelationRequest extends HttpServletRequestWrapper {
        private final String value;
        private CorrelationRequest(HttpServletRequest request, String value) { super(request); this.value = value; }
        @Override public String getHeader(String name) {
            return HEADER.equalsIgnoreCase(name) ? value : super.getHeader(name);
        }
    }
}
