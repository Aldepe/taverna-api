package io.github.aldepe.taverna.status.infrastructure.notices;

import io.github.aldepe.taverna.status.Trouble;
import io.github.aldepe.taverna.status.application.GiveNotice;
import io.github.aldepe.taverna.status.application.NoticePort;
import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

/** The script that shows a notification of Windows. */
@Component
@ConditionalOnExpression("!'${taverna.notice-script:}'.isBlank()")
class ScriptedNotices implements NoticePort {

    private static final Logger LOG = LoggerFactory.getLogger(ScriptedNotices.class);

    private final String script;

    ScriptedNotices(@Value("${taverna.notice-script}") String script) {
        this.script = script;
    }

    /** Nobody waits for it, because it is only a notification. */
    @Override
    public void show(Trouble trouble) {
        try {
            new ProcessBuilder(
                            "powershell.exe",
                            "-NoProfile",
                            "-ExecutionPolicy",
                            "RemoteSigned",
                            "-File",
                            script,
                            "-About",
                            trouble.name())
                    .redirectErrorStream(true)
                    .redirectOutput(Redirect.DISCARD)
                    .start();
        } catch (IOException error) {
            LOG.warn("The notification about {} could not be shown", trouble, error);
        }
    }

    @Bean
    static GiveNotice giveNotice(NoticePort notices, Clock clock) {
        return new GiveNotice(notices, clock);
    }
}
