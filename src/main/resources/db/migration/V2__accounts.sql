create table account (
    id            uuid primary key,
    email         varchar(254) not null unique,
    name          varchar(40) not null,
    password_hash varchar(200) not null,
    created_at    timestamptz not null
);

-- The links that are sent by email. The secret of each one is not here, only its hash.
create table email_link (
    secret_hash varchar(64) primary key,
    purpose     varchar(20) not null,
    email       varchar(254) not null,
    expires_at  timestamptz not null
);

create index email_link_expires_at on email_link (expires_at);

-- The tables of Spring Session, as they come in its schema-postgresql.sql.
create table spring_session (
    primary_id            char(36) not null,
    session_id            char(36) not null,
    creation_time         bigint not null,
    last_access_time      bigint not null,
    max_inactive_interval int not null,
    expiry_time           bigint not null,
    principal_name        varchar(100),
    constraint spring_session_pk primary key (primary_id)
);

create unique index spring_session_ix1 on spring_session (session_id);
create index spring_session_ix2 on spring_session (expiry_time);
create index spring_session_ix3 on spring_session (principal_name);

create table spring_session_attributes (
    session_primary_id char(36) not null,
    attribute_name     varchar(200) not null,
    attribute_bytes    bytea not null,
    constraint spring_session_attributes_pk primary key (session_primary_id, attribute_name),
    constraint spring_session_attributes_fk foreign key (session_primary_id)
        references spring_session (primary_id) on delete cascade
);
