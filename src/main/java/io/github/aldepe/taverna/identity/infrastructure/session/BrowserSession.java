package io.github.aldepe.taverna.identity.infrastructure.session;

import io.github.aldepe.taverna.identity.SessionEnd;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.AccountId;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.stereotype.Component;

/** What Taverna writes in a session. Only texts, so that no update leaves behind sessions that cannot be read. */
@Component
public class BrowserSession {

    /** Spring Session looks for the sessions of an account by this attribute. */
    static final String ACCOUNT = FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME;

    /** The real identifier of the session opens the account, so each one has another that can be shown. */
    static final String PUBLIC_ID = "taverna.id";

    static final String BROWSER = "taverna.browser";

    private static final int MAX_BROWSER_LENGTH = 300;

    private final List<SessionEnd> others;

    BrowserSession(List<SessionEnd> others) {
        this.others = List.copyOf(others);
    }

    /** A session from before signing in is never reused. */
    public void open(HttpServletRequest request, AccountId account) {
        close(request);
        var session = request.getSession(true);
        session.setAttribute(ACCOUNT, account.toString());
        session.setAttribute(PUBLIC_ID, UUID.randomUUID().toString());
        var browser = request.getHeader(HttpHeaders.USER_AGENT);
        if (browser != null) {
            session.setAttribute(BROWSER, browser.substring(0, Math.min(browser.length(), MAX_BROWSER_LENGTH)));
        }
    }

    public void close(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null) {
            var closed = read(request);
            session.invalidate();
            closed.ifPresent(who -> others.forEach(module -> module.ended(who.session())));
        }
    }

    Optional<SignedInAccount> read(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session == null
                || !(session.getAttribute(ACCOUNT) instanceof String account)
                || !(session.getAttribute(PUBLIC_ID) instanceof String id)) {
            return Optional.empty();
        }
        return Optional.of(new SignedInAccount(new AccountId(UUID.fromString(account)), UUID.fromString(id)));
    }
}
