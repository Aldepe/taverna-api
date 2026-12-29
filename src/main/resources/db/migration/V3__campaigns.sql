create table campaign (
    id          uuid primary key,
    name        varchar(80) not null,
    description varchar(2000) not null,
    created_at  timestamptz not null,
    version     int not null
);

-- An account cannot be deleted while it is here, so no campaign is ever left without its DM.
create table campaign_member (
    campaign_id uuid not null references campaign (id) on delete cascade,
    account_id  uuid not null references account (id),
    role        varchar(10) not null check (role in ('DM', 'PLAYER')),
    joined_at   timestamptz not null,
    primary key (campaign_id, account_id)
);

create unique index campaign_member_only_one_dm on campaign_member (campaign_id) where role = 'DM';
create index campaign_member_account_id on campaign_member (account_id);

-- One for each campaign at most: a new one replaces the one before.
create table campaign_invitation (
    campaign_id uuid primary key references campaign (id) on delete cascade,
    secret      varchar(64) not null unique,
    created_at  timestamptz not null,
    expires_at  timestamptz not null,
    max_uses    int not null check (max_uses > 0),
    uses        int not null check (uses between 0 and max_uses)
);
