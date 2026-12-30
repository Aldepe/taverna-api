-- An image can also belong to somebody, for the monsters that they have in all their campaigns.
alter table image alter column campaign_id drop not null;
alter table image add column account_id uuid references account (id) on delete cascade;
alter table image add column copy_of uuid references image (id) on delete set null;
alter table image add constraint image_of_one check ((campaign_id is null) = (account_id is not null));
create index image_account_id on image (account_id);
create index image_copy_of on image (copy_of);

-- For the names: without accents, and with their endings. "Bola" and "bolsa" have nothing to do with each other.
create text search configuration plain (copy = simple);
alter text search configuration plain alter mapping for hword, hword_part, word with unaccent, simple;

-- Everything that is in the catalogue: what has been published, and the monsters that somebody has written.
create table entry (
    id            uuid primary key,
    kind          varchar(10) not null check (kind in ('MONSTER', 'SPELL', 'EQUIPMENT', 'MAGIC_ITEM', 'RULE')),
    name          varchar(120) not null,
    english       varchar(120) not null,
    sheet         jsonb not null,
    -- What people look for. All of it is inside the sheet too.
    category      varchar(20) not null,
    level         numeric(5, 3),
    sizes         varchar(10)[] not null,
    rarity        varchar(10),
    classes       varchar(10)[] not null,
    other_words   text not null,
    -- Where it comes from, when it has been published.
    source        varchar(10) check (source in ('SRD', 'PUBLIC_API')),
    original_id   varchar(120),
    -- The ids of the public API that it stands for.
    covers        varchar(120)[],
    ruleset       varchar(10),
    edition       varchar(20),
    language      varchar(10) check (language in ('SPANISH', 'ENGLISH')),
    licence       varchar(20),
    page          int,
    synced_at     timestamptz,
    -- Whose it is, when somebody has written it.
    owner_id      uuid references account (id) on delete cascade,
    based_on_id   uuid references entry (id) on delete set null,
    face_id       uuid references image (id) on delete set null,
    version       int not null,
    name_words    tsvector not null generated always as (to_tsvector('plain', name || ' ' || english)) stored,
    words         tsvector not null generated always as (
        setweight(to_tsvector('story', name), 'A') || setweight(to_tsvector('story', other_words), 'C')) stored,
    unique (source, kind, original_id),
    check ((source is null) = (owner_id is not null)),
    check (source is null or (original_id is not null and covers is not null and ruleset is not null
                              and edition is not null and language is not null and licence is not null
                              and synced_at is not null))
);

create index entry_kind on entry (kind, category);
create index entry_owner_id on entry (owner_id);
create index entry_based_on_id on entry (based_on_id);
create index entry_face_id on entry (face_id);

-- When each source was asked for the last time, and how it went.
create table catalogue_source (
    source       varchar(10) primary key check (source in ('SRD', 'PUBLIC_API')),
    -- Changes when its contents do. Empty until it has worked once.
    edition      varchar(80) not null,
    state        varchar(10) not null check (state in ('RUNNING', 'DONE', 'FAILED')),
    began_at     timestamptz not null,
    ended_at     timestamptz,
    succeeded_at timestamptz,
    -- How many entries arrived the last time that it worked.
    added        int not null,
    problem      varchar(20) check (problem in ('UNREACHABLE', 'REFUSED', 'NOT_UNDERSTOOD', 'INTERRUPTED'))
);
