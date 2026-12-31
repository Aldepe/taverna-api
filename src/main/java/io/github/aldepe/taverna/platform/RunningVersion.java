package io.github.aldepe.taverna.platform;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Component;

/** Which version this is. A page that was open before an update finds out with it that there is another one. */
@Component
public final class RunningVersion {

    private final String name;

    /** An editor that runs the class directly does not write the build information. */
    RunningVersion(ObjectProvider<BuildProperties> build) {
        this.name = build.stream().map(BuildProperties::getVersion).findFirst().orElse("development");
    }

    public String name() {
        return name;
    }
}
