package io.github.aldepe.taverna.story;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.images.Pictures;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.web.servlet.ResultActions;

/** What the tests of the story do again and again. */
public final class Stories {

    static final Map<String, Object> NOBODY = Map.of("everybody", false, "players", List.of());
    public static final Map<String, Object> EVERYBODY = Map.of("everybody", true, "players", List.of());

    private Stories() {}

    static String address(String campaign) {
        return "/api/v1/campaigns/" + campaign;
    }

    public static String page(String campaign, UUID page) {
        return address(campaign) + "/pages/" + page;
    }

    public static UUID addPage(Browser dm, String campaign, String kind, String title) throws Exception {
        return addPage(dm, campaign, kind, title, null);
    }

    public static UUID addPage(Browser dm, String campaign, String kind, String title, UUID parent) throws Exception {
        var id = UUID.randomUUID();
        var body = new HashMap<String, Object>(Map.of("id", id, "kind", kind, "title", title));
        body.put("parent", parent);
        dm.post(address(campaign) + "/pages", body).andExpect(status().isNoContent());
        return id;
    }

    static UUID addPiece(Browser dm, String campaign, UUID page, String kind, String title, String text)
            throws Exception {
        return addPiece(dm, campaign, page, kind, title, text, null);
    }

    static UUID addLink(Browser dm, String campaign, UUID page, UUID link) throws Exception {
        return addPiece(dm, campaign, page, "LINK", "", "", link);
    }

    private static UUID addPiece(
            Browser dm, String campaign, UUID page, String kind, String title, String text, UUID link)
            throws Exception {
        var id = UUID.randomUUID();
        var body = new HashMap<String, Object>(Map.of("id", id, "kind", kind, "title", title, "cue", "", "text", text));
        body.put("link", link);
        dm.post(page(campaign, page) + "/pieces", body).andExpect(status().isNoContent());
        return id;
    }

    static UUID addPicture(Browser dm, String campaign, UUID page) throws Exception {
        var id = UUID.randomUUID();
        dm.upload(
                        page(campaign, page) + "/pieces/pictures",
                        Map.of("image", Pictures.webp(), "small", Pictures.webp()),
                        Map.of("piece", Map.of("id", id, "caption", "El faro de noche")))
                .andExpect(status().isNoContent());
        return id;
    }

    static ResultActions uploadPicture(Browser who, String campaign, UUID page) throws Exception {
        return who.upload(
                page(campaign, page) + "/picture",
                Map.of("image", Pictures.webp(), "small", Pictures.webp()),
                Map.of());
    }

    static void show(Browser dm, String campaign, UUID page, UUID piece, Map<String, Object> readers) throws Exception {
        dm.put(page(campaign, page) + "/pieces/" + piece + "/readers", readers).andExpect(status().isNoContent());
    }

    public static void show(Browser dm, String campaign, UUID page, Map<String, Object> readers) throws Exception {
        dm.put(page(campaign, page) + "/readers", readers).andExpect(status().isNoContent());
    }

    static ResultActions present(Browser who, String campaign, UUID scene) throws Exception {
        var body = new HashMap<String, Object>();
        body.put("scene", scene);
        return who.put(address(campaign) + "/stage/scene", body);
    }

    static ResultActions play(Browser who, String campaign, UUID session) throws Exception {
        var body = new HashMap<String, Object>();
        body.put("session", session);
        return who.put(address(campaign) + "/stage/session", body);
    }

    static Map<String, Object> cover(String title, String playersTitle, int version) {
        return new HashMap<>(Map.of(
                "title",
                title,
                "playersTitle",
                playersTitle,
                "tags",
                List.of(),
                "focus",
                Map.of("x", 50, "y", 50),
                "version",
                version));
    }

    static Map<String, Object> scene(String title, String playersTitle, int version) {
        var cover = cover(title, playersTitle, version);
        cover.put("status", "READY");
        cover.put("weather", "RAIN");
        return cover;
    }

    static Map<String, Object> note(UUID id, UUID page, String text, boolean shared) {
        var note = new HashMap<String, Object>(Map.of("id", id, "title", "", "text", text, "shared", shared));
        note.put("page", page);
        return note;
    }
}
