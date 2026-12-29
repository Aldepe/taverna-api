package io.github.aldepe.taverna.story.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.story.application.AddPage;
import io.github.aldepe.taverna.story.application.ChangePicture;
import io.github.aldepe.taverna.story.application.DeletePage;
import io.github.aldepe.taverna.story.application.EditPage;
import io.github.aldepe.taverna.story.application.MovePage;
import io.github.aldepe.taverna.story.application.ReadPage;
import io.github.aldepe.taverna.story.application.ReadStory;
import io.github.aldepe.taverna.story.application.ShowPage;
import io.github.aldepe.taverna.story.domain.Cover;
import io.github.aldepe.taverna.story.domain.Focus;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.PageStatus;
import io.github.aldepe.taverna.story.domain.SeenStory;
import io.github.aldepe.taverna.story.domain.Weather;
import io.github.aldepe.taverna.story.infrastructure.view.CoverView;
import io.github.aldepe.taverna.story.infrastructure.view.CoverView.FocusView;
import io.github.aldepe.taverna.story.infrastructure.view.PageView;
import io.github.aldepe.taverna.story.infrastructure.view.ReadersView;
import io.github.aldepe.taverna.story.infrastructure.view.StageView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "pages")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such page for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = StoryProblemResponse.class)))
class PageController {

    static final int PICTURES_OF_ONE_ACCOUNT = 200;

    private final ReadStory readStory;
    private final ReadPage readPage;
    private final AddPage addPage;
    private final EditPage editPage;
    private final MovePage movePage;
    private final DeletePage deletePage;
    private final ShowPage showPage;
    private final ChangePicture changePicture;
    private final AttemptLimiter attempts;

    PageController(
            ReadStory readStory,
            ReadPage readPage,
            AddPage addPage,
            EditPage editPage,
            MovePage movePage,
            DeletePage deletePage,
            ShowPage showPage,
            ChangePicture changePicture,
            AttemptLimiter attempts) {
        this.readStory = readStory;
        this.readPage = readPage;
        this.addPage = addPage;
        this.editPage = editPage;
        this.movePage = movePage;
        this.deletePage = deletePage;
        this.showPage = showPage;
        this.changePicture = changePicture;
        this.attempts = attempts;
    }

    @GetMapping("/story")
    @Operation(
            operationId = "getStory",
            summary = "All the pages that whoever asks knows, without what is inside, and what is going on now")
    @ApiResponse(responseCode = "200")
    StoryResponse story(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return StoryResponse.of(readStory.execute(new CampaignId(campaign), me.id()));
    }

    @PostMapping("/pages")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "addPage", summary = "Begin a page. The players do not know about it yet. Only the DM")
    void add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody AddPageRequest body) {
        addPage.execute(
                new CampaignId(campaign),
                me.id(),
                new PageId(body.id()),
                body.kind(),
                body.title(),
                Optional.ofNullable(body.parent()).map(PageId::new));
    }

    @GetMapping("/pages/{page}")
    @Operation(operationId = "getPage", summary = "A page with everything in it that whoever asks can read")
    @ApiResponse(responseCode = "200")
    PageResponse read(
            @AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID page) {
        var answer = readPage.execute(new CampaignId(campaign), new PageId(page), me.id());
        return new PageResponse(
                PageView.of(answer.page()),
                answer.mentionedIn().stream().map(PageId::value).toList());
    }

    @PutMapping("/pages/{page}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "editPage", summary = "Change its titles and everything else on its cover. Only the DM")
    void edit(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @Valid @RequestBody EditPageRequest body) {
        editPage.execute(new CampaignId(campaign), me.id(), new PageId(page), body.toCover(), body.version());
    }

    @DeleteMapping("/pages/{page}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deletePage",
            summary = "Delete a page for good. The pages that were in it stay, outside. Only the DM")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID page) {
        deletePage.execute(new CampaignId(campaign), me.id(), new PageId(page));
    }

    @PutMapping("/pages/{page}/place")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "movePage", summary = "Take a page to another place of the story. Only the DM")
    void move(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @RequestBody MovePageRequest body) {
        movePage.execute(
                new CampaignId(campaign),
                me.id(),
                new PageId(page),
                Optional.ofNullable(body.parent()).map(PageId::new),
                Optional.ofNullable(body.after()).map(PageId::new));
    }

    @PutMapping("/pages/{page}/readers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "showPage",
            summary = "Decide which players know that this page exists. What is inside stays closed. Only the DM")
    void show(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @Valid @RequestBody ReadersView body) {
        showPage.execute(new CampaignId(campaign), me.id(), new PageId(page), body.everybody(), body.some());
    }

    @PostMapping(path = "/pages/{page}/picture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "uploadPicture",
            summary = "Give a page its picture. The one that it had is deleted. Not for a person. Only the DM")
    void uploadPicture(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @RequestPart MultipartFile image,
            @Schema(description = "The same image, small enough for a list") @RequestPart MultipartFile small)
            throws IOException {
        attempts.count("pictures of " + me.id(), PICTURES_OF_ONE_ACCOUNT);
        changePicture.upload(new CampaignId(campaign), me.id(), new PageId(page), image.getBytes(), small.getBytes());
    }

    @PutMapping("/pages/{page}/face")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "chooseFace",
            summary =
                    "Give a person one of the images of the tokens, so that it is the same one on the map. Only the DM")
    void chooseFace(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @Valid @RequestBody FaceRequest body) {
        changePicture.chooseFace(new CampaignId(campaign), me.id(), new PageId(page), new ImageId(body.image()));
    }

    @DeleteMapping("/pages/{page}/picture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "removePicture", summary = "Leave a page without its picture. Only the DM")
    void removePicture(
            @AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID page) {
        changePicture.remove(new CampaignId(campaign), me.id(), new PageId(page));
    }

    record StoryResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether whoever is asking is the DM")
            boolean dm,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "The ones of the same kind that are in the same page come in their order")
            List<CoverView> covers,

            @Schema(requiredMode = RequiredMode.REQUIRED) StageView stage) {

        static StoryResponse of(SeenStory story) {
            return new StoryResponse(
                    story.dm(), story.covers().stream().map(CoverView::of).toList(), StageView.of(story.stage()));
        }
    }

    record PageResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) PageView page,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Where else whoever asks can read about it")
            List<UUID> mentionedIn) {}

    record AddPageRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            PageKind kind,

            @NotBlank @Size(max = 300) String title,

            @Schema(description = "The act of a chapter, the chapter of a scene, or the place where another one is")
            UUID parent) {}

    record EditPageRequest(
            @NotBlank @Size(max = 300) String title,

            @Schema(description = "How the players know it. Empty when it is by the same one") @NotNull @Size(max = 300)
            String playersTitle,

            @NotNull @Size(max = Cover.MAX_TAGS * 2) List<@NotBlank @Size(max = 100) String> tags,

            @Schema(enumAsRef = true, description = "A chapter, a scene, a session and a quest have one")
            PageStatus status,

            @Schema(description = "Only for a scene") UUID map,

            @Schema(enumAsRef = true, description = "A scene has one")
            Weather weather,

            @Schema(description = "Only for a session") LocalDate heldOn,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            FocusView focus,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Integer version) {

        Cover toCover() {
            return new Cover(
                    title,
                    playersTitle,
                    tags,
                    Optional.ofNullable(status),
                    Optional.ofNullable(map).map(MapId::new),
                    Optional.ofNullable(weather),
                    Optional.ofNullable(heldOn),
                    new Focus(focus.x(), focus.y()));
        }
    }

    record MovePageRequest(
            @Schema(description = "Without it, it is in none")
            UUID parent,

            @Schema(description = "The one that will be before it. Without it, it goes first")
            UUID after) {}

    record FaceRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID image) {}
}
