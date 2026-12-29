package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.Role;

/** A campaign in the list of somebody, with the role that they have in it. */
public record CampaignSummary(Campaign campaign, Role role, String dm, int players) {}
