-- A medal without an image has a drawing.
alter table creature add column drawing varchar(40);
alter table creature add column enamel varchar(10);
alter table creature add constraint creature_emblem check ((drawing is null) = (enamel is null));
-- Which monster of the catalogue it is. It can have been deleted, and the creature goes on without its sheet.
alter table creature add column monster_id uuid;
alter table creature alter column speed type varchar(120);

-- What it can only do a few times. Each one is known by its place.
create table creature_power (
    creature_id    uuid not null references creature (id) on delete cascade,
    place          int not null,
    kind           varchar(20) not null check (kind in ('FEATURE', 'SPELL', 'LEGENDARY_ACTIONS', 'REACTION')),
    name           varchar(120) not null,
    comeback       varchar(10) not null check (comeback in ('TURN', 'RECHARGE', 'REST', 'DAY')),
    times          int not null check (times > 0),
    recharges_from int,
    used           int not null check (used between 0 and times),
    -- The last die for it.
    rolled         int,
    primary key (creature_id, place)
);

-- A page can be an encounter, or a monster that the players have seen.
alter table page drop constraint page_kind_check;
alter table page add constraint page_kind_check
    check (kind in ('ACT', 'CHAPTER', 'SCENE', 'SESSION', 'PERSON', 'PLACE', 'FACTION', 'QUEST', 'ITEM', 'DOCUMENT',
                    'LORE', 'ENCOUNTER', 'CREATURE'));
-- The domain already says it, and this is the last thing that should ever fail.
alter table page add constraint page_encounter_is_secret check (not (shown_to_all and kind = 'ENCOUNTER'));
-- What it is about, when it is something of the catalogue. In somebody, it is how they fight.
alter table page add column entry_id uuid references entry (id) on delete set null;
alter table page add column drawing varchar(40);
alter table page add column enamel varchar(10);
alter table page add constraint page_emblem check ((drawing is null) = (enamel is null));

create index page_entry_id on page (entry_id);

-- Who is in an encounter. There is no row until somebody changes something in its page.
create table encounter (
    page_id     uuid primary key references page (id) on delete cascade,
    campaign_id uuid not null references campaign (id) on delete cascade,
    characters  int not null check (characters > 0),
    level       int not null check (level > 0),
    in_lair     boolean not null,
    -- Where the enemies have their spots.
    map_id      uuid references battle_map (id) on delete set null,
    -- When it went to the table for the last time.
    begun_at    timestamptz,
    changed_at  timestamptz not null
);

create index encounter_campaign_id on encounter (campaign_id, changed_at);
create index encounter_map_id on encounter (map_id);

create table enemy (
    id           uuid primary key,
    encounter_id uuid not null references encounter (page_id) on delete cascade,
    place        int not null,
    -- If the DM deletes their own monster, it also leaves the encounters.
    monster_id   uuid not null references entry (id) on delete cascade,
    person_id    uuid references page (id) on delete set null,
    name         varchar(36) not null,
    count        int not null check (count > 0),
    -- Only when they are not the ones of the monster.
    hit_points   int check (hit_points > 0),
    armor_class  int check (armor_class >= 0)
);

create index enemy_encounter_id on enemy (encounter_id, place);
create index enemy_monster_id on enemy (monster_id);
create index enemy_person_id on enemy (person_id);

create table enemy_spot (
    enemy_id uuid not null references enemy (id) on delete cascade,
    place    int not null,
    x        double precision not null,
    y        double precision not null,
    primary key (enemy_id, place)
);
