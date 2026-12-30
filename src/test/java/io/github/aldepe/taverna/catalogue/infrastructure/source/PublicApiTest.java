package io.github.aldepe.taverna.catalogue.infrastructure.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.sun.net.httpserver.HttpServer;
import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.ProviderException;
import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.Reference;
import io.github.aldepe.taverna.catalogue.domain.Ability;
import io.github.aldepe.taverna.catalogue.domain.CharacterClass;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.Equipment.Fact;
import io.github.aldepe.taverna.catalogue.domain.EquipmentCategory;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.MagicItemCategory;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Monster.Detail;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Rarity;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.Score;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.Power.Comeback;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Against a server that gives what the real one gave on the 30th of December of 2026. */
class PublicApiTest {

    private static final String LIST = """
            {"count": %d, "results": [%s]}""";

    private final List<String> asked = new ArrayList<>();
    private HttpServer server;
    private PublicApi api;

    @BeforeEach
    void aServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/2024/", exchange -> {
            var path = exchange.getRequestURI().getPath().substring("/api/2024/".length());
            asked.add(path);
            assertThat(exchange.getRequestHeaders().getFirst("User-Agent")).isEqualTo("Taverna");
            try (var file = getClass().getResourceAsStream("/catalogue/public-api/" + path + ".json")) {
                var content = file == null ? new byte[0] : file.readAllBytes();
                exchange.sendResponseHeaders(file == null ? 404 : 200, content.length == 0 ? -1 : content.length);
                exchange.getResponseBody().write(content);
            }
            exchange.close();
        });
        server.start();
        api = apiAt("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void closeIt() {
        server.stop(0);
    }

    private static PublicApi apiAt(String address) {
        return new PublicApi(URI.create(address), JsonMapper.shared(), Clock.systemUTC());
    }

    private Entry read(EntryKind kind, String id) {
        return api.read(List.of(new Reference(kind, id))).getFirst();
    }

    /** It answers this to everything that has this name. */
    private void answers(String path, int status, String text) {
        server.createContext("/api/2024/" + path, exchange -> {
            asked.add(exchange.getRequestURI().getPath());
            var content = text.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1:1/somewhere/else");
            exchange.sendResponseHeaders(status, content.length == 0 ? -1 : content.length);
            exchange.getResponseBody().write(content);
            exchange.close();
        });
    }

    @Test
    void aMonsterComesWithTheSameNumbersAsInTheDocument() {
        var entry = read(EntryKind.MONSTER, "adult-red-dragon");
        var dragon = (Monster) entry.sheet();

        assertThat(entry.name()).isEqualTo("Adult Red Dragon");
        assertThat(entry.origin())
                .isInstanceOfSatisfying(
                        Published.class, origin -> assertThat(origin.language()).isEqualTo(EntryLanguage.ENGLISH));
        assertThat(dragon.numbers().armorClass()).isEqualTo(19);
        assertThat(dragon.numbers().hitPoints()).isEqualTo(256);
        assertThat(dragon.numbers().hitDice()).isEqualTo("19d12 + 133");
        assertThat(dragon.numbers().speed()).isEqualTo("40 ft., climb 40 ft., fly 80 ft.");
        assertThat(dragon.abilities())
                .containsEntry(Ability.STRENGTH, new Score(27, 8))
                .containsEntry(Ability.DEXTERITY, new Score(10, 6));
        assertThat(dragon.worth().challenge().text()).isEqualTo("17");
        assertThat(dragon.worth().experienceInLair()).contains(20000);
        assertThat(dragon.details())
                .containsEntry(Detail.SKILLS, "Perception +13, Stealth +6")
                .containsEntry(Detail.IMMUNITIES, "fire")
                .containsEntry(Detail.LANGUAGES, "Common, Draconic");
        assertThat(dragon.features(Section.ACTIONS)).hasSize(4);
        assertThat(dragon.powers(true))
                .extracting(Power::name, Power::comeback, Power::times)
                .containsExactly(
                        tuple("Legendary Resistance", Comeback.DAY, 4),
                        tuple("Fire Breath", Comeback.RECHARGE, 1),
                        tuple("Fireball", Comeback.DAY, 1));
    }

    @Test
    void theOtherKindsComeTranslatedToTheSheetsOfHere() {
        assertThat((Spell) read(EntryKind.SPELL, "fireball").sheet())
                .satisfies(spell -> assertThat(spell.level()).isEqualTo(3))
                .satisfies(spell ->
                        assertThat(spell.classes()).containsExactly(CharacterClass.SORCERER, CharacterClass.WIZARD))
                .satisfies(
                        spell -> assertThat(spell.components()).isEqualTo("V, S, M (a ball of bat guano and sulfur)"))
                .satisfies(spell -> assertThat(spell.text()).contains("8d6", "**Using a Higher-Level Spell Slot.**"));
        assertThat((Equipment) read(EntryKind.EQUIPMENT, "longsword").sheet())
                .satisfies(sword -> assertThat(sword.category()).isEqualTo(EquipmentCategory.MARTIAL_MELEE))
                .satisfies(sword -> assertThat(sword.cost()).isEqualTo("15 gp"))
                .satisfies(sword -> assertThat(sword.facts())
                        .containsEntry(Fact.DAMAGE, "1d8 Slashing")
                        .containsEntry(Fact.MASTERY, "Sap"));
        assertThat((Equipment) read(EntryKind.EQUIPMENT, "chain-mail").sheet())
                .satisfies(mail -> assertThat(mail.facts())
                        .containsEntry(Fact.ARMOR_CLASS, "16")
                        .containsEntry(Fact.STRENGTH, "Str 13")
                        .containsEntry(Fact.STEALTH, "Disadvantage"));
        assertThat((Equipment) read(EntryKind.EQUIPMENT, "thieves-tools").sheet())
                .satisfies(tools -> assertThat(tools.facts()).containsEntry(Fact.USE, "Pick a lock, Disarm a trap"));
        assertThat((MagicItem) read(EntryKind.MAGIC_ITEM, "horn-of-valhalla-1").sheet())
                .satisfies(horn -> assertThat(horn.category()).isEqualTo(MagicItemCategory.WONDROUS))
                .satisfies(horn -> assertThat(horn.rarity()).isEqualTo(Rarity.RARE))
                .satisfies(horn -> assertThat(horn.text()).contains("|\n|---|"));
        assertThat((Rule) read(EntryKind.RULE, "exhaustion").sheet())
                .satisfies(tired -> assertThat(tired.text()).contains("\n\n**Exhaustion Levels.**"));
    }

    @Test
    void theListsOnlyHaveNamesThatCouldBeOnes() {
        for (var folder : List.of("spells", "equipment", "magic-items", "conditions")) {
            answers(folder, 200, LIST.formatted(0, ""));
        }
        answers("monsters", 200, LIST.formatted(3, """
                {"index": "aboleth", "name": "Aboleth", "url": "http://127.0.0.1:1/steal"},
                {"index": "../../../secrets"}, {"index": "a/b"}, {"index": "x?y=1"}, {"name": "Nothing"}"""));

        assertThat(api.list()).containsExactly(new Reference(EntryKind.MONSTER, "aboleth"));
    }

    @Test
    void itSaysWhyItHasNotWorked() {
        assertTrouble(SourceTrouble.REFUSED, "a-monster-that-is-not-there");

        answers("monsters/tired", 429, "Too many requests");
        assertTrouble(SourceTrouble.REFUSED, "tired");

        answers("monsters/html", 200, "<html>We are closed</html>");
        assertTrouble(SourceTrouble.NOT_UNDERSTOOD, "html");

        answers("monsters/other", 200, "{\"name\": \"Something\", \"type\": \"a type that did not exist\"}");
        assertTrouble(SourceTrouble.NOT_UNDERSTOOD, "other");

        // It never goes where the answer says.
        answers("monsters/moved", 302, "");
        assertTrouble(SourceTrouble.REFUSED, "moved");

        answers("monsters/huge", 200, "[" + " ".repeat(3 * 1024 * 1024) + "]");
        assertTrouble(SourceTrouble.NOT_UNDERSTOOD, "huge");
        assertThat(asked).hasSize(6);

        server.stop(0);
        assertTrouble(SourceTrouble.UNREACHABLE, "aboleth");
    }

    private void assertTrouble(SourceTrouble trouble, String id) {
        assertThatThrownBy(() -> read(EntryKind.MONSTER, id))
                .as(id)
                .isInstanceOfSatisfying(
                        ProviderException.class, e -> assertThat(e.trouble()).isEqualTo(trouble));
    }
}
