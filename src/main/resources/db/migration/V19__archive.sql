-- What somebody has deleted, for some time. The rows are here as they were, and nobody else in the database knows it:
-- for the rest of Taverna, what is here does not exist.
create table trash (
    id          uuid primary key,
    kind        varchar(12) not null
        check (kind in ('CAMPAIGN', 'PAGE', 'PIECE', 'NOTE', 'TIE', 'MAP', 'WORLD_MAP', 'CHARACTER', 'ENTRY', 'IMAGE')),
    name        varchar(200) not null,
    -- Where it was. A campaign, or something that somebody has in all of theirs, was not in any.
    campaign_id uuid references campaign (id) on delete cascade,
    -- Who can bring it back when it was not in a campaign.
    owner_id    uuid references account (id) on delete cascade,
    deleted_by  uuid references account (id) on delete set null,
    deleted_at  timestamptz not null,
    -- A JSON of what there was in each table, compressed because it can be a whole campaign.
    rows        bytea not null,
    links       jsonb not null,
    check ((campaign_id is null) = (owner_id is not null))
);

create index trash_campaign_id on trash (campaign_id, deleted_at);
create index trash_owner_id on trash (owner_id, deleted_at);
create index trash_deleted_by on trash (deleted_by);

-- With this Taverna recognises the files that it has written, and that nobody has changed them since.
create table archive_seal (
    only_one boolean primary key default true check (only_one),
    secret   bytea not null
);
