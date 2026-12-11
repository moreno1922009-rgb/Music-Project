begin;

create table oceans_private.playback_devices (
    user_id uuid not null references auth.users(id) on delete cascade,
    device_id uuid not null,
    name text not null,
    seen_at timestamptz not null default now(),
    primary key (user_id, device_id)
);

create table oceans_private.playback_handoffs (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    sender uuid not null,
    recipient uuid not null,
    track jsonb not null,
    position_ms bigint not null,
    expires_at timestamptz not null default (now() + interval '45 seconds'),
    accepted_at timestamptz
);

create index on oceans_private.playback_handoffs (user_id, recipient, expires_at);

alter table oceans_private.playback_devices enable row level security;
alter table oceans_private.playback_handoffs enable row level security;
revoke all on oceans_private.playback_devices, oceans_private.playback_handoffs from public, anon, authenticated;

create function public.oceans_playback_poll(
    device uuid, device_name text, sent_request uuid default null
)
returns jsonb
language plpgsql security definer set search_path = ''
as $$
declare
    uid uuid := auth.uid();
begin
    if uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if device is null or device_name is null or char_length(device_name) not between 1 and 80 then
        raise exception 'Invalid device' using errcode = '22023';
    end if;

    insert into oceans_private.playback_devices (user_id, device_id, name)
    values (uid, device, device_name)
    on conflict (user_id, device_id) do update
        set name = excluded.name, seen_at = now();

    return jsonb_build_object(
        'devices', coalesce((select jsonb_agg(jsonb_build_object('id', device_id, 'name', name) order by name, device_id)
            from oceans_private.playback_devices
            where user_id = uid and device_id <> device and seen_at > now() - interval '30 seconds'), '[]'::jsonb),
        'incoming', (select jsonb_build_object('id', id, 'track', track, 'positionMs', position_ms)
            from oceans_private.playback_handoffs
            where user_id = uid and recipient = device and accepted_at is null and expires_at > now()
            order by expires_at limit 1),
        'accepted', exists(select 1 from oceans_private.playback_handoffs
            where user_id = uid and sender = device and id = sent_request and accepted_at is not null)
    );
end;
$$;

create function public.oceans_playback_send(
    source_device uuid, target_device uuid, track_data jsonb, position_ms bigint
)
returns uuid
language plpgsql security definer set search_path = ''
as $$
declare
    uid uuid := auth.uid();
    request_id uuid;
begin
    if uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if source_device is null or target_device is null or source_device = target_device
       or jsonb_typeof(track_data) is distinct from 'object'
       or octet_length(track_data::text) > 12000
       or coalesce(track_data->>'id', '') !~ '^[A-Za-z0-9_:.@-]{1,160}$'
       or char_length(coalesce(track_data->>'title', '')) not between 1 and 512
       or position_ms is null or position_ms not between 0 and 604800000 then
        raise exception 'Invalid transfer' using errcode = '22023';
    end if;
    if not exists (select 1 from oceans_private.playback_devices
            where user_id = uid and device_id = source_device and seen_at > now() - interval '30 seconds') then
        raise exception 'Register the source device first' using errcode = '22023';
    end if;

    perform 1 from oceans_private.playback_devices
        where user_id = uid and device_id = target_device and seen_at > now() - interval '30 seconds'
        for update;
    if not found then
        raise exception 'Target device is unavailable' using errcode = '22023';
    end if;

    delete from oceans_private.playback_handoffs
        where user_id = uid and expires_at < now() - interval '2 minutes';
    if exists (select 1 from oceans_private.playback_handoffs
        where user_id = uid and recipient = target_device and expires_at > now() and accepted_at is null) then
        raise exception 'A transfer is already waiting for the target' using errcode = '22023';
    end if;

    insert into oceans_private.playback_handoffs (user_id, sender, recipient, track, position_ms)
    values (uid, source_device, target_device, track_data, position_ms)
    returning id into request_id;
    return request_id;
end;
$$;

create function public.oceans_playback_ack(device uuid, request_id uuid)
returns boolean
language plpgsql security definer set search_path = ''
as $$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    update oceans_private.playback_handoffs
       set accepted_at = coalesce(accepted_at, now())
     where user_id = auth.uid() and recipient = device and id = request_id and expires_at > now();
    return found;
end;
$$;

revoke all on function public.oceans_playback_poll(uuid, text, uuid),
    public.oceans_playback_send(uuid, uuid, jsonb, bigint),
    public.oceans_playback_ack(uuid, uuid) from public, anon, authenticated;
grant execute on function public.oceans_playback_poll(uuid, text, uuid),
    public.oceans_playback_send(uuid, uuid, jsonb, bigint),
    public.oceans_playback_ack(uuid, uuid) to authenticated;

commit;
