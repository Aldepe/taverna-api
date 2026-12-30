-- What everybody rolls. It is written once, and later only how much of the damage got to somebody.
create table roll (
    id           uuid primary key,
    campaign_id  uuid not null references campaign (id) on delete cascade,
    -- The session that was being played.
    evening_id   uuid references page (id) on delete set null,
    account_id   uuid not null references account (id) on delete cascade,
    creature_id  uuid references creature (id) on delete set null,
    -- As it was then.
    name         varchar(40) not null,
    kind         varchar(12) not null
        check (kind in ('FREE', 'ABILITY', 'SKILL', 'SAVE', 'INITIATIVE', 'DEATH', 'ATTACK', 'DAMAGE', 'HEALING',
                        'TEMPORARY', 'HIT_DIE', 'EFFECT')),
    key          varchar(40) not null,
    label        varchar(120) not null,
    -- The dice, one by one.
    pieces       jsonb not null,
    total        int not null,
    "natural"    int check ("natural" between 1 and 20),
    edge         varchar(12) not null check (edge in ('NONE', 'ADVANTAGE', 'DISADVANTAGE')),
    secrecy      varchar(10) not null check (secrecy in ('EVERYBODY', 'ONLY_DM', 'BLIND')),
    by_hand      boolean not null,
    enamel       varchar(10) not null,
    -- Who it was against. The token can have gone away, and the name stays.
    aim_token_id uuid,
    aim_name     varchar(40),
    outcome      varchar(10) check (outcome in ('CRITICAL', 'HIT', 'MISS', 'FUMBLE')),
    portion      varchar(10) check (portion in ('ALL', 'HALF', 'NOTHING')),
    -- What has to be rolled to resist it.
    save         varchar(12),
    difficulty   int,
    half         boolean,
    request_id   uuid,
    rolled_at    timestamptz not null,
    check ((aim_token_id is null) = (aim_name is null)),
    check ((save is null) = (difficulty is null) and (save is null) = (half is null))
);

create index roll_campaign_id on roll (campaign_id, rolled_at desc);
create index roll_evening_id on roll (evening_id);
create index roll_account_id on roll (account_id);
create index roll_creature_id on roll (creature_id);
create index roll_request_id on roll (request_id);

-- The dice of each person. There is no row until they choose.
create table dice_set (
    account_id uuid primary key references account (id) on delete cascade,
    enamel     varchar(10) not null
);
