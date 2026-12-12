-- Run only in an isolated Supabase test project, after both migrations.
-- Supply two existing synthetic auth.users IDs via psql -v user_a=... -v user_b=...
\set ON_ERROR_STOP on
begin;
select set_config('oceans.test_a', :'user_a', true), set_config('oceans.test_b', :'user_b', true);
do $$
begin
  if current_setting('oceans.test_a')::uuid = current_setting('oceans.test_b')::uuid
    or (select count(*) from auth.users where id in (current_setting('oceans.test_a')::uuid, current_setting('oceans.test_b')::uuid)) <> 2 then
    raise exception 'Two distinct existing synthetic test accounts required';
  end if;
  if exists(select 1 from oceans_private.library_snapshots where user_id in (current_setting('oceans.test_a')::uuid, current_setting('oceans.test_b')::uuid))
    or exists(select 1 from oceans_private.playback_devices where user_id in (current_setting('oceans.test_a')::uuid, current_setting('oceans.test_b')::uuid)) then
    raise exception 'Use clean synthetic accounts';
  end if;
  if has_function_privilege('anon', 'public.oceans_read_library()', 'EXECUTE')
    or has_function_privilege('anon', 'public.oceans_save_library(bigint,jsonb)', 'EXECUTE')
    or has_function_privilege('anon', 'public.oceans_playback_poll(uuid,text,uuid)', 'EXECUTE')
    or has_function_privilege('anon', 'public.oceans_playback_send(uuid,uuid,jsonb,bigint)', 'EXECUTE')
    or has_function_privilege('anon', 'public.oceans_playback_ack(uuid,uuid)', 'EXECUTE')
    or has_table_privilege('authenticated', 'oceans_private.library_snapshots', 'SELECT')
    or has_table_privilege('authenticated', 'oceans_private.playback_devices', 'SELECT')
    or has_table_privilege('authenticated', 'oceans_private.playback_handoffs', 'SELECT') then
    raise exception 'Unexpected direct or anonymous access';
  end if;
end $$;
set local role authenticated;
select set_config('request.jwt.claim.sub', current_setting('oceans.test_a'), true);
select set_config('request.jwt.claims', jsonb_build_object('sub',current_setting('oceans.test_a'),'role','authenticated')::text,true);
do $$
declare
  payload jsonb := '{"schemaVersion":1,"songs":[],"favorites":[],"playlists":[]}'::jsonb;
  source uuid := '10000000-0000-4000-8000-000000000001';
  target uuid := '10000000-0000-4000-8000-000000000002';
  request uuid;
begin
  if public.oceans_read_library()->>'revision' is distinct from '0' then raise exception 'Initial revision'; end if;
  if public.oceans_save_library(0,payload)->>'revision' is distinct from '1' then raise exception 'Initial save'; end if;
  if public.oceans_save_library(0,payload)->>'status' is distinct from 'conflict' then raise exception 'Stale write accepted'; end if;
  if public.oceans_save_library(1,payload)->>'revision' is distinct from '2' then raise exception 'Second save'; end if;
  begin
    perform public.oceans_save_library(2,'{}'::jsonb);
    raise exception 'Invalid payload accepted';
  exception when invalid_parameter_value then null;
  end;
  perform public.oceans_playback_poll(source,'Test phone');
  perform public.oceans_playback_poll(target,'Test tablet');
  request := public.oceans_playback_send(source,target,'{"id":"test_track","title":"Test song","artist":"Test","duration":120}'::jsonb,12000);
  if public.oceans_playback_poll(target,'Test tablet')#>>'{incoming,id}' is distinct from request::text then raise exception 'Handoff missing'; end if;
  perform set_config('oceans.test_request',request::text,true);
end $$;
select set_config('request.jwt.claim.sub', current_setting('oceans.test_b'), true);
select set_config('request.jwt.claims', jsonb_build_object('sub',current_setting('oceans.test_b'),'role','authenticated')::text,true);
do $$
begin
  if public.oceans_read_library()->>'revision' is distinct from '0' then raise exception 'Cross-account library leakage'; end if;
  if public.oceans_playback_poll('10000000-0000-4000-8000-000000000002','Other account')->'incoming' is distinct from 'null'::jsonb then raise exception 'Cross-account handoff leakage'; end if;
  if public.oceans_playback_ack('10000000-0000-4000-8000-000000000002',current_setting('oceans.test_request')::uuid) then raise exception 'Cross-account acknowledgement'; end if;
end $$;
select set_config('request.jwt.claim.sub', current_setting('oceans.test_a'), true);
select set_config('request.jwt.claims', jsonb_build_object('sub',current_setting('oceans.test_a'),'role','authenticated')::text,true);
do $$
begin
  if not public.oceans_playback_ack('10000000-0000-4000-8000-000000000002',current_setting('oceans.test_request')::uuid) then raise exception 'Acknowledgement failed'; end if;
  if public.oceans_playback_poll('10000000-0000-4000-8000-000000000001','Test phone',current_setting('oceans.test_request')::uuid)->>'accepted' is distinct from 'true' then raise exception 'Sender not notified'; end if;
end $$;
reset role;
rollback;
\echo 'Oceans SQL checks passed; test writes rolled back.'
