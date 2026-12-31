package io.github.aldepe.taverna.archive.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * What a file says about the campaign that is in it.
 *
 * @param taverna the version that wrote it, for people
 * @param schema the last migration of its database, to know what the rows are like
 * @param people everybody who was in it, the DM first
 * @param genuine whether this same Taverna wrote it, and nobody has touched it since. Only then it can say who is in it
 */
public record SavedCampaign(
        CampaignId campaign,
        String name,
        String taverna,
        int schema,
        Instant savedAt,
        List<Person> people,
        Contents contents,
        boolean genuine) {

    public static final String EXTENSION = ".taverna";

    private static final int LONGEST_NAME = 80;
    private static final Pattern NOT_FOR_A_FILE = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}\\p{Cf}\\s.]+");

    public record Person(AccountId account, String name, boolean dm) {}

    /** How much there is of each thing, so that somebody can tell which campaign it is. */
    public record Contents(int pages, int maps, int images, int characters, int ties, int notes) {}

    public SavedCampaign {
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(savedAt, "savedAt");
        Objects.requireNonNull(contents, "contents");
        people = List.copyOf(people);
    }

    public Person dm() {
        return people.stream().filter(Person::dm).findFirst().orElseThrow();
    }

    /** What the file is called for people. No system takes all the characters that somebody can put in a name. */
    public String fileName() {
        var clean = NOT_FOR_A_FILE.matcher(name).replaceAll(" ").strip();
        var day = LocalDate.ofInstant(savedAt, ZoneId.systemDefault());
        return (clean.substring(0, Math.min(LONGEST_NAME, clean.length())).strip() + " " + day).strip() + EXTENSION;
    }
}
