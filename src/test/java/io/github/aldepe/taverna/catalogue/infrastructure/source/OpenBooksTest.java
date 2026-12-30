package io.github.aldepe.taverna.catalogue.infrastructure.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.sun.net.httpserver.HttpServer;
import io.github.aldepe.taverna.catalogue.application.ContentProviderPort;
import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.ProviderException;
import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.Reference;
import io.github.aldepe.taverna.catalogue.domain.Book;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Feature;
import io.github.aldepe.taverna.catalogue.domain.HeroSheet;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.MagicItemCategory;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Monster.Detail;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.catalogue.domain.MonsterSize;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Rarity;
import io.github.aldepe.taverna.catalogue.domain.Score;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.domain.SpellSchool;
import io.github.aldepe.taverna.catalogue.infrastructure.source.SpanishDocument.Edition;
import io.github.aldepe.taverna.catalogue.infrastructure.view.SheetJsons;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Amount;
import io.github.aldepe.taverna.rulebook.Background;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Change.Degree;
import io.github.aldepe.taverna.rulebook.Change.Field;
import io.github.aldepe.taverna.rulebook.Change.Grade;
import io.github.aldepe.taverna.rulebook.Change.Sense;
import io.github.aldepe.taverna.rulebook.Change.Target;
import io.github.aldepe.taverna.rulebook.Change.When;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.rulebook.Choice;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.Feat;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.HeroOption;
import io.github.aldepe.taverna.rulebook.Option;
import io.github.aldepe.taverna.rulebook.Rest;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.rulebook.Species;
import io.github.aldepe.taverna.rulebook.Species.HeroSize;
import io.github.aldepe.taverna.rulebook.Subclass;
import io.github.aldepe.taverna.rulebook.Trait;
import io.github.aldepe.taverna.shared.EntryId;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Against a server that answers like the real one. What the books say here is made up. */
class OpenBooksTest {

    private static final JsonMapper MAPPER = JsonMapper.shared();

    private final List<String> asked = new ArrayList<>();
    private HttpServer server;
    private OpenBooks books;

    @BeforeEach
    void aServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v2/", exchange -> {
            var uri = exchange.getRequestURI();
            asked.add(uri.toString());
            assertThat(exchange.getRequestHeaders().getFirst("User-Agent")).isEqualTo("Taverna");
            var question = Stream.of(uri.getQuery().split("&"))
                    .map(part -> part.split("="))
                    .collect(Collectors.toMap(part -> part[0], part -> part[1]));
            var folder = uri.getPath().split("/")[2];
            try (var file = getClass().getResourceAsStream("/catalogue/open5e/" + folder + ".json")) {
                var some = MAPPER.readTree(file)
                        .valueStream()
                        .filter(it -> isAskedFor(it, question))
                        .toList();
                var content = MAPPER.writeValueAsBytes(Map.of("count", some.size(), "results", some));
                exchange.sendResponseHeaders(200, content.length);
                exchange.getResponseBody().write(content);
            }
            exchange.close();
        });
        server.start();
        books = booksAt(
                Optional.of(URI.create("http://127.0.0.1:" + server.getAddress().getPort())));
    }

    private static boolean isAskedFor(JsonNode it, Map<String, String> question) {
        var keys = question.get("key__in");
        return keys == null
                ? it.path("document").path("key").asString().equals(question.get("document__key"))
                : List.of(keys.split(",")).contains(it.path("key").asString());
    }

    @AfterEach
    void closeIt() {
        server.stop(0);
    }

    private static OpenBooks booksAt(Optional<URI> address) {
        var document = new SpanishDocument(Edition.NEW, MAPPER, SheetJsons.create(), Clock.systemUTC());
        return new OpenBooks(address, document, MAPPER, Clock.systemUTC());
    }

    private ContentProviderPort book(String id) {
        return books.provider(new SourceId(EntrySource.OPEN5E, id)).orElseThrow();
    }

    private Entry read(EntryKind kind, String id) {
        var book = id.substring(0, id.indexOf('_'));
        return book(book).read(List.of(new Reference(kind, id))).getFirst();
    }

    private <T extends HeroOption> T option(EntryKind kind, String id, Class<T> type) {
        return type.cast(((HeroSheet) read(kind, id).sheet()).option());
    }

    private static Trait trait(HeroOption option, String name) {
        return option.traits().stream()
                .filter(trait -> trait.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void everyBookSaysWhoseItIsAndHasAnOpenLicence() {
        assertThat(books.all()).hasSize(18).allSatisfy(book -> {
            assertThat(book.publisher()).isNotBlank();
            assertThat(book.licences()).isNotEmpty().isSubsetOf("CC-BY-4.0", "OGL-1.0a");
            assertThat(book.address()).hasScheme("https");
            assertThat(book.contents()).isNotEmpty();
        });
        assertThat(books.all()).extracting(Book::id).doesNotHaveDuplicates();
        assertThat(booksAt(Optional.empty()).all()).isEmpty();
        assertThat(books.provider(new SourceId(EntrySource.OPEN5E, "a book of somebody else")))
                .isEmpty();
    }

    @Test
    void aBookOnlyListsWhatTheCatalogueCanHave() {
        assertThat(book("toh").list())
                .containsExactlyInAnyOrder(
                        new Reference(EntryKind.SPELL, "toh_lantern-burst"),
                        new Reference(EntryKind.SPELL, "toh_light"),
                        new Reference(EntryKind.SUBCLASS, "toh_oath-of-the-inn"),
                        // The two subspecies go inside of it.
                        new Reference(EntryKind.SPECIES, "toh_shelf-folk"),
                        new Reference(EntryKind.BACKGROUND, "toh_innkeepers-child"),
                        new Reference(EntryKind.FEAT, "toh_barrel-lifter"));
        // The document already has a wizard.
        assertThat(book("bfrd").list())
                .containsExactlyInAnyOrder(
                        new Reference(EntryKind.CLASS, "bfrd_witch"),
                        new Reference(EntryKind.SUBCLASS, "bfrd_night-shift"));
        assertThat(asked).allSatisfy(question -> assertThat(question).contains("format=json", "limit="));
    }

    @Test
    void aMonsterHasTheSheetOfTheOthers() {
        var entry = read(EntryKind.MONSTER, "tdcs_landlord-of-the-deep");
        var landlord = (Monster) entry.sheet();

        assertThat(entry.origin()).isInstanceOfSatisfying(Published.class, origin -> {
            assertThat(origin.from()).isEqualTo(new SourceId(EntrySource.OPEN5E, "tdcs"));
            assertThat(origin.version()).isEqualTo("Tal’Dorei Campaign Setting");
            assertThat(origin.licence()).isEqualTo("OGL-1.0a");
            assertThat(origin.ruleset()).isEqualTo("2014");
            assertThat(origin.language()).isEqualTo(EntryLanguage.ENGLISH);
        });
        assertThat(landlord.sizes()).containsExactly(MonsterSize.GARGANTUAN);
        assertThat(landlord.numbers().speed()).isEqualTo("0 ft., fly 40 ft. (hover)");
        assertThat(landlord.numbers().hitDice()).isEqualTo("16d12 + 48");
        assertThat(landlord.numbers().proficiency()).isEqualTo(4);
        assertThat(landlord.abilities()).containsEntry(Ability.STRENGTH, new Score(42, 16));
        assertThat(landlord.details())
                .containsEntry(Detail.SKILLS, "Persuasion +9, Sleight of Hand +4")
                .containsEntry(Detail.RESISTANCES, "cold")
                .containsEntry(Detail.IMMUNITIES, "poison; charmed")
                .containsEntry(Detail.SENSES, "Darkvision 120 ft., Passive Perception 11");
        assertThat(landlord.skills()).containsEntry(Skill.SLEIGHT_OF_HAND, 4);
        assertThat(landlord.features(Section.TRAITS)).extracting(Feature::name).containsExactly("Rent Day");
        assertThat(landlord.features(Section.ACTIONS))
                .extracting(Feature::name)
                .containsExactly("Spellcasting", "Eviction");
        assertThat(landlord.features(Section.ACTIONS).getFirst().text())
                .endsWith(
                        "- **At will:** *light*, *message*\n- **1/day each:** *darkness*, *hold person* (as an action)");
        assertThat(landlord.features(Section.REACTIONS))
                .extracting(Feature::name, Feature::text)
                .containsExactly(tuple("Out!", "Out! Everybody has to leave the room"));
        assertThat(landlord.features(Section.LEGENDARY_ACTIONS))
                .extracting(Feature::name)
                .containsExactly("Slam the Door (Costs 2 Actions) (Human Form Only)");
        assertThat(landlord.powers(false))
                .extracting(power -> power.name() + "/" + power.times())
                .containsExactly("Rent Day/3", "darkness/1", "hold person/1", "Eviction/1", "/1", "/2");
    }

    @Test
    void aSpellSaysWhatIsRolledAndWhoCastsIt() {
        var burst = (Spell) read(EntryKind.SPELL, "toh_lantern-burst").sheet();

        assertThat(burst.classes()).containsExactly(CharacterClass.WIZARD, CharacterClass.SORCERER);
        assertThat(burst.castingTime()).isEqualTo("Reaction, which you take when a light goes out");
        assertThat(burst.components()).isEqualTo("V, M (a drop of oil)");
        assertThat(burst.duration()).isEqualTo("Instantaneous");
        assertThat(burst.text())
                .startsWith("A lantern breaks.\n\nEach creature")
                .contains("\n\n**Using a Higher-Level Spell Slot.** The damage");
        assertThat(burst.deed()).hasValueSatisfying(deed -> {
            assertThat(deed.save()).contains(Ability.DEXTERITY);
            assertThat(deed.half()).isTrue();
            assertThat(deed.rolls())
                    .extracting(roll -> roll.dice() + " " + roll.type() + " +" + roll.higher() + "/" + roll.every())
                    .containsExactly("3d6 fuego +1d6/2");
        });

        // It does not say who casts it, so it is for whoever casts the one with the same name.
        var light = (Spell) read(EntryKind.SPELL, "toh_light").sheet();
        assertThat(light.classes())
                .containsExactlyInAnyOrder(
                        CharacterClass.BARD, CharacterClass.CLERIC, CharacterClass.SORCERER, CharacterClass.WIZARD);
        assertThat(light.school()).isEqualTo(SpellSchool.TRANSMUTATION);
        assertThat(light.castingTime()).isEqualTo("10 minutes");
        assertThat(light.duration()).isEqualTo("Concentration, up to 1 hour");
        assertThat(light.deed()).isEmpty();
    }

    @Test
    void aMagicItemSaysWhoCanUseItAndWhichWeaponItIs() {
        var mug = (MagicItem) read(EntryKind.MAGIC_ITEM, "vom_bottomless-mug").sheet();
        var sword = (MagicItem) read(EntryKind.MAGIC_ITEM, "vom_the-last-word").sheet();

        assertThat(mug.category()).isEqualTo(MagicItemCategory.WONDROUS);
        assertThat(mug.rarity()).isEqualTo(Rarity.VERY_RARE);
        assertThat(mug.attunement()).isEqualTo("requires attunement by a bard");
        assertThat(mug.text()).endsWith("empty.\n\n| d4 | Drink |\n|---|---|\n| 1 | Water |\n| 2 | Cider |");
        assertThat(sword.category()).isEqualTo(MagicItemCategory.WEAPON);
        assertThat(sword.only()).isEqualTo("Longsword");
        assertThat(sword.attunement()).isEmpty();
    }

    @Test
    void aSubclassOfTheOldRulesBeginsAtTheThirdLevelAndGivesItsSpells() {
        var oath = option(EntryKind.SUBCLASS, "toh_oath-of-the-inn", Subclass.class);

        assertThat(oath.ofClass()).isEqualTo(Published.idFor(EntrySource.SRD, EntryKind.CLASS, "paladin"));
        assertThat(oath.traits())
                .extracting(Trait::name, Trait::level)
                .containsExactly(tuple("House Rules", 3), tuple("Oath Spells", 3), tuple("Last Round", 7));
        // The one that depends on the snow is only in the text.
        assertThat(trait(oath, "House Rules").changes())
                .containsExactly(
                        new Change.Proficiency(3, Field.SKILL, List.of("INSIGHT"), Grade.PROFICIENT),
                        new Change.Defence(3, Degree.RESISTANCE, List.of("frío")));
        assertThat(trait(oath, "Oath Spells").changes())
                .containsExactly(
                        new Change.Grants(3, spell(EntrySource.SRD, "alarm"), Optional.empty()),
                        new Change.Grants(3, spell(EntrySource.OPEN5E, "toh_lantern-burst"), Optional.empty()),
                        new Change.Grants(9, spell(EntrySource.SRD, "heroes-feast"), Optional.empty()));
        assertThat(trait(oath, "Last Round").changes())
                .containsExactly(new Change.Uses(
                        7,
                        "Last Round",
                        new Amount.OfAbility(Ability.CHARISMA, 1),
                        Rest.LONG,
                        0,
                        false,
                        Optional.empty()));
    }

    private static EntryId spell(EntrySource source, String id) {
        return Published.idFor(source, EntryKind.SPELL, id);
    }

    @Test
    void aWholeClassComesWithItsTableAndItsSlots() {
        var witch = option(EntryKind.CLASS, "bfrd_witch", HeroClass.class);

        assertThat(witch.die()).isEqualTo(8);
        assertThat(witch.saves()).containsExactly(Ability.CHARISMA, Ability.WISDOM);
        assertThat(witch.skills().count()).isEqualTo(2);
        assertThat(witch.skills().from()).containsExactly(Skill.ARCANA, Skill.MEDICINE, Skill.SLEIGHT_OF_HAND);
        assertThat(witch.weapons()).containsExactly("SIMPLE");
        assertThat(witch.armor()).containsExactly("LIGHT");
        assertThat(witch.equipment()).isEqualTo("A dagger and a hat");
        assertThat(witch.casting()).hasValueSatisfying(casting -> {
            assertThat(casting.ability()).isEqualTo(Ability.WISDOM);
            assertThat(casting.cantripsAt(1)).isEqualTo(3);
            assertThat(casting.preparedAt(20)).isEqualTo(21);
            assertThat(casting.slotsAt(1)).containsExactly(4);
            assertThat(casting.slotsAt(3)).containsExactly(4, 2);
        });
        assertThat(witch.traits()).extracting(Trait::name).containsExactly("Brew", "Improvement");
        assertThat(trait(witch, "Improvement").choices())
                .extracting(
                        Choice::of,
                        choice -> ((Amount.Steps) choice.amount()).steps().size())
                .containsExactly(tuple(Of.FEAT, 5));
        assertThat(trait(witch, "Brew").changes())
                .containsExactly(new Change.Uses(1, "Brew", Amount.ONE, Rest.SHORT, 0, false, Optional.empty()));
        assertThat(option(EntryKind.SUBCLASS, "bfrd_night-shift", Subclass.class)
                        .ofClass())
                .isEqualTo(Published.idFor(EntrySource.OPEN5E, EntryKind.CLASS, "bfrd_witch"));
    }

    @Test
    void aSpeciesHasItsSubspeciesInsideAndCanStillRaiseTheScores() {
        var folk = option(EntryKind.SPECIES, "toh_shelf-folk", Species.class);

        assertThat(folk.sizes()).containsExactly(HeroSize.SMALL);
        assertThat(folk.speed()).isEqualTo(7.5);
        assertThat(folk.traits())
                .extracting(Trait::name)
                .containsExactly("Details", "Ability Score Increase", "Superior Darkvision", "Subrace");
        assertThat(trait(folk, "Details").text())
                .startsWith("They live among the jars.\n\n**Age.** They get old.\n\n**Size.**");
        assertThat(trait(folk, "Superior Darkvision").changes())
                .containsExactly(new Change.Senses(1, Sense.DARKVISION, 36));
        var before = trait(folk, "Ability Score Increase").choices().getFirst().options();
        assertThat(before).extracting(Option::key).containsExactly("con-el-trasfondo", "con-la-especie");
        assertThat(before.getFirst().changes()).isEmpty();
        assertThat(before.getLast().changes()).containsExactly(new Change.Raise(1, Ability.DEXTERITY, 2, 20));
        assertThat(before.getLast().choices())
                .extracting(Choice::of, Choice::which)
                .containsExactly(tuple(Of.INCREASE, List.of("WISDOM", "CHARISMA")));

        var kinds = trait(folk, "Subrace").choices().getFirst().options();
        assertThat(kinds).extracting(Option::name).containsExactly("Top Shelf", "Bottom Shelf");
        assertThat(kinds.getFirst().choices())
                .extracting(Choice::key, Choice::of)
                .containsExactly(
                        tuple("ability-score-increase-eleccion", Of.OPTION), tuple("good-view-habilidad-1", Of.SKILL));
        assertThat(kinds.getLast().text()).isEqualTo("**Dusty.** You have resistance to poison damage.");
        assertThat(kinds.getLast().changes())
                .containsExactly(new Change.Defence(1, Degree.RESISTANCE, List.of("veneno")));
    }

    @Test
    void aBackgroundOfTheOldRulesLeavesTheScoresAndTheFeatToWhoeverHasIt() {
        var child = option(EntryKind.BACKGROUND, "toh_innkeepers-child", Background.class);

        assertThat(child.abilities()).isEmpty();
        assertThat(child.feat()).isEmpty();
        assertThat(child.skills()).containsExactly(Skill.PERSUASION);
        assertThat(child.tools()).isEmpty();
        assertThat(child.equipment()).isEqualTo("An apron and 10 gp");
        assertThat(trait(child, "Skill Proficiencies").choices().getFirst().which())
                .containsExactly("INSIGHT", "SLEIGHT_OF_HAND");
        assertThat(trait(child, "Languages").choices().getFirst().amount()).isEqualTo(new Amount.Fixed(2));
        assertThat(trait(child, "A Bed for Everybody").text()).isEqualTo("There is always a room.");
        assertThat(trait(child, "Details").text()).contains("**Suggested Characteristics.** ## Ideals");
    }

    @Test
    void aFeatChangesTheNumbersThatItSays() {
        var lifter = option(EntryKind.FEAT, "toh_barrel-lifter", Feat.class);

        assertThat(lifter.requirements()).isEqualTo("Strength 13 or higher");
        assertThat(lifter.text()).startsWith("You carry barrels.\n\n- Increase your Strength");
        assertThat(lifter.choices())
                .extracting(Choice::of, Choice::which)
                .containsExactly(tuple(Of.INCREASE, List.of("STRENGTH", "CONSTITUTION")));
        assertThat(lifter.changes())
                .containsExactly(
                        new Change.Bonus(1, Target.SPEED, new Amount.Fixed(3), When.ALWAYS, List.of()),
                        new Change.Bonus(1, Target.HIT_POINTS, new Amount.PerLevel(1), When.ALWAYS, List.of()));
    }

    @Test
    void whatIsNotUnderstoodDoesNotStopTheRest() {
        var strange = new Reference(EntryKind.MONSTER, "tdcs_of-nothing-known");
        var landlord = new Reference(EntryKind.MONSTER, "tdcs_landlord-of-the-deep");

        assertThat(book("tdcs").read(List.of(strange, landlord)))
                .extracting(Entry::name)
                .containsExactly("Landlord of the Deep");
        // If nothing is, the book has changed, and somebody has to know it.
        assertThatThrownBy(() -> book("tdcs").read(List.of(strange)))
                .isInstanceOfSatisfying(
                        ProviderException.class, e -> assertThat(e.trouble()).isEqualTo(SourceTrouble.NOT_UNDERSTOOD));
        server.stop(0);
        assertThatThrownBy(() -> book("tdcs").read(List.of(landlord)))
                .isInstanceOfSatisfying(
                        ProviderException.class, e -> assertThat(e.trouble()).isEqualTo(SourceTrouble.UNREACHABLE));
    }

    @Test
    void theirMarksAreTurnedIntoTheOnesOfHere() {
        assertThat(EnglishText.clean(
                        "#### A title\r\nSee [the light](https://example.com/light)<br>and _this_ &amp; that.\n"
                                + "* one\n* two\n\n1. first\n2. second\n***Bold.*** **_Both._** snake_case_name"))
                .isEqualTo(
                        "## A title\n\nSee the light\n\nand *this* & that.\n\n- one\n- two\n\n1. first\n2. second\n\n"
                                + "**Bold.** **Both.** snake_case_name");
    }
}
