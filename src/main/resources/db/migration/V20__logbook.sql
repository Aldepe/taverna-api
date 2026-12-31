-- Who comes in, whose password changes and what is deleted, for whoever looks after Taverna. It stays for half a year.
create table logbook (
    id            bigint generated always as identity primary key,
    what          varchar(20) not null,
    -- With their names as they were then, because both the person and the campaign can go away.
    account_id    uuid references account (id) on delete set null,
    account_name  varchar(100) not null,
    campaign_id   uuid references campaign (id) on delete set null,
    campaign_name varchar(200) not null,
    kind          varchar(12),
    about         varchar(200) not null,
    from_outside  boolean not null,
    browser       varchar(300) not null,
    happened_at   timestamptz not null,
    -- Somebody who comes back a while later is still in the same visit, and a password can be wrong many times in a row.
    last_at       timestamptz not null,
    times         int not null check (times > 0)
);

create index logbook_last_at on logbook (last_at);
create index logbook_account_id on logbook (account_id);
create index logbook_campaign_id on logbook (campaign_id);
