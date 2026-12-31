-- The maps to know where things are. The ones to fight on are battle maps.
create table world_map (
    id          uuid primary key,
    campaign_id uuid not null references campaign (id) on delete cascade,
    name        varchar(80) not null,
    image_id    uuid not null unique references image (id),
    width       int not null check (width > 0),
    height      int not null check (height > 0),
    -- The place that it is the map of. A bigger one does not have it.
    place_id    uuid references page (id) on delete set null,
    kilometres  double precision check (kilometres > 0),
    shown       boolean not null,
    -- The lands that are known, one bit for each cell of its mesh, and how many pixels the group sees around when it
    -- travels. Without them, nothing covers the map.
    explored    bytea,
    reach       double precision check (reach >= 0),
    created_at  timestamptz not null,
    version     int not null,
    check ((explored is null) = (reach is null))
);

create index world_map_campaign_id on world_map (campaign_id, created_at);
create index world_map_place_id on world_map (place_id);

-- A place of the story on a map, in pixels of its image.
create table world_pin (
    map_id   uuid not null references world_map (id) on delete cascade,
    place_id uuid not null references page (id) on delete cascade,
    x        double precision not null,
    y        double precision not null,
    mark     varchar(12) not null
        check (mark in ('REGION', 'CITY', 'PORT', 'VILLAGE', 'CASTLE', 'TOWER', 'TEMPLE', 'LIGHTHOUSE', 'INN', 'CAMP',
                        'BRIDGE', 'MINE', 'RUINS', 'CAVE', 'WRECK', 'FLAG')),
    size     int not null check (size between 1 and 3),
    turn     int not null check (turn between -90 and 90),
    primary key (map_id, place_id)
);

create index world_pin_place_id on world_pin (place_id);

-- Without one of its ends, a route does not go anywhere.
create table world_route (
    id      uuid primary key,
    map_id  uuid not null references world_map (id) on delete cascade,
    from_id uuid not null,
    to_id   uuid not null,
    -- An x, its y, the next x...
    bends   double precision[] not null check (cardinality(bends) between 0 and 400),
    surface varchar(5) not null check (surface in ('LAND', 'SEA')),
    check (from_id <> to_id),
    foreign key (map_id, from_id) references world_pin (map_id, place_id) on delete cascade,
    foreign key (map_id, to_id) references world_pin (map_id, place_id) on delete cascade
);

create index world_route_from on world_route (map_id, from_id);
create index world_route_to on world_route (map_id, to_id);

-- What each campaign has only once: where the group is. The changes of its maps wait for each other here.
create table atlas (
    campaign_id uuid primary key references campaign (id) on delete cascade,
    map_id      uuid references world_map (id) on delete set null,
    x           double precision not null default 0,
    y           double precision not null default 0,
    place_id    uuid references page (id) on delete set null
);

create index atlas_map_id on atlas (map_id);
create index atlas_place_id on atlas (place_id);
