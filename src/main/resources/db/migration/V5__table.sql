create table battle_map (
    id           uuid primary key,
    campaign_id  uuid not null references campaign (id) on delete cascade,
    name         varchar(80) not null,
    image_id     uuid not null unique references image (id),
    width        int not null check (width > 0),
    height       int not null check (height > 0),
    grid_kind    varchar(15) not null check (grid_kind in ('SQUARE', 'HEX_ROWS', 'HEX_COLUMNS')),
    grid_size    double precision not null check (grid_size > 0),
    grid_x       double precision not null,
    grid_y       double precision not null,
    grid_visible boolean not null,
    grid_feet    int not null check (grid_feet > 0),
    created_at   timestamptz not null,
    version      int not null
);

create index battle_map_campaign_id on battle_map (campaign_id, created_at);

-- The places are in pixels of the image, and the size in squares.
create table token (
    id       uuid primary key,
    map_id   uuid not null references battle_map (id) on delete cascade,
    name     varchar(40) not null,
    image_id uuid references image (id) on delete set null,
    x        double precision not null,
    y        double precision not null,
    size     double precision not null check (size > 0),
    rotation int not null check (rotation between 0 and 359),
    owner_id uuid references account (id) on delete set null,
    hidden   boolean not null,
    version  int not null
);

create index token_map_id on token (map_id);
create index token_image_id on token (image_id);
create index token_owner_id on token (owner_id);

create table drawing (
    id        uuid primary key,
    map_id    uuid not null references battle_map (id) on delete cascade,
    author_id uuid references account (id) on delete set null,
    kind      varchar(10) not null
        check (kind in ('FREEHAND', 'LINE', 'ARROW', 'RECTANGLE', 'CIRCLE', 'POLYGON', 'TEXT')),
    -- An x, its y, the next x...
    points    double precision[] not null check (cardinality(points) between 2 and 2000),
    words     varchar(120) not null,
    colour    varchar(10) not null,
    thickness varchar(10) not null,
    filled    boolean not null,
    hidden    boolean not null,
    drawn_at  timestamptz not null
);

create index drawing_map_id on drawing (map_id, drawn_at);
create index drawing_author_id on drawing (author_id);

-- What each campaign has in front of it. There is no row until the first change.
create table game_table (
    campaign_id  uuid primary key references campaign (id) on delete cascade,
    map_id       uuid references battle_map (id) on delete set null,
    players_draw boolean not null,
    -- Grows with each change, so that everybody can put them in order.
    stamp        bigint not null
);

create index game_table_map_id on game_table (map_id);
