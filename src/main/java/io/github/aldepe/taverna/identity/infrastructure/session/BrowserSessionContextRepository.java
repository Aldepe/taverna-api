package io.github.aldepe.taverna.identity.infrastructure.session;

import io.github.aldepe.taverna.identity.SignedInAccount;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.context.DeferredSecurityContext;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/** Tells Spring Security who is signed in. It only looks at the session when somebody asks. */
@Component
class BrowserSessionContextRepository implements SecurityContextRepository {

    private final BrowserSession sessions;

    BrowserSessionContextRepository(BrowserSession sessions) {
        this.sessions = sessions;
    }

    @Override
    public DeferredSecurityContext loadDeferredContext(HttpServletRequest request) {
        return new DeferredContext(request);
    }

    @Override
    @SuppressWarnings("deprecation")
    public SecurityContext loadContext(HttpRequestResponseHolder holder) {
        return loadDeferredContext(holder.getRequest()).get();
    }

    /** Signing in writes the session by itself. */
    @Override
    public void saveContext(SecurityContext context, HttpServletRequest request, HttpServletResponse response) {}

    @Override
    public boolean containsContext(HttpServletRequest request) {
        return sessions.read(request).isPresent();
    }

    /** Whoever only has to tell people apart can use its name, which is their account. */
    private static final class SignedIn extends AbstractAuthenticationToken {

        private static final long serialVersionUID = 1L;

        private final transient SignedInAccount who;

        SignedIn(SignedInAccount who) {
            super(List.of());
            this.who = who;
            setAuthenticated(true);
        }

        @Override
        public Object getCredentials() {
            return null;
        }

        @Override
        public Object getPrincipal() {
            return who;
        }

        @Override
        public String getName() {
            return who.id().toString();
        }
    }

    private final class DeferredContext implements DeferredSecurityContext {

        private final HttpServletRequest request;
        private SecurityContext context;
        private boolean generated;

        DeferredContext(HttpServletRequest request) {
            this.request = request;
        }

        @Override
        public SecurityContext get() {
            if (context == null) {
                context = SecurityContextHolder.createEmptyContext();
                var account = sessions.read(request);
                account.map(SignedIn::new).ifPresent(context::setAuthentication);
                generated = account.isEmpty();
            }
            return context;
        }

        @Override
        public boolean isGenerated() {
            get();
            return generated;
        }
    }
}
