-- Changes when something that has to be in the copies changes. What the server writes about itself does not count, nor
-- who is signed in.
create view content_mark as
select coalesce(sum(n_tup_ins + n_tup_upd + n_tup_del), 0)::bigint as mark
from pg_stat_user_tables
where schemaname = current_schema()
  and relname not in ('server_start', 'pulse', 'failure', 'spring_session', 'spring_session_attributes', 'email_link',
                      'catalogue_source', 'flyway_schema_history', 'archive_seal', 'logbook');
