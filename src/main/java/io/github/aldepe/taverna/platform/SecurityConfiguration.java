package io.github.aldepe.taverna.platform;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.header.writers.CrossOriginResourcePolicyHeaderWriter.CrossOriginResourcePolicy;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

/** The API is closed unless it is listed here. */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    private static final String[] API_DOCS = {"/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"};

    private static final String[] OPEN_TO_READ = {"/api/v1/status", "/api/v1/session", "/actuator/health/**"};

    /** What people do before they are signed in. Each one checks a password or a secret, or limits how often it works. */
    private static final String[] OPEN_TO_SEND = {
        "/api/v1/session",
        "/api/v1/sign-ups",
        "/api/v1/accounts",
        "/api/v1/email-links/check",
        "/api/v1/password-resets",
        "/api/v1/password-resets/completion",
        "/api/v1/invitations/preview"
    };

    /** What the scripts of this PC ask for. They show a secret in a header, which no website could make a browser send. */
    private static final String FOR_THE_SCRIPTS = "/api/v1/control/**";

    /** Angular writes the styles of each component into the page, so inline styles have to be allowed. */
    private static final String CONTENT_POLICY =
            "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
                    + "img-src 'self' data: blob:; font-src 'self'; connect-src 'self'; "
                    + "base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    /** Taverna never asks for any of this, so nobody can ask for it in its name. */
    private static final String NOT_NEEDED =
            "camera=(), microphone=(), geolocation=(), payment=(), usb=(), serial=(), bluetooth=(), display-capture=()";

    @Bean
    SecurityFilterChain http(
            HttpSecurity http,
            SecurityContextRepository whoIsSignedIn,
            @Value("${springdoc.api-docs.enabled}") boolean docs)
            throws Exception {
        return http.authorizeHttpRequests(requests -> {
                    // An error page must keep its own status instead of turning into a 401.
                    requests.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
                    requests.requestMatchers(HttpMethod.GET, OPEN_TO_READ).permitAll();
                    requests.requestMatchers(HttpMethod.POST, OPEN_TO_SEND).permitAll();
                    // Signing out twice is not an error.
                    requests.requestMatchers(HttpMethod.DELETE, "/api/v1/session")
                            .permitAll();
                    requests.requestMatchers(FOR_THE_SCRIPTS).permitAll();
                    if (docs) {
                        requests.requestMatchers(HttpMethod.GET, API_DOCS).permitAll();
                    }
                    requests.requestMatchers("/api/**", "/actuator/**", "/v3/**", "/swagger-ui/**")
                            .authenticated();
                    // What is left are the files of the web itself.
                    requests.requestMatchers(HttpMethod.GET, "/**").permitAll();
                    requests.anyRequest().authenticated();
                })
                .securityContext(context -> context.securityContextRepository(whoIsSignedIn))
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfCookie()).ignoringRequestMatchers(FOR_THE_SCRIPTS))
                .headers(headers -> headers.contentSecurityPolicy(policy -> policy.policyDirectives(CONTENT_POLICY))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
                        // No other page can put what is here inside of itself.
                        .crossOriginResourcePolicy(resource -> resource.policy(CrossOriginResourcePolicy.SAME_ORIGIN))
                        .permissionsPolicyHeader(permissions -> permissions.policy(NOT_NEEDED))
                        // When it is on the Internet, the search engines find it too.
                        .addHeaderWriter(new StaticHeadersWriter("X-Robots-Tag", "noindex")))
                .exceptionHandling(
                        errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .build();
    }

    /** The web reads this cookie and repeats it in a header, which another website cannot do. */
    private static CookieCsrfTokenRepository csrfCookie() {
        var repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieCustomizer(cookie -> cookie.sameSite("Strict"));
        return repository;
    }
}
