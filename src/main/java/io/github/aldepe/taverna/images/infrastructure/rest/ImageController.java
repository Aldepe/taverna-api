package io.github.aldepe.taverna.images.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.images.application.AddTokenImage;
import io.github.aldepe.taverna.images.application.DeleteTokenImage;
import io.github.aldepe.taverna.images.application.ImageFilesPort;
import io.github.aldepe.taverna.images.application.ImageFilesPort.Version;
import io.github.aldepe.taverna.images.application.ListTokenImages;
import io.github.aldepe.taverna.images.application.ReadImage;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "images")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such image for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = ImageProblemResponse.class)))
class ImageController {

    private static final int UPLOADS_OF_ONE_ACCOUNT = 200;
    /** Another image is another address, so this one can be kept. But only in the browser of who has asked for it. */
    private static final CacheControl FOREVER =
            CacheControl.maxAge(Duration.ofDays(365)).cachePrivate().immutable();

    private final AddTokenImage addTokenImage;
    private final ListTokenImages listTokenImages;
    private final DeleteTokenImage deleteTokenImage;
    private final ReadImage readImage;
    private final ImageFilesPort files;
    private final AttemptLimiter attempts;

    ImageController(
            AddTokenImage addTokenImage,
            ListTokenImages listTokenImages,
            DeleteTokenImage deleteTokenImage,
            ReadImage readImage,
            ImageFilesPort files,
            AttemptLimiter attempts) {
        this.addTokenImage = addTokenImage;
        this.listTokenImages = listTokenImages;
        this.deleteTokenImage = deleteTokenImage;
        this.readImage = readImage;
        this.files = files;
        this.attempts = attempts;
    }

    @GetMapping(path = "/campaigns/{campaign}/token-images", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "listTokenImages", summary = "The images that the tokens can use. Only the DM")
    @ApiResponse(responseCode = "200")
    List<TokenImageResponse> list(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return listTokenImages.execute(new CampaignId(campaign), me.id()).stream()
                .map(TokenImageResponse::of)
                .toList();
    }

    @PostMapping(
            path = "/campaigns/{campaign}/token-images",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "addTokenImage", summary = "Upload an image for the tokens. Only the DM")
    @ApiResponse(responseCode = "201")
    TokenImageResponse add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @RequestParam String name,
            @RequestPart MultipartFile image)
            throws IOException {
        attempts.count("images of " + me.id(), UPLOADS_OF_ONE_ACCOUNT);
        return TokenImageResponse.of(addTokenImage.execute(new CampaignId(campaign), me.id(), name, image.getBytes()));
    }

    @DeleteMapping("/campaigns/{campaign}/token-images/{image}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteTokenImage",
            summary = "Delete an image. The tokens that were using it stay without one. Only the DM")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID image) {
        deleteTokenImage.execute(new CampaignId(campaign), me.id(), new ImageId(image));
    }

    @GetMapping("/images/{image}")
    @Operation(
            operationId = "getImage",
            summary = "The image itself. The players only get the ones that they are being shown")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "image/*"))
    ResponseEntity<Resource> read(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID image) {
        var found = readImage.execute(new ImageId(image), me.id());
        return give(found, Version.WHOLE);
    }

    @GetMapping("/images/{image}/small")
    @Operation(operationId = "getSmallImage", summary = "The image of a map or a picture, small enough for a list")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "image/*"))
    ResponseEntity<Resource> readSmall(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID image) {
        var found = readImage.execute(new ImageId(image), me.id());
        return give(found, Version.SMALL);
    }

    private ResponseEntity<Resource> give(Image image, Version version) {
        return ResponseEntity.ok()
                .cacheControl(FOREVER)
                .contentType(MediaType.parseMediaType(image.file().format().mediaType()))
                .body(new InputStreamResource(files.open(image, version)));
    }

    record TokenImageResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name) {

        static TokenImageResponse of(Image image) {
            return new TokenImageResponse(image.id().value(), image.name());
        }
    }
}
