-- What does not depend on the map moves from the token to its creature.
create table creature (
    id               uuid primary key,
    campaign_id      uuid not null references campaign (id) on delete cascade,
    name             varchar(40) not null,
    image_id         uuid references image (id) on delete set null,
    size             double precision not null check (size > 0),
    -- With an owner it is a character, and it stays when it is not on any map.
    owner_id         uuid references account (id) on delete set null,
    max_health       int check (max_health > 0),
    health           int check (health between 0 and max_health),
    temporary_health int check (temporary_health >= 0),
    armor_class      int,
    initiative_bonus int not null,
    speed            varchar(60) not null,
    notes            varchar(4000) not null,
    -- Only when it is not shown as the table says.
    health_shown     varchar(10) check (health_shown in ('NOTHING', 'WORD', 'BAR', 'NUMBERS')),
    version          int not null,
    check (num_nulls(max_health, health, temporary_health) in (0, 3))
);

create index creature_campaign_id on creature (campaign_id);
create index creature_image_id on creature (image_id);
create index creature_owner_id on creature (owner_id);

create table creature_state (
    creature_id uuid not null references creature (id) on delete cascade,
    place       int not null,
    condition   varchar(20) not null,
    level       int not null,
    -- It ends with the turn of the creature in this round.
    last_round  int,
    primary key (creature_id, place)
);

insert into creature (id, campaign_id, name, image_id, size, owner_id, initiative_bonus, speed, notes, version)
select token.id, battle_map.campaign_id, token.name, token.image_id, token.size, token.owner_id, 0, '', '', 0
from token join battle_map on battle_map.id = token.map_id;

alter table token add column creature_id uuid references creature (id) on delete cascade;
update token set creature_id = id;

alter table token
    alter column creature_id set not null,
    drop column name,
    drop column image_id,
    drop column size,
    drop column owner_id;

-- A creature is in one place of each map.
create unique index token_map_id_creature_id on token (map_id, creature_id);
create index token_creature_id on token (creature_id);
drop index token_map_id;

create table combat (
    map_id uuid primary key references battle_map (id) on delete cascade
);

-- In the order in which they play.
create table fighter (
    map_id     uuid not null references combat (map_id) on delete cascade,
    place      int not null,
    token_id   uuid not null references token (id) on delete cascade,
    initiative int,
    primary key (map_id, place)
);

create index fighter_token_id on fighter (token_id);

-- The one of now is the last one. Before it are only the ones that the players could not see, and the one before those.
create table combat_turn (
    map_id   uuid not null references combat (map_id) on delete cascade,
    place    int not null,
    -- It can have gone.
    token_id uuid not null,
    round    int not null,
    secret   boolean not null,
    primary key (map_id, place)
);

-- Each blow and each cure. They stay when the creature has gone, and that is why they have its name.
create table blow (
    id               uuid primary key,
    campaign_id      uuid not null references campaign (id) on delete cascade,
    creature_id      uuid not null,
    creature_name    varchar(40) not null,
    kind             varchar(10) not null check (kind in ('HURT', 'HEAL', 'TEMPORARY')),
    -- What was asked for, and what it really did.
    amount           int not null,
    health           int not null,
    temporary_health int not null,
    account_id       uuid references account (id) on delete set null,
    struck_at        timestamptz not null,
    undone           boolean not null
);

create index blow_campaign_id on blow (campaign_id, struck_at);
create index blow_account_id on blow (account_id);

alter table game_table
    add column enemies_health varchar(10) not null default 'WORD'
        check (enemies_health in ('NOTHING', 'WORD', 'BAR', 'NUMBERS')),
    add column companions_health varchar(10) not null default 'WORD'
        check (companions_health in ('NOTHING', 'WORD', 'BAR', 'NUMBERS'));

-- Five feet are a metre and a half.
alter table battle_map add column grid_metres double precision check (grid_metres > 0);
update battle_map set grid_metres = grid_feet * 3 / 10.0;
alter table battle_map alter column grid_metres set not null, drop column grid_feet;
