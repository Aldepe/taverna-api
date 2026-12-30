package io.github.aldepe.taverna.catalogue.infrastructure.source;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.Reference;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.Equipment.Fact;
import io.github.aldepe.taverna.catalogue.domain.EquipmentCategory;
import io.github.aldepe.taverna.catalogue.domain.Feature;
import io.github.aldepe.taverna.catalogue.domain.HeroSheet;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Monster.Detail;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.catalogue.domain.MonsterSize;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Rarity;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.RuleFamily;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.infrastructure.source.SpanishDocument.Edition;
import io.github.aldepe.taverna.catalogue.infrastructure.view.SheetJsons;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Background;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Choice;
import io.github.aldepe.taverna.rulebook.Feat;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.HeroOption;
import io.github.aldepe.taverna.rulebook.Kit;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.rulebook.Species;
import io.github.aldepe.taverna.rulebook.Subclass;
import io.github.aldepe.taverna.rulebook.Trait;
import io.github.aldepe.taverna.rulebook.Weapon.Property;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.Power.Comeback;
import java.time.Clock;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** The files that come with the application, read with the same code as when it starts. */
class SpanishDocumentTest {

    private static final SpanishDocument DOCUMENT =
            new SpanishDocument(Edition.NEW, JsonMapper.shared(), SheetJsons.create(), Clock.systemUTC());

    private static final List<Entry> EVERYTHING = DOCUMENT.read(DOCUMENT.list());

    private static <T extends Sheet> T sheet(Class<T> kind, String name) {
        return EVERYTHING.stream()
                .filter(entry -> kind.isInstance(entry.sheet()) && entry.name().equals(name))
                .map(entry -> kind.cast(entry.sheet()))
                .findFirst()
                .orElseThrow();
    }

    private static Stream<Monster> monsters() {
        return EVERYTHING.stream()
                .map(Entry::sheet)
                .filter(Monster.class::isInstance)
                .map(Monster.class::cast);
    }

    @Test
    void everyEntryIsThereOnlyOnce() {
        assertThat(EVERYTHING.stream().collect(groupingBy(Entry::kind, counting())))
                .containsEntry(EntryKind.MONSTER, 331L)
                .containsEntry(EntryKind.SPELL, 339L)
                .containsEntry(EntryKind.EQUIPMENT, 157L)
                .containsEntry(EntryKind.MAGIC_ITEM, 258L)
                .containsEntry(EntryKind.RULE, 308L)
                .containsEntry(EntryKind.CLASS, 12L)
                .containsEntry(EntryKind.SUBCLASS, 12L)
                .containsEntry(EntryKind.SPECIES, 9L)
                .containsEntry(EntryKind.BACKGROUND, 4L)
                .containsEntry(EntryKind.FEAT, 17L);
        assertThat(EVERYTHING).extracting(Entry::id).doesNotHaveDuplicates();
        assertThat(DOCUMENT.list()).hasSize(EVERYTHING.size()).contains(new Reference(EntryKind.SPELL, "fireball"));
    }

    @Test
    void aMonsterHasAllItsNumbers() {
        var dragon = sheet(Monster.class, "Dragón rojo adulto");

        assertThat(dragon.numbers().armorClass()).isEqualTo(19);
        assertThat(dragon.numbers().hitPoints()).isEqualTo(256);
        assertThat(dragon.numbers().hitDice()).isEqualTo("19d12 + 133");
        assertThat(dragon.numbers().speed()).isEqualTo("12 m, trepar 12 m, volar 24 m");
        assertThat(dragon.sizes()).containsExactly(MonsterSize.HUGE);
        assertThat(dragon.worth().challenge().text()).isEqualTo("17");
        assertThat(dragon.worth().experience()).isEqualTo(18000);
        assertThat(dragon.emblem().enamel()).isEqualTo(Enamel.RED);
        assertThat(dragon.features(Section.LEGENDARY_ACTIONS)).hasSize(3);
        assertThat(dragon.powers(true))
                .extracting(Power::name, Power::comeback, Power::times)
                .contains(
                        tuple("Resistencia legendaria", Comeback.DAY, 4),
                        tuple("Aliento de fuego", Comeback.RECHARGE, 1),
                        tuple("bola de fuego", Comeback.DAY, 1),
                        tuple("", Comeback.TURN, 4));
    }

    @Test
    void everyMonsterCanFight() {
        assertThat(monsters()).allSatisfy(monster -> {
            assertThat(monster.numbers().speed()).isNotEmpty();
            assertThat(monster.alignment()).isNotEmpty();
            assertThat(monster.features().values().stream().flatMap(List::stream))
                    .allSatisfy(
                            feature -> assertThat(feature.text()).isNotEmpty().doesNotStartWith("."));
        });
        // The giant fly has nothing to attack with, and it is like that in the document.
        assertThat(monsters()
                        .filter(monster -> monster.features(Section.ACTIONS).isEmpty()))
                .hasSizeLessThan(8);
    }

    @Test
    void theOtherSheetsAreWholeToo() {
        assertThat(sheet(Spell.class, "Bola de fuego"))
                .satisfies(fireball -> assertThat(fireball.level()).isEqualTo(3))
                .satisfies(fireball -> assertThat(fireball.range()).isEqualTo("45 m"))
                .satisfies(fireball -> assertThat(fireball.text()).contains("8d6", "**Con un espacio de conjuro"));
        assertThat(sheet(Equipment.class, "Espada larga"))
                .satisfies(sword -> assertThat(sword.category()).isEqualTo(EquipmentCategory.MARTIAL_MELEE))
                .satisfies(sword -> assertThat(sword.facts()).containsEntry(Fact.DAMAGE, "1d8 cortante"));
        assertThat(sheet(MagicItem.class, "Bolsa de contención").rarity()).isEqualTo(Rarity.UNCOMMON);
        assertThat(sheet(Rule.class, "Agarrado").family()).isEqualTo(RuleFamily.CONDITION);
    }

    @Test
    void theTextsHaveNoWordsCutInTwoAndNoMarksWithoutTheirPair() {
        var cut = Pattern.compile("\\p{Ll}[-\u00ad] \\p{Ll}");
        assertThat(EVERYTHING)
                .allSatisfy(entry -> assertThat(textsOf(entry.sheet()))
                        .as(entry.name())
                        .allSatisfy(text -> {
                            assertThat(cut.matcher(text).find()).isFalse();
                            assertThat(text.lines())
                                    .allSatisfy(line -> assertThat(line.replace("\\*", "")
                                                            .chars()
                                                            .filter(letter -> letter == '*')
                                                            .count()
                                                    % 2)
                                            .as(line)
                                            .isZero());
                        }));
    }

    private static List<String> textsOf(Sheet sheet) {
        return switch (sheet) {
            case Monster monster ->
                monster.features().values().stream()
                        .flatMap(List::stream)
                        .map(feature -> feature.text())
                        .toList();
            case Spell spell -> List.of(spell.text());
            case Equipment thing -> List.of(thing.text());
            case MagicItem item -> List.of(item.text());
            case Rule rule -> List.of(rule.text());
            case HeroSheet(var option) ->
                option.traits().stream().map(Trait::text).toList();
        };
    }

    private static <T extends HeroOption> T option(Class<T> kind, String name) {
        return EVERYTHING.stream()
                .filter(entry -> entry.name().equals(name))
                .map(Entry::sheet)
                .filter(HeroSheet.class::isInstance)
                .map(sheet -> ((HeroSheet) sheet).option())
                .filter(kind::isInstance)
                .map(kind::cast)
                .findFirst()
                .orElseThrow();
    }

    private static EntryId idOf(EntryKind kind, String name) {
        return EVERYTHING.stream()
                .filter(entry -> entry.kind() == kind && entry.name().equals(name))
                .map(Entry::id)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void aClassKnowsWhatItGivesInEachLevel() {
        var paladin = option(HeroClass.class, "Paladín");

        assertThat(paladin.die()).isEqualTo(10);
        assertThat(paladin.saves()).containsExactly(Ability.WISDOM, Ability.CHARISMA);
        assertThat(paladin.column("channel", 3)).isEqualTo("2");
        assertThat(paladin.casting())
                .hasValueSatisfying(casting -> assertThat(casting.slotsAt(5)).containsExactly(4, 2))
                .hasValueSatisfying(casting -> assertThat(casting.preparedAt(5)).isEqualTo(6))
                .hasValueSatisfying(
                        casting -> assertThat(casting.suggested()).contains(idOf(EntryKind.SPELL, "Heroísmo")));
        assertThat(paladin.kits().getFirst().things())
                .extracting(Kit.Thing::thing)
                .contains(idOf(EntryKind.EQUIPMENT, "Cota de malla"), idOf(EntryKind.EQUIPMENT, "Espada larga"));
        assertThat(option(HeroClass.class, "Bárbaro").casting()).isEmpty();
    }

    /** The files use names, and in the catalogue there are only identifiers. */
    @Test
    void everythingThatAnEntryPointsAtIsThere() {
        var known = EVERYTHING.stream().map(Entry::id).collect(toSet());
        var options = EVERYTHING.stream()
                .map(Entry::sheet)
                .filter(HeroSheet.class::isInstance)
                .map(sheet -> ((HeroSheet) sheet).option())
                .toList();

        assertThat(options).hasSize(54).allSatisfy(option -> {
            assertThat(option.traits().stream().flatMap(SpanishDocumentTest::changesOf))
                    .filteredOn(Change.Grants.class::isInstance)
                    .allSatisfy(change -> assertThat(known).contains(((Change.Grants) change).spell()));
            switch (option) {
                case Subclass it -> assertThat(known).contains(it.ofClass());
                case Background it -> assertThat(known).contains(it.feat().orElseThrow());
                case HeroClass it ->
                    assertThat(it.casting().stream().flatMap(casting -> casting.suggested().stream()))
                            .allSatisfy(spell -> assertThat(known).contains(spell));
                case Species it -> assertThat(it.speed()).isGreaterThan(5);
                case Feat it -> assertThat(it.text()).isNotEmpty();
            }
        });
    }

    private static Stream<Change> changesOf(Trait trait) {
        return Stream.concat(
                trait.changes().stream(), trait.choices().stream().flatMap(SpanishDocumentTest::changesOf));
    }

    private static Stream<Change> changesOf(Choice choice) {
        return choice.options().stream()
                .flatMap(option -> Stream.concat(
                        option.changes().stream(), option.choices().stream().flatMap(SpanishDocumentTest::changesOf)));
    }

    @Test
    void aSheetIsTheSameAfterGoingThroughTheDatabase() {
        var json = SheetJsons.create();

        assertThat(EVERYTHING)
                .allSatisfy(entry -> assertThat(json.read(entry.kind(), json.write(entry.sheet())))
                        .isEqualTo(entry.sheet()));
    }

    @Test
    void aWeaponAndAnArmourAreAlsoNumbers() {
        assertThat(sheet(Equipment.class, "Espada larga").weapon()).hasValueSatisfying(sword -> {
            assertThat(sword.damage()).isEqualTo("1d8");
            assertThat(sword.type()).isEqualTo("cortante");
            assertThat(sword.withTwoHands()).isEqualTo("1d10");
            assertThat(sword.martial()).isTrue();
            assertThat(sword.ranged()).isFalse();
            assertThat(sword.properties()).containsExactly(Property.VERSATILE);
            assertThat(sword.mastery()).isEqualTo("Debilitar");
        });
        assertThat(sheet(Equipment.class, "Daga").weapon()).hasValueSatisfying(dagger -> {
            assertThat(dagger.properties())
                    .containsExactlyInAnyOrder(Property.FINESSE, Property.LIGHT, Property.THROWN);
            assertThat(dagger.range()).isEqualTo("6/18");
        });
        assertThat(sheet(Equipment.class, "Cota de escamas").armor()).hasValueSatisfying(mail -> {
            assertThat(mail.base()).isEqualTo(14);
            assertThat(mail.dexterityOf(4)).isEqualTo(2);
            assertThat(mail.noisy()).isTrue();
        });
        assertThat(sheet(Equipment.class, "Armadura de placas").armor())
                .hasValueSatisfying(plate -> assertThat(plate.dexterityOf(4)).isZero())
                .hasValueSatisfying(plate -> assertThat(plate.strength()).isEqualTo(15));
        assertThat(sheet(Equipment.class, "Escudo").armor())
                .hasValueSatisfying(shield -> assertThat(shield.base()).isEqualTo(2));
        assertThat(sheet(Equipment.class, "Cota de malla").kilos()).isEqualTo(27.5);
        assertThat(sheet(Equipment.class, "Cuerda").weapon()).isEmpty();
        assertThat(EVERYTHING.stream()
                        .map(Entry::sheet)
                        .filter(Equipment.class::isInstance)
                        .map(Equipment.class::cast)
                        .filter(thing -> thing.weapon().isPresent()))
                .hasSize(38);
    }

    @Test
    void fromTheOldDocumentOnlyComesWhatIsNotInTheNewOne() {
        var old = new SpanishDocument(Edition.OLD, JsonMapper.shared(), SheetJsons.create(), Clock.systemUTC());
        var everything = old.read(old.list());

        assertThat(everything)
                .extracting(Entry::name)
                .containsExactlyInAnyOrder(
                        "Duergar",
                        "Elfo oscuro (drow)",
                        "Gnomo de las profundidades (svirfneblin)",
                        "Hombre lagarto",
                        "Orco",
                        "Semidragón rojo veterano",
                        "Semielfo",
                        "Semiorco");
        assertThat(everything)
                .allSatisfy(entry -> assertThat(entry.origin())
                        .isInstanceOfSatisfying(
                                Published.class,
                                origin -> assertThat(origin.ruleset()).isEqualTo("2014")));
        assertThat(everything)
                .extracting(Entry::id)
                .doesNotContainAnyElementsOf(EVERYTHING.stream().map(Entry::id).toList());
        var orc = (Monster) everything.stream()
                .filter(entry -> entry.name().equals("Orco"))
                .findFirst()
                .orElseThrow()
                .sheet();
        assertThat(orc.numbers().hitPoints()).isEqualTo(15);
        assertThat(orc.skills()).containsEntry(Skill.INTIMIDATION, 2);
        assertThat(orc.features(Section.ACTIONS))
                .extracting(Feature::name)
                .containsExactly("Hacha a dos manos", "Jabalina");
    }

    @Test
    void everySkillOfAMonsterIsANumberToRoll() {
        assertThat(EVERYTHING)
                .extracting(Entry::sheet)
                .filteredOn(Monster.class::isInstance)
                .map(Monster.class::cast)
                .allSatisfy(monster -> {
                    var written = monster.details().getOrDefault(Detail.SKILLS, "");
                    assertThat(monster.skills()).hasSize(written.isEmpty() ? 0 : written.split(", ").length);
                });
    }

    @Test
    void aSpellSaysWhatIsRolledForIt() {
        assertThat(sheet(Spell.class, "Bola de fuego").deed()).hasValueSatisfying(fireball -> {
            assertThat(fireball.save()).contains(Ability.DEXTERITY);
            assertThat(fireball.half()).isTrue();
            assertThat(fireball.rolls()).singleElement().satisfies(roll -> {
                assertThat(roll.dice()).isEqualTo("8d6");
                assertThat(roll.type()).isEqualTo("fuego");
                assertThat(roll.higher()).isEqualTo("1d6");
            });
        });
        assertThat(sheet(Spell.class, "Luz").deed()).isEmpty();
    }

    /** The public API has these, and nothing in Spanish must be there twice, once in each language. */
    @Test
    void theFormsOfAVampireAreOnlyOneVampire() {
        var vampire = EVERYTHING.stream()
                .filter(entry -> entry.name().equals("Vampiro"))
                .findFirst()
                .orElseThrow();

        assertThat(vampire.origin())
                .isInstanceOfSatisfying(
                        Published.class,
                        origin -> assertThat(origin.covers())
                                .containsExactlyInAnyOrder("vampire-vampire", "vampire-bat", "vampire-mist"));
    }
}
