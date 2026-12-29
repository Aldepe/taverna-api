package io.github.aldepe.taverna.identity.infrastructure.session;

import io.github.aldepe.taverna.identity.SessionEnd;
import io.github.aldepe.taverna.identity.application.OpenSessionsPort;
import io.github.aldepe.taverna.shared.AccountId;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/** All the sessions of an account, wherever they are open. */
@Component
public class OpenSessions implements OpenSessionsPort {

    private final FindByIndexNameSessionRepository<? extends Session> sessions;
    private final List<SessionEnd> others;

    OpenSessions(FindByIndexNameSessionRepository<? extends Session> sessions, List<SessionEnd> others) {
        this.sessions = sessions;
        this.others = List.copyOf(others);
    }

    /** The one that was used last goes first. */
    public List<OpenSession> of(AccountId account) {
        return sessions.findByPrincipalName(account.toString()).values().stream()
                .map(session -> new OpenSession(
                        publicIdOf(session),
                        session.getAttribute(BrowserSession.BROWSER),
                        session.getCreationTime(),
                        session.getLastAccessedTime()))
                .sorted(Comparator.comparing(OpenSession::lastUsedAt).reversed())
                .toList();
    }

    public void close(AccountId account, UUID session) {
        closeIf(account, session::equals);
    }

    @Override
    public void closeAll(AccountId account) {
        closeIf(account, session -> true);
    }

    @Override
    public void closeAllExcept(AccountId account, UUID session) {
        closeIf(account, Predicate.not(session::equals));
    }

    private void closeIf(AccountId account, Predicate<UUID> chosen) {
        for (var session :
                List.copyOf(sessions.findByPrincipalName(account.toString()).values())) {
            var id = publicIdOf(session);
            if (chosen.test(id)) {
                sessions.deleteById(session.getId());
                others.forEach(module -> module.ended(id));
            }
        }
    }

    private static UUID publicIdOf(Session session) {
        return UUID.fromString(session.getRequiredAttribute(BrowserSession.PUBLIC_ID));
    }
}
