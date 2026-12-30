package io.github.aldepe.taverna.tabletop;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.images.Pictures;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.web.servlet.ResultActions;

/** What the tests of the table do again and again. */
public final class Maps {

    static final Map<String, Object> GRID =
            Map.of("kind", "SQUARE", "size", 10, "x", 0, "y", 0, "visible", true, "metres", 1.5);

    private Maps() {}

    static String address(String campaign) {
        return "/api/v1/campaigns/" + campaign + "/maps";
    }

    static ResultActions upload(Browser who, String campaign, String name) throws Exception {
        return who.upload(
                address(campaign),
                Map.of("image", Pictures.webp(), "small", Pictures.webp()),
                Map.of("map", Map.of("name", name, "grid", GRID)));
    }

    public static String add(Browser dm, String campaign, String name) throws Exception {
        return JsonPath.read(
                upload(dm, campaign, name)
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
    }

    public static ResultActions show(Browser dm, String campaign, String map) throws Exception {
        var body = new HashMap<String, Object>();
        body.put("map", map);
        return dm.put("/api/v1/campaigns/" + campaign + "/table/map", body);
    }

    public static Map<String, Object> creature(String name, UUID owner) {
        var creature = new HashMap<String, Object>(
                Map.of("id", UUID.randomUUID(), "name", name, "size", 1, "fallen", false, "states", List.of()));
        if (owner != null) {
            creature.put("owner", owner);
        }
        return creature;
    }

    public static Map<String, Object> token(UUID id, Map<String, Object> creature, boolean hidden) {
        return new HashMap<>(Map.of(
                "type", "PUT_TOKEN", "id", id, "creature", creature, "x", 5, "y", 5, "rotation", 0, "hidden", hidden));
    }

    public static Map<String, Object> token(UUID id, String name, UUID owner, boolean hidden) {
        return token(id, creature(name, owner), hidden);
    }
}
