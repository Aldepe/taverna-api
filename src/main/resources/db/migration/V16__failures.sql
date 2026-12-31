-- Who looks after Taverna. The first account can only be opened from its PC, so it is the one of whoever has it.
alter table account add column keeper boolean not null default false;
update account set keeper = true where id = (select id from account order by created_at, id limit 1);
create unique index account_only_one_keeper on account (keeper) where keeper;

-- What nobody expected. The same thing is only here once, with how many times it has happened.
create table failure (
    fingerprint varchar(64) primary key,
    -- What people see, to be able to say which one it was.
    code        varchar(8) not null unique,
    side        varchar(10) not null check (side in ('SERVER', 'BROWSER')),
    doing       varchar(200) not null,
    message     varchar(500) not null,
    trace       varchar(8000) not null,
    -- Of the last time. Somebody may not have been doing anything.
    browser     varchar(300) not null,
    account_id  uuid references account (id) on delete set null,
    first_at    timestamptz not null,
    last_at     timestamptz not null,
    times       int not null check (times > 0),
    -- Whether it has been looked at since the last time.
    seen        boolean not null
);

create index failure_last_at on failure (last_at desc);
create index failure_account_id on failure (account_id);
