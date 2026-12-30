-- Somebody has written the sheet of this creature. Its numbers come from there, and it stays in the campaign also when
-- nobody plays with it.
alter table creature add column has_sheet boolean not null default false;
