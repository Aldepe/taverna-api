-- One row for each time the server has been started.
create table server_start (
    id         bigint generated always as identity primary key,
    started_at timestamptz not null
);
