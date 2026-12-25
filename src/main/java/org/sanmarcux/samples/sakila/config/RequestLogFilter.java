package org.sanmarcux.samples.sakila.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Makes one request easy to follow in the logs.
 * <ul>
 * <li>One line at the end of each request: what was asked, the answer and how long it took.</li>
 * <li>The trace id goes back in the {@code X-Trace-Id} header. Every log line of the request
 * carries the same id.</li>
 * <li>{@link #rememberUser} adds the staff member to those lines.</li>
 * </ul>
 * It runs right after the filter that starts the trace, and before security, so refused requests
 * are logged too.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestLogFilter extends OncePerRequestFilter {

    static final String TRACE_HEADER = "X-Trace-Id";

    private static final Logger LOG = LoggerFactory.getLogger(RequestLogFilter.class);
    private static final String USER = "user";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        String traceId = MDC.get("traceId");
        if (traceId != null) {
            response.setHeader(TRACE_HEADER, traceId);
        }
        try {
            chain.doFilter(request, response);
            LOG.info("{} -> {} ({} ms)", describe(request), response.getStatus(), millisSince(start));
        } catch (ServletException | IOException | RuntimeException e) {
            // Tomcat logs the stack trace as well, but only after the trace has ended.
            LOG.error("{} -> 500 ({} ms)", describe(request), millisSince(start), e);
            throw e;
        } finally {
            MDC.remove(USER);
        }
    }

    /** For the security chain, once the token has been read. */
    static void rememberUser(ServletRequest request, ServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication login = SecurityContextHolder.getContext().getAuthentication();
        if (login != null) {
            MDC.put(USER, login.getName());
        }
        chain.doFilter(request, response);
    }

    /** Line breaks are removed so that a request cannot forge log lines. */
    private static String describe(HttpServletRequest request) {
        String query = request.getQueryString();
        String target = request.getMethod() + " " + request.getRequestURI() + (query == null ? "" : "?" + query);
        return target.replaceAll("[\r\n]", "");
    }

    private static long millisSince(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
