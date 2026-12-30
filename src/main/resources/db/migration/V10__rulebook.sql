-- What a character is made of is in the catalogue too. A subclass is looked for by its class, which is another entry.
alter table entry drop constraint entry_kind_check;
alter table entry add constraint entry_kind_check
    check (kind in ('MONSTER', 'SPELL', 'EQUIPMENT', 'MAGIC_ITEM', 'RULE',
                    'CLASS', 'SUBCLASS', 'SPECIES', 'BACKGROUND', 'FEAT'));
alter table entry alter column category type varchar(40);

-- There are more documents, and one of the sources has several books.
alter table entry drop constraint entry_source_check;
alter table entry add constraint entry_source_check check (source in ('SRD', 'SRD_2014', 'PUBLIC_API', 'OPEN5E'));
alter table entry add column book varchar(40) not null default '';
alter table entry alter column edition type varchar(80);
alter table entry alter column licence type varchar(40);

alter table catalogue_source drop constraint catalogue_source_source_check;
alter table catalogue_source add constraint catalogue_source_source_check
    check (source in ('SRD', 'SRD_2014', 'PUBLIC_API', 'OPEN5E'));
alter table catalogue_source add column book varchar(40) not null default '';
alter table catalogue_source drop constraint catalogue_source_pkey;
alter table catalogue_source add primary key (source, book);

-- The books that each DM wants in their campaigns.
create table account_book (
    account_id uuid not null references account (id) on delete cascade,
    book       varchar(40) not null,
    primary key (account_id, book)
);
