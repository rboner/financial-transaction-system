package com.rboner.finance.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.RequestDispatcher;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.server.ResponseStatusException;

class ServerErrorProblemTest {

    private final ProblemFactory problems = new ProblemFactory(Clock.systemUTC());

    @Test
    void aFrameworkServerErrorIsAnInternalErrorWithoutFrameworkText() {
        ResponseEntity<ProblemDetail> response = new GlobalExceptionHandler(problems, new StaticMessageSource())
                .handleUnexpected(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "upstream secret"));

        assertInternalError(response);
        assertThat(String.valueOf(response.getBody())).doesNotContain("upstream secret");
    }

    @Test
    void aServerErrorOnTheErrorDispatchIsAnInternalError() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 503);

        assertInternalError(new ProblemErrorController(problems).error(request, new MockHttpServletResponse()));
    }

    private static void assertInternalError(ResponseEntity<ProblemDetail> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        ProblemDetail problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getProperties()).containsEntry("code", ErrorCode.INTERNAL_ERROR.name());
        assertThat(problem.getDetail()).isEqualTo(ErrorCode.INTERNAL_ERROR.defaultMessage());
    }
}
