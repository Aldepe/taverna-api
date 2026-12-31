-- What two things of a campaign have to do with each other. Each end is a page, or the character of somebody.
create table tie (
    id               uuid primary key,
    campaign_id      uuid not null references campaign (id) on delete cascade,
    from_page_id     uuid references page (id) on delete cascade,
    from_creature_id uuid references creature (id) on delete cascade,
    to_page_id       uuid references page (id) on delete cascade,
    to_creature_id   uuid references creature (id) on delete cascade,
    kind             varchar(10) not null
        check (kind in ('FAMILY', 'COMMAND', 'DEBT', 'FRIENDSHIP', 'ENMITY', 'WHERE', 'STORY')),
    words            varchar(60) not null,
    -- Empty when it reads the same from both sides.
    back             varchar(60) not null,
    author_id        uuid references account (id) on delete set null,
    shown_to_all     boolean not null,
    shown_at         timestamptz,
    written_at       timestamptz not null,
    version          int not null,
    check (num_nonnulls(from_page_id, from_creature_id) = 1),
    check (num_nonnulls(to_page_id, to_creature_id) = 1)
);

create index tie_campaign_id on tie (campaign_id, written_at);
create index tie_from_page_id on tie (from_page_id);
create index tie_from_creature_id on tie (from_creature_id);
create index tie_to_page_id on tie (to_page_id);
create index tie_to_creature_id on tie (to_creature_id);
create index tie_author_id on tie (author_id);

-- When it has not been shown to everybody, but to some.
create table tie_reader (
    tie_id     uuid not null references tie (id) on delete cascade,
    account_id uuid not null references account (id) on delete cascade,
    primary key (tie_id, account_id)
);

create index tie_reader_account_id on tie_reader (account_id);
