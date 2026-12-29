alter table image drop constraint image_kind_check;
alter table image add constraint image_kind_check check (kind in ('MAP', 'TOKEN', 'PICTURE'));

-- To look for words in Spanish: first without their accents, and then without their endings.
create extension if not exists unaccent;
create text search configuration story (copy = spanish);
alter text search configuration story alter mapping for hword, hword_part, word with unaccent, spanish_stem;

-- Everything in the story of a campaign is a page: a chapter, somebody, a letter...
create table page (
    id            uuid primary key,
    campaign_id   uuid not null references campaign (id) on delete cascade,
    kind          varchar(10) not null
        check (kind in ('ACT', 'CHAPTER', 'SCENE', 'SESSION', 'PERSON', 'PLACE', 'FACTION', 'QUEST', 'ITEM', 'DOCUMENT',
                        'LORE')),
    title         varchar(120) not null,
    -- Empty when the players know it by the same one.
    players_title varchar(120) not null,
    -- One in each line.
    tags          varchar(400) not null,
    status        varchar(10) check (status in ('DRAFT', 'READY', 'DONE', 'OPEN', 'FAILED')),
    map_id        uuid references battle_map (id) on delete set null,
    weather       varchar(10) check (weather in ('DUST', 'RAIN', 'SNOW', 'EMBERS', 'NOTHING')),
    held_on       date,
    picture_id    uuid references image (id) on delete set null,
    focus_x       int not null check (focus_x between 0 and 100),
    focus_y       int not null check (focus_y between 0 and 100),
    parent_id     uuid references page (id) on delete set null,
    -- Among the ones of its kind that are inside the same page.
    place         int not null,
    shown_to_all  boolean not null,
    shown_at      timestamptz,
    version       int not null,
    words         tsvector not null generated always as (
        setweight(to_tsvector('story', title), 'A') || setweight(to_tsvector('story', players_title), 'A')
        || setweight(to_tsvector('story', tags), 'B')) stored,
    -- Only what a player could read. A search must not say how somebody is really called.
    players_words tsvector not null generated always as (
        setweight(to_tsvector('story', coalesce(nullif(players_title, ''), title)), 'A')) stored
);

create index page_campaign_id on page (campaign_id, kind, place);
create index page_parent_id on page (parent_id);
create index page_map_id on page (map_id);
create index page_picture_id on page (picture_id);

-- When it has not been shown to everybody, but to some.
create table page_reader (
    page_id    uuid not null references page (id) on delete cascade,
    account_id uuid not null references account (id) on delete cascade,
    primary key (page_id, account_id)
);

create index page_reader_account_id on page_reader (account_id);

create table piece (
    id            uuid primary key,
    page_id       uuid not null references page (id) on delete cascade,
    place         int not null,
    kind          varchar(10) not null check (kind in ('TEXT', 'NOTE', 'SECRET', 'PICTURE', 'LINK', 'GOAL', 'TASK')),
    title         varchar(200) not null,
    -- When it comes. Only for the DM.
    cue           varchar(200) not null,
    content       varchar(8000) not null,
    -- The same without the marks, to look for words in it.
    plain         varchar(8000) not null,
    -- Without the page or the picture that they are about, there is nothing left of these ones.
    link_id       uuid references page (id) on delete cascade,
    picture_id    uuid references image (id) on delete cascade,
    done          boolean not null,
    shown_to_all  boolean not null,
    shown_at      timestamptz,
    version       int not null,
    words         tsvector not null generated always as (
        setweight(to_tsvector('story', title), 'B') || to_tsvector('story', cue) || to_tsvector('story', plain)) stored,
    players_words tsvector not null generated always as (
        setweight(to_tsvector('story', title), 'B') || to_tsvector('story', plain)) stored,
    check ((kind = 'LINK') = (link_id is not null)),
    check ((kind = 'PICTURE') = (picture_id is not null)),
    -- The domain already says it, and this is the last thing that should ever fail.
    check (not (shown_to_all and kind in ('NOTE', 'TASK')))
);

create index piece_page_id on piece (page_id, place);
create index piece_link_id on piece (link_id);
create index piece_picture_id on piece (picture_id);

create table piece_reader (
    piece_id   uuid not null references piece (id) on delete cascade,
    account_id uuid not null references account (id) on delete cascade,
    primary key (piece_id, account_id)
);

create index piece_reader_account_id on piece_reader (account_id);

create table session_guest (
    page_id    uuid not null references page (id) on delete cascade,
    account_id uuid not null references account (id) on delete cascade,
    primary key (page_id, account_id)
);

create index session_guest_account_id on session_guest (account_id);

-- What is going on now in each campaign. There is no row until the first change.
create table stage (
    campaign_id uuid primary key references campaign (id) on delete cascade,
    scene_id    uuid references page (id) on delete set null,
    session_id  uuid references page (id) on delete set null
);

create index stage_scene_id on stage (scene_id);
create index stage_session_id on stage (session_id);

create table note (
    id          uuid primary key,
    campaign_id uuid not null references campaign (id) on delete cascade,
    author_id   uuid not null references account (id) on delete cascade,
    page_id     uuid references page (id) on delete set null,
    title       varchar(120) not null,
    content     varchar(8000) not null,
    plain       varchar(8000) not null,
    shared      boolean not null,
    changed_by  uuid references account (id) on delete set null,
    changed_at  timestamptz not null,
    version     int not null,
    words       tsvector not null generated always as (
        setweight(to_tsvector('story', title), 'A') || to_tsvector('story', plain)) stored
);

create index note_campaign_id on note (campaign_id, changed_at);
create index note_author_id on note (author_id);
create index note_page_id on note (page_id);
create index note_changed_by on note (changed_by);
