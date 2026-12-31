package io.github.aldepe.taverna.status.infrastructure.rest;

import io.github.aldepe.taverna.live.Announcements;
import io.github.aldepe.taverna.platform.Caller;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * What the scripts that open and close Taverna need to ask. They are not signed in, so they show a secret that is only in
 * the settings of this PC. For anybody else there is nothing here, and that is what the answer says.
 */
@RestController
@Hidden
@RequestMapping(path = "/api/v1/control", produces = MediaType.APPLICATION_JSON_VALUE)
class ControlController {

    private static final String SECRET = "X-Taverna-Control";

    private final Announcements announcements;
    private final Clock clock;
    private final byte[] secret;

    ControlController(Announcements announcements, Clock clock, @Value("${taverna.control-secret:}") String secret) {
        this.announcements = announcements;
        this.clock = clock;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @ModelAttribute
    void onlyTheScripts(HttpServletRequest request) {
        var shown = request.getHeader(SECRET);
        var isRight = secret.length > 0
                && shown != null
                && MessageDigest.isEqual(shown.getBytes(StandardCharsets.UTF_8), secret);
        if (!isRight || !Caller.of(request).isNear()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/people")
    PeopleInsideResponse people() {
        return new PeopleInsideResponse(announcements.whoIsInside());
    }

    @PostMapping("/closing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void closing(@Valid @RequestBody ClosingRequest body) {
        announcements.closing(clock.instant().plusSeconds(body.seconds()), body.comesBack());
    }

    record PeopleInsideResponse(List<String> people) {}

    record ClosingRequest(@Min(0) @Max(3600) int seconds, boolean comesBack) {}
}
