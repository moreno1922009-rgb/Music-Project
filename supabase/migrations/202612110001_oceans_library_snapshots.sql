begin;

create table oceans_private.library_snapshots (
    user_id uuid primary key references auth.users(id) on delete cascade,
    revision bigint not null check (revision > 0),
    payload jsonb not null check (jsonb_typeof(payload) = 'object'),
    updated_at timestamptz not null default now()
);

alter table oceans_private.library_snapshots enable row level security;
revoke all on oceans_private.library_snapshots from public, anon, authenticated;

create function public.oceans_read_library()
returns jsonb
language sql stable security definer set search_path = ''
as $$
    select coalesce(
        (select jsonb_build_object(
            'revision', revision,
            'library', payload
        )
        from oceans_private.library_snapshots
        where user_id = (select auth.uid())),
        '{"revision":0,"library":{"schemaVersion":1,"songs":[],"favorites":[],"playlists":[]}}'::jsonb
    );
$$;

-- The client must merge its local library with the read revision before saving.
-- A stale writer receives a conflict and can read and reconcile again.
create function public.oceans_save_library(expected_revision bigint, library_json jsonb)
returns jsonb
language plpgsql security definer set search_path = ''
as $$
declare
    uid uuid := auth.uid();
    written_revision bigint;
begin
    if uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if expected_revision is null or expected_revision < 0
       or jsonb_typeof(library_json) is distinct from 'object'
       or octet_length(library_json::text) > 5000000
       or library_json->'schemaVersion' is distinct from '1'::jsonb
       or jsonb_typeof(library_json->'songs') is distinct from 'array'
       or jsonb_typeof(library_json->'favorites') is distinct from 'array'
       or jsonb_typeof(library_json->'playlists') is distinct from 'array' then
        raise exception 'Invalid library snapshot' using errcode = '22023';
    end if;

    if expected_revision = 0 then
        insert into oceans_private.library_snapshots (user_id, revision, payload)
        values (uid, 1, library_json)
        on conflict (user_id) do nothing
        returning revision into written_revision;
    else
        update oceans_private.library_snapshots
        set revision = revision + 1, payload = library_json, updated_at = now()
        where user_id = uid and revision = expected_revision
        returning revision into written_revision;
    end if;

    if written_revision is null then
        return '{"status":"conflict"}'::jsonb;
    end if;
    return jsonb_build_object('status', 'saved', 'revision', written_revision);
end;
$$;

revoke all on function public.oceans_read_library() from public, anon, authenticated;
revoke all on function public.oceans_save_library(bigint, jsonb) from public, anon, authenticated;
grant execute on function public.oceans_read_library() to authenticated;
grant execute on function public.oceans_save_library(bigint, jsonb) to authenticated;

commit;
