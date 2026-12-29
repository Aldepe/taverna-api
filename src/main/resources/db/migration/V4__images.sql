-- What is known about each image. The image itself is a file with this same identifier.
create table image (
    id          uuid primary key,
    campaign_id uuid not null references campaign (id) on delete cascade,
    kind        varchar(10) not null check (kind in ('MAP', 'TOKEN')),
    name        varchar(80) not null,
    format      varchar(10) not null check (format in ('WEBP', 'JPEG', 'PNG')),
    width       int not null check (width > 0),
    height      int not null check (height > 0),
    bytes       int not null check (bytes > 0),
    uploaded_at timestamptz not null
);

create index image_campaign_id on image (campaign_id, kind, uploaded_at);
