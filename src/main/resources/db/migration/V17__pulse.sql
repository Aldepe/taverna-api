-- How it has gone, every few minutes. The times are in milliseconds.
create table pulse (
    at        timestamptz primary key,
    answers   int not null check (answers >= 0),
    -- Half of the answers took less than this, 95 of each 100, and 99 of each 100.
    half      double precision not null,
    most      double precision not null,
    slow      double precision not null,
    here      int not null check (here >= 0),
    messages  int not null check (messages >= 0),
    failures  int not null check (failures >= 0),
    -- Of each hundred, and in bytes.
    processor double precision not null,
    memory    bigint not null,
    database  double precision not null
);

-- Without the second one, it did not end well, and the first one says until when it was working.
alter table server_start
    add column last_seen_at timestamptz,
    add column stopped_at   timestamptz;
