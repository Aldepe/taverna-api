package io.github.aldepe.taverna.platform;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** How to run one of the scripts that come with Taverna. */
public final class PowerShell {

    private PowerShell() {}

    /** The one of Windows, wherever Windows is. Another program with the same name could be anywhere else. */
    private static Path program() {
        var windows = Optional.ofNullable(System.getenv("SystemRoot")).orElse("C:\\Windows");
        return Path.of(windows, "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
    }

    /** Each word is an argument of its own, so nothing that is in one of them can become another order. */
    public static List<String> run(String script, String... words) {
        var command = new ArrayList<>(
                List.of(program().toString(), "-NoProfile", "-ExecutionPolicy", "RemoteSigned", "-File", script));
        command.addAll(List.of(words));
        return List.copyOf(command);
    }
}
