package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.RuleFamily;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.Objects;

@JsonInclude(Include.NON_NULL)
@Schema(description = "A piece of the rules")
public record RuleView(
        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        RuleFamily family,

        @Schema(description = "What it is, or the chapter where it was")
        String group,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "With a few marks of Markdown, and tables")
        String text) {

    public static RuleView of(Rule rule) {
        return new RuleView(rule.family(), rule.group().isEmpty() ? null : rule.group(), rule.text());
    }

    public Rule toRule() {
        return new Rule(family, Objects.requireNonNullElse(group, ""), text);
    }
}
