-- What covers a map. The areas are bits, one for each cell of its mesh, row after row. The size of the image is here
-- too, because it says how many cells there are in a row, and reading a token should not need its map.
create table fog (
    map_id   uuid primary key references battle_map (id) on delete cascade,
    width    int not null check (width > 0),
    height   int not null check (height > 0),
    -- By hand, for everybody.
    opened   bytea not null,
    -- Whether the characters open it as they go. The next three only count then.
    eyes     boolean not null,
    dark     boolean not null,
    in_sight bytea not null,
    known    bytea not null
);

-- By hand, only for one of the players.
create table fog_aside (
    map_id     uuid not null references fog (map_id) on delete cascade,
    account_id uuid not null references account (id) on delete cascade,
    opened     bytea not null,
    primary key (map_id, account_id)
);

create index fog_aside_account_id on fog_aside (account_id);

create table wall (
    id     uuid primary key,
    map_id uuid not null references battle_map (id) on delete cascade,
    from_x double precision not null,
    from_y double precision not null,
    to_x   double precision not null,
    to_y   double precision not null,
    kind   varchar(10) not null check (kind in ('WALL', 'DOOR')),
    open   boolean not null,
    check (kind = 'DOOR' or not open)
);

create index wall_map_id on wall (map_id);

-- How many metres it sees in the dark by itself, and what it carries to see more.
alter table creature
    add column darkvision double precision not null default 0 check (darkvision between 0 and 300),
    add column light      varchar(10) check (light in ('CANDLE', 'TORCH', 'LAMP', 'LANTERN'));

-- The fog does not cover what a player has drawn, because they cannot give anything away.
alter table drawing add column by_player boolean not null default false;
update drawing set by_player = true
where exists (select 1
              from battle_map
                       join campaign_member on campaign_member.campaign_id = battle_map.campaign_id
              where battle_map.id = drawing.map_id
                and campaign_member.account_id = drawing.author_id
                and campaign_member.role = 'PLAYER');

-- Whether its pieces are next to it.
alter table image add column cut boolean not null default false;
