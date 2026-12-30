package io.github.aldepe.taverna.tabletop;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.TokenId;
import java.util.List;
import java.util.Optional;

/**
 * For the module of the sheets. Each character has a figure here, which is the same creature that goes around the maps: it
 * has their points and their states, and the numbers that the table needs from the sheet. Whoever asks for a change has
 * already been looked at.
 */
public interface Figures {

    record Points(int most, int current, int temporary) {}

    /** How somebody looks. The size is how many squares it takes up on each side. */
    record Appearance(String name, Optional<ImageId> image, Optional<Emblem> emblem, double size) {}

    /** The numbers that come out of a sheet. */
    record Numbers(int hitPoints, int armorClass, int initiative, String speed) {}

    /** Without points when nobody counts them. The exhaustion is a level, or 0. */
    record Figure(
            CreatureId id,
            Appearance look,
            Optional<AccountId> owner,
            Optional<Points> points,
            int exhaustion,
            boolean hasSheet) {}

    /** Somebody to attack. The players only know the name of whoever they can see. */
    record Target(TokenId token, CreatureId creature, String name, Optional<Integer> armorClass) {}

    /** Whatever else changes in this campaign waits until this is over. */
    void hold(CampaignId campaign);

    /** The ones that somebody plays with, and the ones that have a sheet. */
    List<Figure> in(CampaignId campaign);

    Optional<Figure> find(CampaignId campaign, CreatureId id);

    /** With its sheet, it stays in the campaign also when nobody plays with it. If it was not there, it comes. */
    void write(
            CampaignId campaign,
            AccountId who,
            CreatureId id,
            Appearance look,
            Optional<AccountId> owner,
            Numbers numbers);

    /** All the points back, and one level less of exhaustion. */
    void restore(CampaignId campaign, AccountId who, CreatureId id);

    /** Points that come back, or that are lost before the others. The most that there can be is the one of the figure. */
    void heal(CampaignId campaign, AccountId who, CreatureId id, int points);

    void protect(CampaignId campaign, AccountId who, CreatureId id, int points);

    /** If they are fighting on the map that is on the table and they do not have an initiative yet, this is the one. */
    void beginAt(CampaignId campaign, AccountId who, CreatureId id, int initiative);

    /** With its tokens on every map. */
    void remove(CampaignId campaign, AccountId who, CreatureId id);

    /** Refuses when this person does not see any such token on the map that is on the table. */
    Target target(CampaignId campaign, AccountId who, TokenId token);
}
