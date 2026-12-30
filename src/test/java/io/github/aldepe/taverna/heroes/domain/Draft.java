package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.catalogue.application.Library;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.heroes.domain.Adjustment.Figure;
import io.github.aldepe.taverna.heroes.domain.Build.ClassLevel;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/** Makes characters with the names of the document. In a path, the first part is the name of what gives the choice. */
public final class Draft {

    private Optional<EntryId> species = Optional.empty();
    private Optional<EntryId> background = Optional.empty();
    private final Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
    private final List<ClassLevel> levels = new ArrayList<>();
    private final Map<String, List<String>> picks = new HashMap<>();
    private final List<Belonging> things = new ArrayList<>();
    private final List<OwnTrait> traits = new ArrayList<>();
    private final List<Adjustment> adjustments = new ArrayList<>();
    private Purse purse = Purse.EMPTY;

    /** In the order of the sheet. */
    public static Draft with(int... scores) {
        var draft = new Draft();
        for (var i = 0; i < scores.length; i++) {
            draft.scores.put(Ability.values()[i], scores[i]);
        }
        return draft;
    }

    /** Sir Aldric, who is a paladin and fights with a sword and a shield. */
    public static Draft aldric() {
        return with(15, 10, 13, 8, 12, 14)
                .species("Humano")
                .background("Soldado", "STRENGTH", "STRENGTH", "CONSTITUTION")
                .levels("Paladín", 5)
                .pick(EntryKind.CLASS, "Paladín", "skills", "INSIGHT", "PERSUASION")
                .pickEntry(EntryKind.CLASS, "Paladín", "estilo-de-combate/eleccion", EntryKind.FEAT, "Defensa")
                .improving("Paladín", "STRENGTH", "CHARISMA")
                .wearing("Cota de malla")
                .wearing("Escudo")
                .wearing("Espada larga")
                .carrying("Jabalina", 6);
    }

    public Draft species(String name) {
        species = Optional.of(Library.idOf(EntryKind.SPECIES, name));
        return this;
    }

    public Draft background(String name, String... raised) {
        background = Optional.of(Library.idOf(EntryKind.BACKGROUND, name));
        return pick(EntryKind.BACKGROUND, name, "abilities", raised);
    }

    public Draft levels(String heroClass, int times) {
        var id = Library.idOf(EntryKind.CLASS, heroClass);
        levels.addAll(Collections.nCopies(times, new ClassLevel(id, Optional.empty())));
        return this;
    }

    public Draft levelWithDie(String heroClass, int die) {
        levels.add(new ClassLevel(Library.idOf(EntryKind.CLASS, heroClass), Optional.of(die)));
        return this;
    }

    public static String path(EntryKind kind, String name, String rest) {
        return Library.idOf(kind, name) + "/" + rest;
    }

    public Draft pick(EntryKind kind, String name, String rest, String... values) {
        return pickAt(path(kind, name, rest), values);
    }

    public Draft pickAt(String path, String... values) {
        picks.put(path, List.of(values));
        return this;
    }

    public Draft pickEntry(EntryKind kind, String name, String rest, EntryKind of, String... names) {
        return pick(
                kind,
                name,
                rest,
                Stream.of(names).map(each -> Library.idOf(of, each).toString()).toArray(String[]::new));
    }

    /** The first time that a class raises its scores. */
    public Draft improving(String heroClass, String... raised) {
        var choice = path(EntryKind.CLASS, heroClass, "mejora-de-caracteristica/eleccion");
        var feat = Library.idOf(EntryKind.FEAT, "Mejora de característica").toString();
        return pickAt(choice, feat).pickAt(choice + "/" + feat + "/eleccion", raised);
    }

    public Draft wearing(String thing) {
        return having(thing, 1, true, 0);
    }

    public Draft wearing(String thing, int bonus) {
        return having(thing, 1, true, bonus);
    }

    public Draft carrying(String thing, int count) {
        return having(thing, count, false, 0);
    }

    private Draft having(String thing, int count, boolean inUse, int bonus) {
        things.add(new Belonging(
                UUID.randomUUID(),
                Optional.of(Library.idOf(EntryKind.EQUIPMENT, thing)),
                Optional.empty(),
                thing,
                count,
                inUse,
                false,
                bonus,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                ""));
        return this;
    }

    public Draft gold(int coins) {
        purse = new Purse(0, 0, 0, coins, 0);
        return this;
    }

    public Draft trait(String name, Change... changes) {
        traits.add(new OwnTrait(UUID.randomUUID(), name, "", List.of(changes)));
        return this;
    }

    public Draft adjusting(Figure figure, String of, double amount, boolean exact, String why) {
        adjustments.add(new Adjustment(figure, of, amount, exact, why));
        return this;
    }

    public Build build() {
        return new Build(species, background, scores, levels, picks, things, purse, traits, adjustments, Map.of());
    }
}
