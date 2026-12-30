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
    what           varchar(20) not null check (what in ('FEATURE', 'SPELL', 'LEGENDARY_ACTIONS', 'REACTION')),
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
