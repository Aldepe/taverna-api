-- What is slower to do one by one: a row at least in each table that a campaign can have. The names with two dots are the
-- identifiers of what the test has already done.
insert into token (id, map_id, creature_id, x, y, rotation, hidden, version)
values (:hero, :map, :hero, 15, 15, 0, false, 0);
insert into creature (id, campaign_id, name, size, max_health, health, temporary_health, armor_class, initiative_bonus,
                      speed, notes, version, monster_id)
values (:goblin, :campaign, 'Trasgo', 1, 7, 3, 0, 15, 2, '9 m', 'Huye hacia [El faro](page:' || :place || ')', 0, :monster);
insert into token (id, map_id, creature_id, x, y, rotation, hidden, version)
values (:goblin, :map, :goblin, 25, 15, 90, true, 0);
insert into creature_state (creature_id, place, condition, level, last_round) values (:goblin, 0, 'POISONED', 1, 3);
insert into creature_power (creature_id, place, kind, name, comeback, times, recharges_from, used, rolled)
values (:goblin, 0, 'FEATURE', 'Escurrirse', 'RECHARGE', 1, 5, 1, 2);
insert into drawing (id, map_id, author_id, kind, points, words, colour, thickness, filled, hidden, drawn_at, by_player)
values (gen_random_uuid(), :map, :player, 'ARROW', '{1, 2, 3.5, 4}', '', 'RED', 'FINE', false, false, now(), true);
insert into combat (map_id) values (:map);
insert into fighter (map_id, place, token_id, initiative) values (:map, 0, :hero, 20), (:map, 1, :goblin, 9);
insert into combat_turn (map_id, place, token_id, round, secret) values (:map, 0, :hero, 1, false);
insert into fog (map_id, width, height, opened, eyes, dark, in_sight, known)
values (:map, 40, 24, '\x0f', true, true, '\x01', '\x03');
insert into fog_aside (map_id, account_id, opened) values (:map, :player, '\x07');
insert into wall (id, map_id, from_x, from_y, to_x, to_y, kind, open)
values (gen_random_uuid(), :map, 0, 0, 10, 10, 'DOOR', true);
insert into blow (id, campaign_id, creature_id, creature_name, kind, amount, health, temporary_health, account_id,
                  struck_at, undone)
values (gen_random_uuid(), :campaign, :goblin, 'Trasgo', 'HURT', 4, 4, 0, :player, now(), false);
update game_table set map_id = :map where campaign_id = :campaign;
insert into game_table (campaign_id, map_id, players_draw, stamp) values (:campaign, :map, true, 9)
on conflict do nothing;

insert into page_reader (page_id, account_id) values (:scene, :player);
insert into piece_reader (piece_id, account_id) values (:secret, :player);
insert into session_guest (page_id, account_id) values (:session, :player);
insert into stage (campaign_id, scene_id, session_id) values (:campaign, :scene, :session)
on conflict (campaign_id) do update set scene_id = excluded.scene_id, session_id = excluded.session_id;
insert into tie (id, campaign_id, from_page_id, to_creature_id, kind, words, back, author_id, shown_to_all, written_at,
                 version)
values (:tie, :campaign, :place, :hero, 'DEBT', 'le debe dinero', 'espera el dinero de', :dm, false, now(), 0);
insert into tie_reader (tie_id, account_id) values (:tie, :player);

insert into encounter (page_id, campaign_id, characters, level, in_lair, map_id, changed_at)
values (:ambush, :campaign, 4, 3, false, :map, now());
insert into enemy (id, encounter_id, place, monster_id, name, count) values (:enemy, :ambush, 0, :monster, 'Trasgos', 3);
insert into enemy_spot (enemy_id, place, x, y) values (:enemy, 0, 3, 4);

insert into party (campaign_id, level) values (:campaign, 3) on conflict (campaign_id) do nothing;
insert into creature (id, campaign_id, name, size, owner_id, initiative_bonus, speed, notes, version, bond)
values (:wolf, :campaign, 'Colmillo', 1, :player, 0, '12 m', '', 0, 'COMPANION');
insert into companion (creature_id, hero_id, entry_id, created_at) values (:wolf, :hero, :beast, now());
insert into roll (id, campaign_id, evening_id, account_id, creature_id, name, kind, key, label, pieces, total, "natural",
                  edge, secrecy, by_hand, enamel, rolled_at)
values (gen_random_uuid(), :campaign, :session, :player, :hero, 'Sir Aldric', 'FREE', '', '1d20',
        '[{"type": "", "formula": "1d20", "sum": 12, "dice": [{"sides": 20, "value": 12, "kept": true, "minus": false}]}]',
        12, 12, 'NONE', 'EVERYBODY', false, 'RED', now());
insert into roll_request (id, campaign_id, request, asked_at)
values (gen_random_uuid(), :campaign,
        ('{"kind": "SKILL", "key": "PERCEPTION", "label": "¿Oís algo?", "difficulty": 13, "blind": false, "asked": '
            || '[{"creature": "' || :hero || '", "token": "' || :hero || '", "owner": "' || :player || '", "name": "Sir Aldric"}]}')::jsonb,
        now());

insert into world_route (id, map_id, from_id, to_id, bends, surface)
values (gen_random_uuid(), :world, :place, :cave, '{50, 60}', 'SEA');
insert into atlas (campaign_id, map_id, x, y, place_id) values (:campaign, :world, 10, 10, :place)
on conflict (campaign_id) do update set map_id = excluded.map_id, x = 10, y = 10, place_id = excluded.place_id;
