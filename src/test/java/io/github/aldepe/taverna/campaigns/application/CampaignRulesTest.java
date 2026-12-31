package io.github.aldepe.taverna.campaigns.application;

import static io.github.aldepe.taverna.archive.NoTrash.NO_TRASH_FOR_CAMPAIGNS;
import static io.github.aldepe.taverna.campaigns.domain.CampaignProblem.CAMPAIGN_NOT_FOUND;
import static io.github.aldepe.taverna.campaigns.domain.CampaignProblem.DM_CANNOT_LEAVE;
import static io.github.aldepe.taverna.campaigns.domain.CampaignProblem.INVITATION_NOT_VALID;
import static io.github.aldepe.taverna.campaigns.domain.CampaignProblem.ONLY_THE_DM;
import static io.github.aldepe.taverna.campaigns.domain.CampaignProblem.PLAYER_NOT_FOUND;
import static io.github.aldepe.taverna.campaigns.domain.CampaignProblem.STILL_A_DM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.CampaignProblem;
import io.github.aldepe.taverna.campaigns.domain.Invitation;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.campaigns.domain.Role;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Who can do what, without a database. */
class CampaignRulesTest {

    private static final Instant NOW = Instant.parse("2026-12-29T18:00:00Z");
    private static final AccountId DM = AccountId.random();
    private static final AccountId PLAYER = AccountId.random();
    private static final AccountId STRANGER = AccountId.random();

    private final Campaigns campaigns = new Campaigns();
    private final Members members = new Members();
    private final Invitations invitations = new Invitations();
    private final Others others = new Others();
    private final AccountDirectory accounts = ids -> ids.stream()
            .collect(Collectors.toMap(id -> id, id -> id.equals(DM) ? "Nerea" : id.equals(PLAYER) ? "Jon" : "Oier"));
    private Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private CampaignId campaign;

    @BeforeEach
    void aCampaignWithAPlayer() {
        campaign = new CreateCampaign(campaigns, members, clock)
                .execute(DM, "La sombra del faro", "")
                .id();
        accept(invite(), PLAYER);
    }

    static Stream<Arguments> thingsOfTheDm() {
        return Stream.of(
                thing(
                        "edit",
                        (test, who) -> new EditCampaign(test.campaigns, test.members)
                                .execute(test.campaign, who, "Otra", "", 0)),
                thing(
                        "delete",
                        (test, who) -> new DeleteCampaign(
                                        test.campaigns, test.members, List.of(test.others), NO_TRASH_FOR_CAMPAIGNS)
                                .execute(test.campaign, who)),
                thing(
                        "invite",
                        (test, who) -> new InvitePlayers(test.invitations, test.members, test.clock)
                                .execute(test.campaign, who, 7, 5)),
                thing(
                        "cancel the invitation",
                        (test, who) ->
                                new CancelInvitation(test.invitations, test.members).execute(test.campaign, who)),
                thing(
                        "remove a player",
                        (test, who) -> new RemovePlayer(test.members, List.of(test.others))
                                .execute(test.campaign, who, PLAYER)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("thingsOfTheDm")
    void onlyTheDmCan(String name, Action action) {
        refused(() -> action.execute(this, STRANGER), CAMPAIGN_NOT_FOUND);
        refused(() -> action.execute(this, PLAYER), ONLY_THE_DM);
        action.execute(this, DM);
    }

    @Test
    void aStrangerDoesNotEvenLearnThatItExists() {
        refused(() -> read(STRANGER), CAMPAIGN_NOT_FOUND);
        refused(() -> new LeaveCampaign(members, List.of(others)).execute(campaign, STRANGER), CAMPAIGN_NOT_FOUND);
        assertThat(list(STRANGER)).isEmpty();
    }

    @Test
    void theMembersSeeEachOtherButOnlyTheDmSeesTheInvitation() {
        assertThat(read(PLAYER).members())
                .extracting(CampaignDetails.Member::name)
                .containsExactly("Nerea", "Jon");
        assertThat(read(PLAYER).role()).isEqualTo(Role.PLAYER);
        assertThat(read(PLAYER).invitation()).isEmpty();
        assertThat(read(DM).invitation()).isPresent();
    }

    @Test
    void theRoleBelongsToEachCampaign() {
        var other = new CreateCampaign(campaigns, members, Clock.offset(clock, Duration.ofDays(1)))
                .execute(PLAYER, "Mil y una deudas", "")
                .id();

        assertThat(list(PLAYER))
                .extracting(summary -> summary.campaign().id(), CampaignSummary::role, CampaignSummary::dm)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(other, Role.DM, "Jon"),
                        org.assertj.core.groups.Tuple.tuple(campaign, Role.PLAYER, "Nerea"));
        assertThat(list(DM)).extracting(CampaignSummary::players).containsExactly(1);
    }

    @Test
    void aPlayerCanLeaveButTheDmCannot() {
        new LeaveCampaign(members, List.of(others)).execute(campaign, PLAYER);

        refused(() -> read(PLAYER), CAMPAIGN_NOT_FOUND);
        refused(() -> new LeaveCampaign(members, List.of(others)).execute(campaign, DM), DM_CANNOT_LEAVE);
    }

    @Test
    void onlyPlayersCanBeRemoved() {
        var removePlayer = new RemovePlayer(members, List.of(others));

        refused(() -> removePlayer.execute(campaign, DM, STRANGER), PLAYER_NOT_FOUND);
        refused(() -> removePlayer.execute(campaign, DM, DM), PLAYER_NOT_FOUND);
    }

    @Test
    void anInvitationIsForSoManyPeople() {
        var invitation = invite(1);
        accept(invitation, STRANGER);

        refused(() -> accept(invitation, AccountId.random()), INVITATION_NOT_VALID);
        assertThat(new InvitationWorks(invitations, clock).works(invitation)).isFalse();
    }

    @Test
    void whoIsAlreadyInDoesNotSpendAUseNorChangesRole() {
        var invitation = invite(1);

        assertThat(accept(invitation, PLAYER)).isEqualTo(campaign);
        assertThat(accept(invitation, DM)).isEqualTo(campaign);

        assertThat(read(DM).role()).isEqualTo(Role.DM);
        assertThat(new InvitationWorks(invitations, clock).works(invitation)).isTrue();
    }

    @Test
    void anInvitationStopsWorkingWhenItExpires() {
        var invitation = invite();
        clock = Clock.offset(clock, Duration.ofDays(7));

        refused(() -> accept(invitation, STRANGER), INVITATION_NOT_VALID);
        refused(() -> preview(invitation, Optional.empty()), INVITATION_NOT_VALID);
        // Whoever joined with it can still use it to come back.
        assertThat(preview(invitation, Optional.of(PLAYER)).alreadyIn()).contains(campaign);
    }

    @Test
    void anInvitationStopsWorkingWhenThereIsANewOneOrItIsCancelled() {
        var first = invite();
        var second = invite();
        refused(() -> accept(first, STRANGER), INVITATION_NOT_VALID);

        new CancelInvitation(invitations, members).execute(campaign, DM);
        refused(() -> accept(second, STRANGER), INVITATION_NOT_VALID);
    }

    @Test
    void anInvitationSaysWhichCampaignItIsForAndWhoInvites() {
        assertThat(preview(invite(), Optional.of(STRANGER)))
                .isEqualTo(new ReadInvitation.Offer("La sombra del faro", "Nerea", Optional.empty()));
    }

    @Test
    void anAccountCanGoWhenItIsNotTheDmOfAnything() {
        var leave = new LeaveEveryCampaign(members, List.of(others));

        refused(() -> leave.beforeDeleting(DM), STILL_A_DM);
        leave.beforeDeleting(PLAYER);

        assertThat(read(DM).members())
                .extracting(CampaignDetails.Member::account)
                .containsExactly(DM);
    }

    @Test
    void theOtherModulesHearWhoComesAndWhoGoes() {
        accept(invite(), PLAYER);
        new LeaveCampaign(members, List.of(others)).execute(campaign, PLAYER);
        accept(invite(), PLAYER);
        new RemovePlayer(members, List.of(others)).execute(campaign, DM, PLAYER);
        accept(invite(), PLAYER);
        new LeaveEveryCampaign(members, List.of(others)).beforeDeleting(PLAYER);
        new DeleteCampaign(campaigns, members, List.of(others), NO_TRASH_FOR_CAMPAIGNS).execute(campaign, DM);

        // Whoever was already in does not join again.
        assertThat(others.heard).containsExactly("joined", "left", "joined", "left", "joined", "left", "deleted");
    }

    @Test
    void theOtherModulesCanAskWhoIsIn() {
        var seats = new ReadSeats(members);

        assertThat(seats.in(campaign)).containsExactly(new Seat(DM, true), new Seat(PLAYER, false));
        assertThat(seats.asMember(campaign, PLAYER).dm()).isFalse();
        refused(() -> seats.asDm(campaign, PLAYER), ONLY_THE_DM);
        refused(() -> seats.asMember(campaign, STRANGER), CAMPAIGN_NOT_FOUND);
    }

    private String invite() {
        return invite(5);
    }

    private String invite(int people) {
        return new InvitePlayers(invitations, members, clock)
                .execute(campaign, DM, 7, people)
                .secret();
    }

    private CampaignId accept(String invitation, AccountId who) {
        return new AcceptInvitation(invitations, members, List.of(others), clock).execute(invitation, who);
    }

    private ReadInvitation.Offer preview(String invitation, Optional<AccountId> who) {
        return new ReadInvitation(invitations, campaigns, members, accounts, clock).execute(invitation, who);
    }

    private CampaignDetails read(AccountId who) {
        return new ReadCampaign(campaigns, members, invitations, accounts).execute(campaign, who);
    }

    private List<CampaignSummary> list(AccountId who) {
        return new ListCampaigns(campaigns, members, accounts).execute(who);
    }

    private static void refused(ThrowingCallable action, CampaignProblem reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }

    interface Action {

        void execute(CampaignRulesTest test, AccountId who);
    }

    private static Arguments thing(String name, Action action) {
        return Arguments.of(name, action);
    }

    private static final class Others implements CampaignChanges {

        private final List<String> heard = new ArrayList<>();

        @Override
        public void joined(CampaignId campaign, AccountId account) {
            heard.add("joined");
        }

        @Override
        public void left(CampaignId campaign, AccountId account) {
            heard.add("left");
        }

        @Override
        public void deleted(CampaignId campaign) {
            heard.add("deleted");
        }
    }

    private static final class Campaigns implements CampaignRepositoryPort {

        private final Map<CampaignId, Campaign> saved = new HashMap<>();

        @Override
        public Optional<Campaign> find(CampaignId id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<Campaign> find(Collection<CampaignId> ids) {
            return ids.stream().map(saved::get).toList();
        }

        @Override
        public void add(Campaign campaign) {
            saved.put(campaign.id(), campaign);
        }

        @Override
        public Campaign save(Campaign campaign) {
            saved.put(campaign.id(), campaign);
            return campaign;
        }

        @Override
        public void delete(CampaignId id) {
            saved.remove(id);
        }
    }

    private static final class Members implements MembershipRepositoryPort {

        private final List<Membership> saved = new ArrayList<>();

        @Override
        public Optional<Membership> find(CampaignId campaign, AccountId account) {
            return saved.stream()
                    .filter(member -> member.campaign().equals(campaign)
                            && member.account().equals(account))
                    .findFirst();
        }

        @Override
        public List<Membership> of(AccountId account) {
            return saved.stream()
                    .filter(member -> member.account().equals(account))
                    .toList();
        }

        @Override
        public List<Membership> in(Collection<CampaignId> campaigns) {
            return saved.stream()
                    .filter(member -> campaigns.contains(member.campaign()))
                    .toList();
        }

        @Override
        public void add(Membership membership) {
            saved.add(membership);
        }

        @Override
        public void remove(Membership membership) {
            saved.remove(membership);
        }
    }

    private static final class Invitations implements InvitationRepositoryPort {

        private final Map<CampaignId, Invitation> saved = new HashMap<>();

        @Override
        public Optional<Invitation> of(CampaignId campaign) {
            return Optional.ofNullable(saved.get(campaign));
        }

        @Override
        public Optional<Invitation> find(String secret) {
            return saved.values().stream()
                    .filter(invitation -> invitation.secret().equals(secret))
                    .findFirst();
        }

        @Override
        public Optional<Invitation> findAndHold(String secret) {
            return find(secret);
        }

        @Override
        public void put(Invitation invitation) {
            saved.put(invitation.campaign(), invitation);
        }

        @Override
        public void delete(CampaignId campaign) {
            saved.remove(campaign);
        }
    }
}
