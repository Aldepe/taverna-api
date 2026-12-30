package io.github.aldepe.taverna.platform;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Amount;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Change.Degree;
import io.github.aldepe.taverna.rulebook.Change.Field;
import io.github.aldepe.taverna.rulebook.Change.Grade;
import io.github.aldepe.taverna.rulebook.Change.On;
import io.github.aldepe.taverna.rulebook.Change.Sense;
import io.github.aldepe.taverna.rulebook.Change.Target;
import io.github.aldepe.taverna.rulebook.Change.Way;
import io.github.aldepe.taverna.rulebook.Change.When;
import io.github.aldepe.taverna.rulebook.Choice;
import io.github.aldepe.taverna.rulebook.DiceRule;
import io.github.aldepe.taverna.rulebook.Free;
import io.github.aldepe.taverna.rulebook.Rest;
import io.github.aldepe.taverna.rulebook.RollRule;
import io.github.aldepe.taverna.rulebook.RollRule.Purpose;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** All of them have the same shape, so that somebody can write one by filling in only what its kind needs. */
@JsonInclude(Include.NON_NULL)
@Schema(description = "What a feature does to the numbers of a character. Each kind only uses some of these")
public record ChangeView(
        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        ChangeKind kind,

        @Schema(description = "From this level. Missing when it is from the beginning")
        Integer level,

        @Schema(enumAsRef = true, description = "PROFICIENCY: in what")
        Field field,

        @Schema(description = "In particular, which ones. When it is missing, all of them") @Size(max = 40)
        List<@NotNull @Size(max = 80) String> which,

        @Schema(enumAsRef = true) Grade grade,

        @Schema(enumAsRef = true, description = "BONUS: to what")
        Target to,

        @Valid AmountView amount,
        @Schema(enumAsRef = true) When when,

        @Schema(description = "UNARMORED: what is added to 10 and the dexterity") @Size(max = 6)
        List<@NotNull Ability> abilities,

        Boolean shield,

        @Schema(description = "RAISE and AT_LEAST: which score")
        Ability ability,

        Integer most,
        @Schema(enumAsRef = true) Degree degree,
        @Schema(enumAsRef = true) Sense sense,
        Double metres,
        @Schema(enumAsRef = true) Way move,

        @Schema(description = "USES and EXTRA: how it is called") @Size(max = 80)
        String name,

        @Schema(enumAsRef = true) Rest comeback,

        @Schema(description = "How many come back with a short rest, when not all of them do")
        Integer shortly,

        @Schema(description = "It is spent by points") Boolean pool,
        @Valid RollRuleView roll,
        @Schema(description = "SPELL: always prepared") UUID spell,
        Boolean atWill,

        @Schema(description = "UNARMED: the damage of the hands") @Valid
        DiceRuleView dice,

        @Schema(enumAsRef = true, description = "EDGE: when it has advantage")
        On on) {

    public enum ChangeKind {
        PROFICIENCY,
        BONUS,
        UNARMORED,
        RAISE,
        AT_LEAST,
        DEFENCE,
        SENSE,
        MOVE,
        USES,
        SPELL,
        ATTACKS,
        CRITICAL,
        EXTRA,
        EDGE,
        UNARMED,
        CARRY,
        INSPIRATION
    }

    /** Only what each one needs. */
    private static final class Draft {
        private final ChangeKind kind;
        private final Integer level;
        private Field field;
        private List<String> which;
        private Grade grade;
        private Target to;
        private AmountView amount;
        private When when;
        private List<Ability> abilities;
        private Boolean shield;
        private Ability ability;
        private Integer most;
        private Degree degree;
        private Sense sense;
        private Double metres;
        private Way move;
        private String name;
        private Rest comeback;
        private Integer shortly;
        private Boolean pool;
        private RollRuleView roll;
        private UUID spell;
        private Boolean atWill;
        private DiceRuleView dice;
        private On on;

        Draft(ChangeKind kind, int level) {
            this.kind = kind;
            this.level = level > 1 ? level : null;
        }

        Draft which(List<String> some) {
            which = some.isEmpty() ? null : some;
            return this;
        }

        Draft amount(double value) {
            amount = AmountView.of(new Amount.Fixed(value));
            return this;
        }

        ChangeView done() {
            return new ChangeView(
                    kind, level, field, which, grade, to, amount, when, abilities, shield, ability, most, degree, sense,
                    metres, move, name, comeback, shortly, pool, roll, spell, atWill, dice, on);
        }
    }

    public static List<ChangeView> of(List<Change> changes) {
        return changes.isEmpty() ? null : changes.stream().map(ChangeView::of).toList();
    }

    public static ChangeView of(Change change) {
        return switch (change) {
            case Change.Proficiency(var level, var field, var which, var grade) -> {
                var draft = new Draft(ChangeKind.PROFICIENCY, level).which(which);
                draft.field = field;
                draft.grade = grade;
                yield draft.done();
            }
            case Change.Bonus(var level, var target, var amount, var when, var which) -> {
                var draft = new Draft(ChangeKind.BONUS, level).which(which);
                draft.to = target;
                draft.amount = AmountView.of(amount);
                draft.when = when == When.ALWAYS ? null : when;
                yield draft.done();
            }
            case Change.Unarmored(var level, var abilities, var shield) -> {
                var draft = new Draft(ChangeKind.UNARMORED, level);
                draft.abilities = abilities;
                draft.shield = shield;
                yield draft.done();
            }
            case Change.Raise(var level, var ability, var by, var most) -> {
                var draft = new Draft(ChangeKind.RAISE, level).amount(by);
                draft.ability = ability;
                draft.most = most;
                yield draft.done();
            }
            case Change.AtLeast(var level, var ability, var score) -> {
                var draft = new Draft(ChangeKind.AT_LEAST, level).amount(score);
                draft.ability = ability;
                yield draft.done();
            }
            case Change.Defence(var level, var degree, var against) -> {
                var draft = new Draft(ChangeKind.DEFENCE, level).which(against);
                draft.degree = degree;
                yield draft.done();
            }
            case Change.Senses(var level, var sense, var metres) -> {
                var draft = new Draft(ChangeKind.SENSE, level);
                draft.sense = sense;
                draft.metres = metres;
                yield draft.done();
            }
            case Change.Moves(var level, var way, var metres) -> {
                var draft = new Draft(ChangeKind.MOVE, level);
                draft.move = way;
                draft.metres = metres.orElse(null);
                yield draft.done();
            }
            case Change.Uses(var level, var name, var amount, var comeback, var shortly, var pool, var roll) -> {
                var draft = new Draft(ChangeKind.USES, level);
                draft.name = name;
                draft.amount = AmountView.of(amount);
                draft.comeback = comeback;
                draft.shortly = shortly > 0 ? shortly : null;
                draft.pool = pool ? true : null;
                draft.roll = roll.map(RollRuleView::of).orElse(null);
                yield draft.done();
            }
            case Change.Grants(var level, var spell, var free) -> {
                var draft = new Draft(ChangeKind.SPELL, level);
                draft.spell = spell.value();
                draft.atWill = free.filter(Free::isAtWill).isPresent() ? true : null;
                draft.amount = free.flatMap(Free::amount).map(AmountView::of).orElse(null);
                draft.comeback =
                        free.filter(it -> !it.isAtWill()).map(Free::comeback).orElse(null);
                yield draft.done();
            }
            case Change.Attacks(var level, var times) ->
                new Draft(ChangeKind.ATTACKS, level).amount(times).done();
            case Change.Critical(var level, var from) ->
                new Draft(ChangeKind.CRITICAL, level).amount(from).done();
            case Change.Extra(var level, var name, var roll) -> {
                var draft = new Draft(ChangeKind.EXTRA, level);
                draft.name = name;
                draft.roll = RollRuleView.of(roll);
                yield draft.done();
            }
            case Change.Edge(var level, var on, var which) -> {
                var draft = new Draft(ChangeKind.EDGE, level).which(which);
                draft.on = on;
                yield draft.done();
            }
            case Change.Unarmed(var level, var dice) -> {
                var draft = new Draft(ChangeKind.UNARMED, level);
                draft.dice = DiceRuleView.of(dice);
                yield draft.done();
            }
            case Change.Carries(var level, var times) ->
                new Draft(ChangeKind.CARRY, level).amount(times).done();
            case Change.Inspires(var level) -> new Draft(ChangeKind.INSPIRATION, level).done();
        };
    }

    public static List<Change> toChanges(List<ChangeView> views) {
        return views == null
                ? List.of()
                : views.stream().map(ChangeView::toChange).toList();
    }

    public Change toChange() {
        var from = Objects.requireNonNullElse(level, 1);
        var some = Objects.requireNonNullElse(which, List.<String>of());
        return switch (kind) {
            case PROFICIENCY ->
                new Change.Proficiency(
                        from,
                        Objects.requireNonNullElse(field, Field.SKILL),
                        some,
                        Objects.requireNonNullElse(grade, Grade.PROFICIENT));
            case BONUS ->
                new Change.Bonus(
                        from,
                        Objects.requireNonNullElse(to, Target.ARMOR_CLASS),
                        howMuch(),
                        Objects.requireNonNullElse(when, When.ALWAYS),
                        some);
            case UNARMORED ->
                new Change.Unarmored(
                        from, Objects.requireNonNullElse(abilities, List.of()), Boolean.TRUE.equals(shield));
            case RAISE ->
                new Change.Raise(from, score(), number(), Objects.requireNonNullElse(most, Choice.USUAL_MOST));
            case AT_LEAST -> new Change.AtLeast(from, score(), number());
            case DEFENCE -> new Change.Defence(from, Objects.requireNonNullElse(degree, Degree.RESISTANCE), some);
            case SENSE ->
                new Change.Senses(
                        from,
                        Objects.requireNonNullElse(sense, Sense.DARKVISION),
                        Objects.requireNonNullElse(metres, 0.0));
            case MOVE -> new Change.Moves(from, Objects.requireNonNullElse(move, Way.FLY), Optional.ofNullable(metres));
            case USES ->
                new Change.Uses(
                        from,
                        called(),
                        howMuch(),
                        Objects.requireNonNullElse(comeback, Rest.LONG),
                        Objects.requireNonNullElse(shortly, 0),
                        Boolean.TRUE.equals(pool),
                        Optional.ofNullable(roll).map(RollRuleView::toRule));
            case SPELL -> new Change.Grants(from, new EntryId(spell), free());
            case ATTACKS -> new Change.Attacks(from, number());
            case CRITICAL -> new Change.Critical(from, number());
            case EXTRA -> new Change.Extra(from, called(), rolled());
            case EDGE -> new Change.Edge(from, Objects.requireNonNullElse(on, On.SAVE), some);
            case UNARMED ->
                new Change.Unarmed(
                        from,
                        Optional.ofNullable(dice).map(DiceRuleView::toDice).orElseGet(() -> new DiceRule.Always("")));
            case CARRY -> new Change.Carries(from, number());
            case INSPIRATION -> new Change.Inspires(from);
        };
    }

    private Amount howMuch() {
        return amount == null ? Amount.ONE : amount.toAmount();
    }

    private int number() {
        return amount == null || amount.fixed() == null ? 0 : amount.fixed().intValue();
    }

    private Ability score() {
        return Objects.requireNonNullElse(ability, Ability.STRENGTH);
    }

    private String called() {
        return Objects.requireNonNullElse(name, "");
    }

    private RollRule rolled() {
        return roll == null
                ? new RollRule(Optional.empty(), Optional.empty(), Optional.empty(), Purpose.CHECK)
                : roll.toRule();
    }

    private Optional<Free> free() {
        if (Boolean.TRUE.equals(atWill)) {
            return Optional.of(Free.AT_WILL);
        }
        return Optional.ofNullable(amount)
                .map(it -> new Free(Optional.of(it.toAmount()), Objects.requireNonNullElse(comeback, Rest.LONG)));
    }
}
