package za.co.kasiconnect.common.error;

import java.net.URI;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Adds the fields every error response carries on top of RFC 9457. */
final class Problems {

    private Problems() {
    }

    static ProblemDetail of(HttpStatusCode status, String code, String detail) {
        return decorate(ProblemDetail.forStatusAndDetail(status, detail), code);
    }

    static ProblemDetail decorate(ProblemDetail problem, String code) {
        if (problem.getInstance() == null
                && RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            problem.setInstance(URI.create(attributes.getRequest().getRequestURI()));
        }
        problem.setProperty("code", code);
        problem.setProperty("traceId", MDC.get(TraceIdFilter.MDC_KEY));
        return problem;
    }

    static String defaultCode(HttpStatusCode status) {
        HttpStatus known = HttpStatus.resolve(status.value());
        return known == null ? "ERROR" : known.name();
    }
}
