package io.github.aldepe.taverna.heroes.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.aldepe.taverna.catalogue.application.Library;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.heroes.application.Sheets;
import io.github.aldepe.taverna.heroes.domain.Adjustment.Figure;
import io.github.aldepe.taverna.heroes.domain.Play.Form;
import io.github.aldepe.taverna.heroes.domain.Reckoned.Share;
import io.github.aldepe.taverna.heroes.domain.Reckoned.ShareOf;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Attack;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Decision;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Feature;
import io.github.aldepe.taverna.heroes.domain.Reckoning.KnownSpell;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Readiness;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Resource;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Amount;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Change.Degree;
import io.github.aldepe.taverna.rulebook.Change.Grade;
import io.github.aldepe.taverna.rulebook.Change.Sense;
import io.github.aldepe.taverna.rulebook.Change.Target;
import io.github.aldepe.taverna.rulebook.Change.When;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Rest;
import io.github.aldepe.taverna.rulebook.Skill;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** With the real contents of the document, and against numbers that somebody has worked out by hand. */
class ReckonerTest {

    private static Attack attack(Reckoning sheet, String name) {
        return sheet.fight().attacks().stream()
                .filter(it -> it.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private static KnownSpell spell(Reckoning sheet, String name) {
        return sheet.magic().spells().stream()
                .filter(it -> it.card().name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private static Optional<Decision> decision(Reckoning sheet, String end) {
        return sheet.decisions().stream().filter(it -> it.path().endsWith(end)).findFirst();
    }

    private static int bonus(Reckoning sheet, Skill skill) {
        return sheet.skills().get(skill).bonus().whole();
    }

    private static int bonus(Reckoning sheet, Ability save) {
        return sheet.saves().get(save).bonus().whole();
    }

    @Test
    void aPaladinWithSwordAndShield() {
        var aldric = Sheets.reckon(Draft.aldric().build());

        assertThat(aldric.level()).isEqualTo(5);
        assertThat(aldric.proficiency().whole()).isEqualTo(3);
        assertThat(aldric.scores().get(Ability.STRENGTH).score().whole()).isEqualTo(18);
        assertThat(aldric.scores().get(Ability.STRENGTH).score().shares())
                .containsExactly(
                        new Share(ShareOf.BASE, "", 15),
                        new Share(ShareOf.TRAIT, "Soldado", 2),
                        new Share(ShareOf.TRAIT, "Mejora de característica", 1));
        assertThat(aldric.scores().get(Ability.CONSTITUTION).modifier()).isEqualTo(2);
        assertThat(aldric.body().armorClass().whole()).isEqualTo(19);
        assertThat(aldric.body().armorClass().shares())
                .containsExactly(
                        new Share(ShareOf.THING, "Cota de malla", 16),
                        new Share(ShareOf.THING, "Escudo", 2),
                        new Share(ShareOf.TRAIT, "Defensa", 1));
        assertThat(aldric.body().hitPoints().whole()).isEqualTo(44);
        assertThat(aldric.body().hitDice()).containsExactly(java.util.Map.entry(10, 5));
        assertThat(aldric.body().initiative().bonus().whole()).isZero();
        assertThat(aldric.body().speedInWords()).isEqualTo("9 m");
        assertThat(aldric.body().passivePerception().whole()).isEqualTo(11);
        assertThat(bonus(aldric, Ability.WISDOM)).isEqualTo(4);
        assertThat(bonus(aldric, Ability.CHARISMA)).isEqualTo(5);
        assertThat(bonus(aldric, Ability.STRENGTH)).isEqualTo(4);
        assertThat(bonus(aldric, Skill.ATHLETICS)).isEqualTo(7);
        assertThat(bonus(aldric, Skill.PERSUASION)).isEqualTo(5);
        assertThat(bonus(aldric, Skill.ARCANA)).isEqualTo(-1);
        assertThat(aldric.skills().get(Skill.STEALTH).edge()).isEqualTo(Edge.DISADVANTAGE);
    }

    @Test
    void whatAPaladinDoesInAFight() {
        var aldric = Sheets.reckon(Draft.aldric().build());

        assertThat(aldric.fight().times()).isEqualTo(2);
        assertThat(aldric.fight().criticalFrom()).isEqualTo(20);
        assertThat(attack(aldric, "Espada larga")).satisfies(sword -> {
            assertThat(sword.hit().whole()).isEqualTo(7);
            assertThat(sword.dice()).isEqualTo("1d8");
            assertThat(sword.withTwoHands()).isEqualTo("1d10");
            assertThat(sword.damage().whole()).isEqualTo(4);
            assertThat(sword.type()).isEqualTo("cortante");
            assertThat(sword.mastery()).as("nobody has chosen it").isEmpty();
        });
        assertThat(aldric.fight().attacks())
                .extracting(Attack::name, Attack::inUse)
                .containsExactly(tuple("Espada larga", true), tuple("Jabalina", false), tuple("", true));
        assertThat(attack(aldric, "").damage().whole()).isEqualTo(4);
        assertThat(attack(aldric, "").dice()).isEqualTo("1");
    }

    @Test
    void whatRunsOutAndWhenItComesBack() {
        var aldric = Sheets.reckon(Draft.aldric().build());

        assertThat(aldric.resources())
                .extracting(Resource::name, Resource::most, Resource::comeback, Resource::shortly, Resource::pool)
                .contains(
                        tuple("Imponer las manos", 25, Rest.LONG, 0, true),
                        tuple("Canalizar divinidad", 2, Rest.LONG, 1, false),
                        tuple("Castigo divino", 1, Rest.LONG, 0, false),
                        tuple("Hallar corcel", 1, Rest.LONG, 0, false));
        assertThat(aldric.magic().slots()).containsExactly(4, 2);
        assertThat(aldric.magic().pact()).isEmpty();
        assertThat(aldric.magic().casters()).singleElement().satisfies(caster -> {
            assertThat(caster.difficulty().whole()).isEqualTo(13);
            assertThat(caster.attack().whole()).isEqualTo(5);
            assertThat(caster.best()).isEqualTo(2);
        });
        assertThat(spell(aldric, "Castigo divino")).satisfies(smite -> {
            assertThat(smite.readiness()).isEqualTo(Readiness.ALWAYS);
            assertThat(aldric.resource(smite.free().orElseThrow())).isPresent();
        });
    }

    @Test
    void whatIsLeftToChooseIsInTheSheet() {
        var aldric = Sheets.reckon(Draft.aldric().build());

        assertThat(decision(aldric, "/skills")).hasValueSatisfying(skills -> {
            assertThat(skills.amount()).isEqualTo(2);
            assertThat(skills.picked()).containsExactly("INSIGHT", "PERSUASION");
            assertThat(skills.which()).contains("ATHLETICS").doesNotContain("ARCANA");
        });
        assertThat(decision(aldric, "maestria-con-armas/eleccion")).hasValueSatisfying(mastery -> {
            assertThat(mastery.of()).isEqualTo(Of.MASTERY);
            assertThat(mastery.picked()).isEmpty();
        });
        assertThat(decision(aldric, "/subclass")).isPresent();
        assertThat(decision(aldric, "/spells")).hasValueSatisfying(spells -> {
            assertThat(spells.amount()).isEqualTo(6);
            assertThat(spells.spells().orElseThrow().lists()).containsExactly(CharacterClass.PALADIN);
            assertThat(spells.spells().orElseThrow().to()).isEqualTo(2);
        });
        // A paladin does not have any, and in the next levels there will be more.
        assertThat(decision(aldric, "/cantrips")).isEmpty();
        assertThat(aldric.decisions()).noneMatch(it -> it.path().contains("don-epico"));
        assertThat(aldric.features())
                .extracting(Feature::name)
                .contains("Corcel fiel", "Ingenioso", "Atacante salvaje")
                .doesNotContain("Aura de protección");
        assertThat(aldric.body().inspiredByRest()).isTrue();
    }

    @Test
    void aSubclassAddsItsFeaturesAndItsSpells() {
        var draft = Draft.aldric()
                .pickEntry(EntryKind.CLASS, "Paladín", "subclass", EntryKind.SUBCLASS, "Juramento de entrega");
        var aldric = Sheets.reckon(draft.build());

        assertThat(aldric.classes())
                .singleElement()
                .satisfies(it -> assertThat(it.subclass()).isEqualTo("Juramento de entrega"));
        assertThat(spell(aldric, "Protección contra el bien y el mal").readiness())
                .isEqualTo(Readiness.ALWAYS);
        assertThat(spell(aldric, "Protección contra el bien y el mal").difficulty())
                .isEqualTo(13);
    }

    @Test
    void aMonkDoesNotNeedAnything() {
        var draft = Draft.with(12, 16, 14, 10, 14, 8).levels("Monje", 5).carrying("Bastón", 1);
        var monk = Sheets.reckon(draft.build());

        assertThat(monk.body().armorClass().whole()).isEqualTo(15);
        assertThat(monk.body().speed().total()).isEqualTo(12);
        assertThat(attack(monk, "")).satisfies(hands -> {
            assertThat(hands.dice()).isEqualTo("1d8");
            assertThat(hands.hit().whole()).isEqualTo(6);
            assertThat(hands.damage().whole()).isEqualTo(3);
        });
        assertThat(attack(monk, "Bastón")).satisfies(staff -> {
            assertThat(staff.dice()).isEqualTo("1d8");
            assertThat(staff.hit().whole()).isEqualTo(6);
        });

        var withAShield = Sheets.reckon(draft.wearing("Escudo").build());
        assertThat(withAShield.body().armorClass().whole()).isEqualTo(15);
        assertThat(withAShield.body().armorClass().shares())
                .noneMatch(it -> it.name().equals("WISDOM"));
        assertThat(withAShield.body().speed().total()).isEqualTo(9);
        assertThat(attack(withAShield, "").dice()).isEqualTo("1");
    }

    @Test
    void aBarbarianCanUseAShieldWithoutArmour() {
        var barbarian = Sheets.reckon(Draft.with(16, 14, 16, 8, 10, 8)
                .levels("Bárbaro", 1)
                .wearing("Escudo")
                .build());

        assertThat(barbarian.body().armorClass().whole()).isEqualTo(17);
        assertThat(barbarian.body().hitPoints().whole()).isEqualTo(15);
        assertThat(barbarian.saves().get(Ability.DEXTERITY).edge()).isEqualTo(Edge.NONE);
        assertThat(barbarian.magic().slots()).isEmpty();
        assertThat(barbarian.fight().extras())
                .extracting(
                        it -> it.name(), it -> it.roll().dice(), it -> it.roll().bonus())
                .containsExactly(tuple("Furia", "", 2));
    }

    @Test
    void severalClassesShareTheirSlots() {
        var both = Sheets.reckon(Draft.with(13, 10, 14, 16, 10, 14)
                .levels("Mago", 3)
                .levels("Paladín", 2)
                .levels("Brujo", 2)
                .build());

        assertThat(both.level()).isEqualTo(7);
        assertThat(both.magic().slots()).as("a wizard of 3 and half a paladin").containsExactly(4, 3);
        assertThat(both.magic().pact()).hasValueSatisfying(pact -> {
            assertThat(pact.level()).isEqualTo(1);
            assertThat(pact.slots()).isEqualTo(2);
        });
        assertThat(both.magic().casters())
                .extracting(it -> it.difficulty().whole())
                .containsExactly(14, 13, 13);
        // 6 + 4 + 4 of the wizard, 6 + 6 of the paladin, 5 + 5 of the warlock and 14 of the constitution.
        assertThat(both.body().hitPoints().whole()).isEqualTo(50);
        assertThat(both.body().hitDice()).containsOnlyKeys(6, 8, 10);
        // Only the first class gives saving throws, and the paladin does not teach how to use a heavy armour here.
        assertThat(both.saves().get(Ability.INTELLIGENCE).grade()).contains(Grade.PROFICIENT);
        assertThat(both.saves().get(Ability.CHARISMA).grade()).isEmpty();
        assertThat(both.training().armor()).containsExactlyInAnyOrder("LIGHT", "MEDIUM", "SHIELD");
        assertThat(both.decisions().stream().filter(it -> it.path().endsWith("/skills")))
                .hasSize(1);
    }

    @Test
    void theDiceThatSomebodyHasRolledCount() {
        var lucky = Sheets.reckon(Draft.with(10, 10, 10, 10, 10, 10)
                .levelWithDie("Guerrero", 1)
                .levelWithDie("Guerrero", 9)
                .levels("Guerrero", 1)
                .build());

        assertThat(lucky.body().hitPoints().whole())
                .as("the first one is always whole")
                .isEqualTo(10 + 9 + 6);
    }

    @Test
    void aWizardHasABookAndPreparesSomeOfIt() {
        var wizard = Sheets.reckon(Draft.with(8, 14, 13, 15, 12, 10)
                .levels("Mago", 3)
                .pickEntry(EntryKind.CLASS, "Mago", "cantrips", EntryKind.SPELL, "Descarga de fuego", "Luz")
                .pickEntry(
                        EntryKind.CLASS,
                        "Mago",
                        "book",
                        EntryKind.SPELL,
                        "Proyectil mágico",
                        "Escudo",
                        "Detectar magia")
                .pickEntry(EntryKind.CLASS, "Mago", "spells", EntryKind.SPELL, "Proyectil mágico")
                .build());

        assertThat(decision(wizard, "/book"))
                .hasValueSatisfying(it -> assertThat(it.amount()).isEqualTo(10));
        assertThat(decision(wizard, "/spells"))
                .hasValueSatisfying(it -> assertThat(it.amount()).isEqualTo(6));
        assertThat(wizard.magic().spells())
                .extracting(it -> it.card().name(), KnownSpell::readiness)
                .containsExactly(
                        tuple("Descarga de fuego", Readiness.CANTRIP),
                        tuple("Luz", Readiness.CANTRIP),
                        tuple("Detectar magia", Readiness.BOOK),
                        tuple("Escudo", Readiness.BOOK),
                        tuple("Proyectil mágico", Readiness.PREPARED));
        assertThat(spell(wizard, "Descarga de fuego").attack()).isEqualTo(4);
    }

    @Test
    void theBloodOfAnElfAlsoHasSpells() {
        var lineage = "linaje-elfico/eleccion";
        var draft = Draft.with(10, 14, 12, 12, 16, 8)
                .species("Elfo")
                .levels("Pícaro", 2)
                .pick(EntryKind.SPECIES, "Elfo", lineage, "drow")
                .pick(EntryKind.SPECIES, "Elfo", "linaje-elfico/aptitud", "INTELLIGENCE")
                .pick(EntryKind.SPECIES, "Elfo", "sentidos-agudos/eleccion", "PERCEPTION");
        var young = Sheets.reckon(draft.build());

        assertThat(young.body().senses()).containsEntry(Sense.DARKVISION, 36.0);
        assertThat(young.magic().spells()).extracting(it -> it.card().name()).containsExactly("Luces danzantes");
        assertThat(bonus(young, Skill.PERCEPTION)).isEqualTo(5);

        var older = Sheets.reckon(draft.levels("Pícaro", 1).build());
        assertThat(spell(older, "Fuego feérico")).satisfies(fire -> {
            assertThat(fire.ability()).isEqualTo(Ability.INTELLIGENCE);
            assertThat(fire.difficulty()).isEqualTo(11);
            assertThat(older.resource(fire.free().orElseThrow()).orElseThrow().most())
                    .isEqualTo(1);
        });
        assertThat(older.magic().slots()).isEmpty();
    }

    @Test
    void aBackgroundCanHaveDecidedAPartOfItsFeat() {
        var acolyte = Sheets.reckon(Draft.with(10, 10, 10, 10, 10, 10)
                .background("Acólito")
                .levels("Guerrero", 1)
                .build());

        assertThat(acolyte.decisions())
                .as("the list is the one of the cleric")
                .noneMatch(it -> it.path().endsWith("/lista"));
        assertThat(decision(acolyte, "clerigo/trucos")).hasValueSatisfying(cantrips -> {
            assertThat(cantrips.amount()).isEqualTo(2);
            assertThat(cantrips.spells().orElseThrow().lists()).containsExactly(CharacterClass.CLERIC);
        });
        assertThat(decision(acolyte, "/abilities")).hasValueSatisfying(points -> {
            assertThat(points.amount()).isEqualTo(3);
            assertThat(points.which()).containsExactly("INTELLIGENCE", "WISDOM", "CHARISMA");
        });
        assertThat(acolyte.training().tools()).containsExactly("Suministros de calígrafo");
    }

    @Test
    void aBardIsGoodAtSomeThingsAndNotSoBadAtTheOthers() {
        var bard = Sheets.reckon(Draft.with(8, 14, 12, 13, 10, 16)
                .levels("Bardo", 2)
                .pick(EntryKind.CLASS, "Bardo", "skills", "PERFORMANCE", "PERSUASION", "STEALTH")
                .pick(EntryKind.CLASS, "Bardo", "pericia/eleccion", "PERFORMANCE", "PERSUASION")
                .build());

        assertThat(bonus(bard, Skill.PERFORMANCE)).isEqualTo(7);
        assertThat(bonus(bard, Skill.STEALTH)).isEqualTo(4);
        assertThat(bard.skills().get(Skill.ARCANA).grade()).contains(Grade.HALF);
        assertThat(bonus(bard, Skill.ARCANA)).isEqualTo(2);
        assertThat(decision(bard, "pericia/eleccion").orElseThrow().which())
                .containsExactlyInAnyOrder("PERFORMANCE", "PERSUASION", "STEALTH");
        assertThat(bard.resource("Inspiración bárdica").orElseThrow()).satisfies(inspiration -> {
            assertThat(inspiration.most()).isEqualTo(3);
            assertThat(inspiration.comeback()).isEqualTo(Rest.LONG);
            assertThat(inspiration.roll().orElseThrow().dice()).isEqualTo("1d6");
        });
    }

    @Test
    void anyNumberCanBeCorrectedByHand() {
        var aldric = Sheets.reckon(Draft.aldric()
                .adjusting(Figure.ARMOR_CLASS, "", 1, false, "Anillo de protección")
                .adjusting(Figure.HIT_POINTS, "", 52, true, "")
                .adjusting(Figure.SAVE, "", 1, false, "Anillo de protección")
                .adjusting(Figure.SKILL, "STEALTH", 5, false, "")
                .build());

        assertThat(aldric.body().armorClass().whole()).isEqualTo(20);
        assertThat(aldric.body().armorClass().shares()).contains(new Share(ShareOf.BY_HAND, "Anillo de protección", 1));
        assertThat(aldric.body().hitPoints().whole()).isEqualTo(52);
        assertThat(aldric.body().hitPoints().shares()).containsExactly(new Share(ShareOf.BY_HAND, "", 52));
        assertThat(bonus(aldric, Ability.WISDOM)).isEqualTo(5);
        assertThat(bonus(aldric, Skill.STEALTH)).isEqualTo(5);
        assertThat(bonus(aldric, Skill.PERCEPTION)).isEqualTo(1);
    }

    @Test
    void whatThePlayerWritesChangesNumbersToo() {
        var blessed = Sheets.reckon(Draft.aldric()
                .trait(
                        "Bendición del faro",
                        new Change.Bonus(1, Target.SAVE, new Amount.Fixed(2), When.ALWAYS, List.of("WISDOM")),
                        new Change.Defence(1, Degree.RESISTANCE, List.of("frío")),
                        new Change.Uses(
                                1, "Luz del faro", new Amount.OfProficiency(), Rest.SHORT, 0, false, Optional.empty()))
                .build());

        assertThat(bonus(blessed, Ability.WISDOM)).isEqualTo(6);
        assertThat(blessed.body().defences()).containsEntry(Degree.RESISTANCE, Set.of("frío"));
        assertThat(blessed.resource("Luz del faro").orElseThrow().most()).isEqualTo(3);
    }

    @Test
    void somebodyWhoIsExhaustedIsWorseAtEverything() {
        var tired = Sheets.reckon(Draft.aldric().build(), Play.BEGINNING, 20, 2);

        assertThat(bonus(tired, Ability.WISDOM)).isZero();
        assertThat(attack(tired, "Espada larga").hit().whole()).isEqualTo(3);
        assertThat(tired.body().speed().total()).isEqualTo(6);
        assertThat(tired.body().armorClass().whole()).isEqualTo(19);
        assertThat(tired.magic().casters().getFirst().difficulty().whole()).isEqualTo(13);
        assertThat(tired.magic().casters().getFirst().attack().whole()).isEqualTo(1);
    }

    @Test
    void theLevelsThatTheDmHasNotGrantedDoNotCountYet() {
        var aldric = Sheets.reckon(Draft.aldric().build(), Play.BEGINNING, 3, 0);

        assertThat(aldric.level()).isEqualTo(3);
        assertThat(aldric.fight().times()).isEqualTo(1);
        assertThat(aldric.scores().get(Ability.STRENGTH).score().whole()).isEqualTo(17);
        assertThat(aldric.magic().slots()).containsExactly(3);
    }

    @Test
    void aDruidTurnsIntoAWolf() {
        var draft = Draft.with(8, 12, 14, 10, 16, 10)
                .levels("Druida", 4)
                .pick(EntryKind.CLASS, "Druida", "skills", "PERCEPTION", "NATURE");
        var wolf = Library.idOf(EntryKind.MONSTER, "Lobo");
        var druid = Sheets.reckon(
                draft.build(),
                Play.BEGINNING.lookingLike(Optional.of(new Form(wolf, Optional.empty(), Optional.empty(), 1))),
                20,
                0);

        assertThat(druid.scores().get(Ability.STRENGTH).score().whole()).isEqualTo(14);
        assertThat(druid.scores().get(Ability.WISDOM).score().whole()).isEqualTo(16);
        assertThat(druid.body().armorClass().whole()).isEqualTo(12);
        assertThat(druid.body().speedInWords()).isEqualTo("12 m");
        assertThat(druid.body().hitPoints().whole())
                .as("the points are the ones of the druid")
                .isEqualTo(Sheets.reckon(draft.build()).body().hitPoints().whole());
        assertThat(bonus(druid, Skill.PERCEPTION)).isEqualTo(5);
        assertThat(druid.fight().attacks()).singleElement().satisfies(bite -> {
            assertThat(bite.name()).isEqualTo("Mordisco");
            assertThat(bite.hit().shares()).containsExactly(new Share(ShareOf.BEAST, "Lobo", 4));
            assertThat(bite.dice()).isEqualTo("1d6");
            assertThat(bite.damage().whole()).isEqualTo(2);
            assertThat(bite.type()).isEqualTo("perforante");
        });
        assertThat(decision(druid, "forma-salvaje/formas")).hasValueSatisfying(forms -> {
            assertThat(forms.amount()).isEqualTo(6);
            assertThat(forms.upTo()).contains(0.5);
        });
    }

    @Test
    void whatIsNotInTheCatalogueAnyMoreDoesNotBreakTheSheet() {
        var lost = "00000000-0000-0000-0000-000000000001";
        var aldric = Sheets.reckon(Draft.aldric()
                .pick(EntryKind.CLASS, "Paladín", "spells", lost, "whatever")
                .pick(EntryKind.CLASS, "Paladín", "subclass", lost)
                .build());

        assertThat(aldric.body().armorClass().whole()).isEqualTo(19);
        assertThat(aldric.classes().getFirst().subclass()).isEmpty();
        assertThat(Sheets.reckon(Build.EMPTY)).satisfies(nobody -> {
            assertThat(nobody.level()).isEqualTo(1);
            assertThat(nobody.body().armorClass().whole()).isEqualTo(10);
            assertThat(nobody.body().hitPoints().whole()).isEqualTo(1);
        });
    }

    @Test
    void aHeavyArmourSlowsDownWhoeverIsNotStrong() {
        var weak = Sheets.reckon(Draft.with(10, 10, 10, 10, 10, 10)
                .levels("Guerrero", 1)
                .wearing("Armadura de placas", 1)
                .gold(500)
                .build());

        assertThat(weak.body().armorClass().whole()).isEqualTo(19);
        assertThat(weak.body().speed().total()).isEqualTo(6);
        assertThat(weak.load().carried()).isEqualTo(37.5);
        assertThat(weak.load().most()).isEqualTo(75);
    }
}
