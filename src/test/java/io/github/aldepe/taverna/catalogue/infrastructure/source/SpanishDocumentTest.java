package io.github.aldepe.taverna.catalogue.infrastructure.source;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.Reference;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.Equipment.Fact;
import io.github.aldepe.taverna.catalogue.domain.EquipmentCategory;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.catalogue.domain.MonsterSize;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Rarity;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.RuleFamily;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.infrastructure.view.SheetJsons;
import io.github.aldepe.taverna.shared.Enamel;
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
            new SpanishDocument(JsonMapper.shared(), SheetJsons.create(), Clock.systemUTC());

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
                .containsEntry(EntryKind.RULE, 308L);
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
        };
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
