package com.rboner.finance.common.error;

import com.rboner.finance.common.web.RequestIdFilter;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Renders errors raised outside Spring MVC, such as a request the firewall rejects, in the same problem+json shape
 * as the exception handler, in place of Boot's default error body.
 */
@Hidden
@RestController
class ProblemErrorController implements ErrorController {

    private final ProblemFactory problems;

    ProblemErrorController(ProblemFactory problems) {
        this.problems = problems;
    }

    @RequestMapping("${spring.web.error.path:/error}")
    ResponseEntity<ProblemDetail> error(HttpServletRequest request, HttpServletResponse response) {
        Object statusCode = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        HttpStatus status = statusCode instanceof Integer code ? HttpStatus.resolve(code) : null;
        ProblemDetail problem = status == null || status.is5xxServerError()
                ? problems.create(ErrorCode.INTERNAL_ERROR)
                : problems.create(status, status.name(), status.getReasonPhrase());
        String requestId = response.getHeader(RequestIdFilter.HEADER);
        if (requestId != null) {
            problem.setProperty("requestId", requestId);
        }
        if (request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI) instanceof String originalUri) {
            setInstance(problem, originalUri);
        }
        return ResponseEntity.status(problem.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private static void setInstance(ProblemDetail problem, String originalUri) {
        try {
            problem.setInstance(URI.create(originalUri));
        } catch (IllegalArgumentException notAUri) {
            // A rejected path such as "//" is not a valid URI, so Spring falls back to the /error path.
        }
    }
}
