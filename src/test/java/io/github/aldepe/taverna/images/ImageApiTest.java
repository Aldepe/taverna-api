package io.github.aldepe.taverna.images;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.People.Person;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class ImageApiTest {

    @Autowired
    People people;

    @Autowired
    Campaigns campaigns;

    @Value("${taverna.images-dir}")
    Path folder;

    private Table table;
    private String address;

    @BeforeEach
    void aCampaign() throws Exception {
        table = campaigns.withAPlayer();
        address = "/api/v1/campaigns/" + table.id() + "/token-images";
    }

    @Test
    void anImageComesBackAsItWentIn() throws Exception {
        var id = idOf(upload(table.dm(), "Esqueleto", Pictures.webp()).andExpect(status().isCreated()));

        table.dm().get(address).andExpect(jsonPath("$[*].name", contains("Esqueleto")));
        table.dm()
                .get("/api/v1/images/" + id)
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/webp"))
                .andExpect(content().bytes(Pictures.webp()))
                // Another image will have another address, but this one is not for a shared cache.
                .andExpect(header().string("Cache-Control", "max-age=31536000, private, immutable"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void theImageOfATokenIsAlreadySmall() throws Exception {
        var id = idOf(upload(table.dm(), "Esqueleto", Pictures.webp()));

        table.dm()
                .get("/api/v1/images/" + id + "/small")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("IMAGE_NOT_FOUND"));
    }

    @Test
    void whatIsNotAnImageLeavesNothingBehind() throws Exception {
        upload(table.dm(), "Un truco", "<svg onload='alert(1)'/> and more".getBytes())
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("NOT_AN_IMAGE"));

        table.dm().get(address).andExpect(jsonPath("$", hasSize(0)));
        assertThat(folder.resolve(table.id())).doesNotExist();
    }

    @Test
    void aFileThatIsTooHeavyIsRefusedWithoutReadingIt() throws Exception {
        upload(table.dm(), "Enorme", new byte[3 * 1024 * 1024]).andExpect(status().is4xxClientError());
    }

    @Test
    void onlyTheDmDealsWithTheImages() throws Exception {
        var id = idOf(upload(table.dm(), "Esqueleto", Pictures.webp()));

        for (var other : new Person[] {table.player(), people.signedIn("Oier")}) {
            var expected = other == table.player() ? 403 : 404;
            upload(other, "Mía", Pictures.webp()).andExpect(status().is(expected));
            other.get(address).andExpect(status().is(expected));
            other.delete(address + "/" + id).andExpect(status().is(expected));
            // Not even whether it exists, because its name could already say too much.
            other.get("/api/v1/images/" + id)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.reason").value("IMAGE_NOT_FOUND"));
        }
        people.browser().get("/api/v1/images/" + id).andExpect(status().isUnauthorized());
    }

    @Test
    void theImagesOfACampaignCannotBeUsedFromAnother() throws Exception {
        var id = idOf(upload(table.dm(), "Esqueleto", Pictures.webp()));
        var other = campaigns.create(table.dm(), "Mil y una deudas");

        table.dm().delete("/api/v1/campaigns/" + other + "/token-images/" + id).andExpect(status().isNotFound());
        table.dm().get("/api/v1/images/" + id).andExpect(status().isOk());
    }

    /** And not before, because it can come back. */
    @Test
    void theFilesGoAwayWhenTheTrashIsEmptied() throws Exception {
        var first = idOf(upload(table.dm(), "Esqueleto", Pictures.webp()));
        var second = idOf(upload(table.dm(), "Trasgo", Pictures.png(64, 64)));
        var files = folder.resolve(table.id());
        assertThat(files.resolve(first)).exists();

        table.dm().delete(address + "/" + first).andExpect(status().isNoContent());
        table.dm().get("/api/v1/images/" + first).andExpect(status().isNotFound());
        assertThat(files.resolve(first)).exists();
        table.dm().delete("/api/v1/trash/" + first).andExpect(status().isNoContent());
        assertThat(files.resolve(first)).doesNotExist();
        assertThat(files.resolve(second)).exists();

        table.dm().delete("/api/v1/campaigns/" + table.id()).andExpect(status().isNoContent());
        assertThat(files.resolve(second)).exists();
        table.dm().delete("/api/v1/trash/" + table.id()).andExpect(status().isNoContent());
        assertThat(files).doesNotExist();
    }

    @Test
    void aBrowserNeedsTheHeaderOfTheFormsToUploadToo() throws Exception {
        var id = idOf(upload(table.dm(), "Esqueleto", Pictures.webp()));
        assertThat(Files.size(folder.resolve(table.id()).resolve(id))).isEqualTo(Pictures.webp().length);

        table.dm().sendWithoutToken(HttpMethod.POST, address).andExpect(status().isForbidden());
    }

    @Test
    void theNameHasToSaySomething() throws Exception {
        upload(table.dm(), " \u200b ", Pictures.webp())
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("between 1 and 80")));
    }

    private ResultActions upload(Person who, String name, byte[] image) throws Exception {
        return who.upload(address, Map.of("image", image), Map.of("name", name));
    }

    private static String idOf(ResultActions answer) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
