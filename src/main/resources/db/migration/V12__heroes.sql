-- Whoever has a sheet, and whoever goes with them, stay in the campaign also when nobody plays with them. The numbers of
-- the first ones come from their sheet.
alter table creature add column bond varchar(10) not null default 'NONE'
    check (bond in ('NONE', 'COMPANION', 'SHEET'));

-- What a player has chosen, and what they have spent. The numbers are not here: they are worked out each time.
create table hero (
    creature_id   uuid primary key references creature (id) on delete cascade,
    campaign_id   uuid not null references campaign (id) on delete cascade,
    build         jsonb not null,
    play          jsonb not null,
    -- The level that the DM lets them have.
    granted_level int not null check (granted_level between 1 and 20),
    version       int not null,
    created_at    timestamptz not null
);

create index hero_campaign_id on hero (campaign_id, created_at);

-- The level of the group. There is no row until the DM says something about it.
create table party (
    campaign_id uuid primary key references campaign (id) on delete cascade,
    level       int not null check (level between 1 and 20)
);

-- Who goes with a character: another creature, with the numbers of a monster.
create table companion (
    creature_id uuid primary key references creature (id) on delete cascade,
    hero_id     uuid not null references hero (creature_id) on delete cascade,
    entry_id    uuid not null references entry (id) on delete cascade,
    created_at  timestamptz not null
);

create index companion_hero_id on companion (hero_id);
create index companion_entry_id on companion (entry_id);

-- What the DM has asked several to roll, until they close it.
create table roll_request (
    id          uuid primary key,
    campaign_id uuid not null references campaign (id) on delete cascade,
    request     jsonb not null,
    asked_at    timestamptz not null
);

create index roll_request_campaign_id on roll_request (campaign_id, asked_at);
