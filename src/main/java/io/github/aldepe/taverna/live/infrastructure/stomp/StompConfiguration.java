package io.github.aldepe.taverna.live.infrastructure.stomp;

import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.messaging.Message;
import org.springframework.messaging.handler.invocation.HandlerMethodReturnValueHandler;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.socket.EnableWebSocketSecurity;
import org.springframework.security.messaging.access.intercept.MessageMatcherDelegatingAuthorizationManager;
import org.springframework.security.messaging.web.csrf.CsrfChannelInterceptor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

/** Commands go to /app, and what the server says comes to the queues of each device, which are only theirs. */
@Configuration(proxyBeanMethods = false)
@EnableWebSocketMessageBroker
@EnableWebSocketSecurity
@Order(Ordered.HIGHEST_PRECEDENCE)
class StompConfiguration implements WebSocketMessageBrokerConfigurer {

    /** Under /api, so the same rules as always let in only whoever is signed in. */
    static final String ADDRESS = "/api/v1/live";

    /** After three of these without a sign of life, the device is not there any more. */
    private static final long HEARTBEAT = 3_000;

    /** The longest drawing takes up less than half. */
    private static final int LONGEST_MESSAGE = 64 * 1024;

    /** What can be on its way to a slow device before giving it up for lost. The longest page takes up half of it. */
    private static final int MOST_ON_THE_WAY = 2 * 1024 * 1024;

    private final Devices devices;
    private final Doorkeeper doorkeeper;
    private final GuestBook guestBook;
    private final Pace pace;
    private final AnswerTimes answerTimes;
    private final Answers answers;
    private final TaskScheduler heartbeats;

    StompConfiguration(
            Devices devices,
            Doorkeeper doorkeeper,
            GuestBook guestBook,
            Pace pace,
            AnswerTimes answerTimes,
            @Lazy Answers answers,
            @Lazy @Qualifier("messageBrokerTaskScheduler") TaskScheduler heartbeats) {
        this.devices = devices;
        this.doorkeeper = doorkeeper;
        this.guestBook = guestBook;
        this.pace = pace;
        this.answerTimes = answerTimes;
        this.answers = answers;
        this.heartbeats = heartbeats;
    }

    /** Another website cannot connect: the browser says where it comes from, and only this one is accepted. */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry endpoints) {
        endpoints.addEndpoint(ADDRESS).addInterceptors(guestBook);
        endpoints.setPreserveReceiveOrder(true);
        endpoints.setErrorHandler(new QuietErrors());
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry broker) {
        broker.setApplicationDestinationPrefixes("/app");
        broker.enableSimpleBroker("/queue")
                .setHeartbeatValue(new long[] {HEARTBEAT, HEARTBEAT})
                .setTaskScheduler(heartbeats);
        broker.setPreservePublishOrder(true);
    }

    /** They go before the ones of the security, because this configuration has the highest precedence. */
    @Override
    public void configureClientInboundChannel(ChannelRegistration channel) {
        channel.interceptors(doorkeeper, pace, answerTimes);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration transport) {
        transport.setMessageSizeLimit(LONGEST_MESSAGE);
        transport.setSendBufferSizeLimit(MOST_ON_THE_WAY);
        transport.addDecoratorFactory(devices::watching);
    }

    @Override
    public void addReturnValueHandlers(List<HandlerMethodReturnValueHandler> handlers) {
        handlers.add(new HandlerMethodReturnValueHandler() {
            @Override
            public boolean supportsReturnType(MethodParameter type) {
                return answers.isFor(type.getParameterType());
            }

            @Override
            public void handleReturnValue(Object done, MethodParameter type, Message<?> command) {
                answers.done(command);
            }
        });
    }

    /** Tomcat cuts the messages at 8 kB unless it is told otherwise. */
    @Bean
    ServletServerContainerFactoryBean longMessages() {
        var container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(LONGEST_MESSAGE);
        return container;
    }

    /** Without this, anybody could write in the queue of another person as if they were the server. */
    @Bean
    AuthorizationManager<Message<?>> whatADeviceCanDo() {
        return MessageMatcherDelegatingAuthorizationManager.builder()
                .simpTypeMatchers(
                        SimpMessageType.CONNECT,
                        SimpMessageType.HEARTBEAT,
                        SimpMessageType.UNSUBSCRIBE,
                        SimpMessageType.DISCONNECT)
                .authenticated()
                .simpMessageDestMatchers("/app/**")
                .authenticated()
                .simpSubscribeDestMatchers(StompMessenger.NEWS_OF_EACH, Answers.ANSWERS_OF_EACH)
                .authenticated()
                .anyMessage()
                .denyAll()
                .build();
    }

    /** The same protection as the forms: connecting needs the value of the cookie in a header too. */
    @Bean
    static CsrfChannelInterceptor csrfChannelInterceptor() {
        return new CsrfChannelInterceptor();
    }
}
