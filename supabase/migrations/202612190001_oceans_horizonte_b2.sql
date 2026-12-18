begin;
-- No change to passes, existing library snapshots or B1 playback contracts.
create table if not exists oceans_private.social_profiles (
    owner uuid primary key references auth.users on delete cascade,
    alias text not null unique check (alias ~ '^[a-z0-9_]{3,24}$'),
    tastes text not null check (length(tastes) between 1 and 180)
);
create table if not exists oceans_private.social_follows (
    who uuid references auth.users on delete cascade,
    artist uuid references oceans_private.social_profiles on delete cascade,
    primary key(who,artist), check(who <> artist)
);
create table if not exists oceans_private.circles (
    id uuid primary key default gen_random_uuid(),
    owner uuid not null references auth.users on delete cascade,
    title text not null check(length(title) between 1 and 60),
    live jsonb, amended timestamptz
);
create table if not exists oceans_private.circle_members (
    circle uuid references oceans_private.circles on delete cascade,
    member uuid references auth.users on delete cascade,
    primary key(circle,member)
);
create table if not exists oceans_private.circle_tracks (
    id uuid primary key default gen_random_uuid(),
    circle uuid not null references oceans_private.circles on delete cascade,
    author uuid not null references auth.users on delete cascade,
    track jsonb not null, added timestamptz default now()
);
create index if not exists circle_member_lookup on oceans_private.circle_members(member);
create index if not exists circle_track_lookup on oceans_private.circle_tracks(circle,added);
create table if not exists oceans_private.remote_commands (
    owner uuid not null references auth.users on delete cascade,
    destination uuid not null, command text not null, expires timestamptz not null,
    primary key(owner,destination)
);
alter table oceans_private.social_profiles enable row level security;
alter table oceans_private.social_follows enable row level security;
alter table oceans_private.circles enable row level security;
alter table oceans_private.circle_members enable row level security;
alter table oceans_private.circle_tracks enable row level security;
alter table oceans_private.remote_commands enable row level security;
revoke all on oceans_private.social_profiles, oceans_private.social_follows, oceans_private.circles,
 oceans_private.circle_members, oceans_private.circle_tracks, oceans_private.remote_commands from public,anon,authenticated;

create or replace function public.oceans_connect(device uuid, device_name text,
 sent_request uuid default null, destination_id uuid default null, action_name text default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare me uuid := auth.uid(); result jsonb; cmd text;
begin
    result := public.oceans_playback_poll(device, device_name, sent_request);
    if destination_id is not null then
        if destination_id=device or action_name is null or action_name not in ('play','pause','next','previous')
          or not exists(select 1 from oceans_private.playback_devices
            where user_id=me and device_id=destination_id and seen_at>now()-interval '20 seconds')
        then raise exception 'Unavailable device'; end if;
        insert into oceans_private.remote_commands values(me,destination_id,action_name,now()+interval '12 seconds')
        on conflict(owner,destination) do update set command=excluded.command, expires=excluded.expires;
    else
        delete from oceans_private.remote_commands where owner=me and destination=device and expires>now()
            returning command into cmd;
    end if;
    return result || jsonb_build_object('command',cmd);
end $$;

create or replace function public.oceans_together(op text, args jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
    me uuid := auth.uid();
    room uuid := nullif(args->>'room','')::uuid;
    handle text := lower(trim(args->>'alias'));
    song jsonb := args->'track';
    host uuid;
    details jsonb;
begin
    if me is null then raise exception 'Login required' using errcode='42501'; end if;
    if octet_length(args::text)>10000 then raise exception 'Oversized'; end if;
    if op='profile' then
        insert into oceans_private.social_profiles values(me,handle,trim(args->>'tastes'))
        on conflict(owner) do update set alias=excluded.alias,tastes=excluded.tastes;
    elsif op='hide' then
        delete from oceans_private.social_profiles where owner=me;
    elsif op='follow' then
        insert into oceans_private.social_follows select me,owner from oceans_private.social_profiles
          where alias=handle on conflict do nothing;
    elsif op='unfollow' then
        delete from oceans_private.social_follows where who=me and artist=(
            select owner from oceans_private.social_profiles where alias=handle);
    elsif op='create' then
        insert into oceans_private.circles(owner,title) values(me,trim(args->>'title')) returning id into room;
        insert into oceans_private.circle_members values(room,me);
    elsif op='join' then
        insert into oceans_private.circle_members values(room,me) on conflict do nothing;
    elsif op not in ('browse','view','add','remove','live','stop','leave') then
        raise exception 'Unknown operation';
    end if;
    if room is not null then
        select c.owner into host from oceans_private.circles c join oceans_private.circle_members m
            on c.id=m.circle where c.id=room and m.member=me for update of c;
        if host is null then raise exception 'Invite required' using errcode='42501'; end if;
        if op in ('add','live') and (
            jsonb_typeof(song) is distinct from 'object' or coalesce(song->>'id','') !~ '^[a-zA-Z0-9_-]{11}$'
            or length(coalesce(song->>'title','')) not between 1 and 256
            or jsonb_typeof(song->'artist') is distinct from 'string'
            or jsonb_typeof(song->'title') is distinct from 'string'
            or length(song->>'artist')>256
        ) then raise exception 'Invalid song'; end if;
        if op='add' then
            if (select count(*) from oceans_private.circle_tracks where circle=room)>=150 then
                raise exception 'Playlist full'; end if;
            insert into oceans_private.circle_tracks(circle,author,track) values(room,me,song);
        elsif op='remove' then
            delete from oceans_private.circle_tracks where circle=room and id=(args->>'entry')::uuid
             and (author=me or host=me);
            if not found then raise exception 'Not permitted'; end if;
        elsif op in ('live','stop') then
            if host<>me then raise exception 'Host only'; end if;
            if op='live' and (coalesce((args->>'ms')::bigint,-1) not between 0 and 604800000 or
              jsonb_typeof(args->'playing') is distinct from 'boolean') then raise exception 'Invalid position'; end if;
            update oceans_private.circles set live=case when op='live' then
                jsonb_build_object('track',song,'ms',(args->>'ms')::bigint,'playing',args->'playing') end,
                amended=now() where id=room;
        elsif op='leave' then
            if me=host then delete from oceans_private.circles where id=room;
            else delete from oceans_private.circle_members where circle=room and member=me; end if;
            room:=null;
        end if;
        select jsonb_build_object('room',id,'title',title,'host',owner=me,
          'members',(select count(*) from oceans_private.circle_members where circle=room),
          'live',case when amended>now()-interval '12 seconds' then live end,
          'tracks',coalesce((select jsonb_agg(jsonb_build_object('entry',t.id,'track',t.track,
              'editable',t.author=me or host=me) order by added,t.id)
              from oceans_private.circle_tracks t where circle=room),'[]'::jsonb))
          into details from oceans_private.circles where id=room;
        if op in ('live','view') then return jsonb_build_object('active',details); end if;
    end if;
    return jsonb_build_object('active',details,
        'mine',(select jsonb_build_object('alias',alias,'tastes',tastes) from oceans_private.social_profiles where owner=me),
        'people',coalesce((select jsonb_agg(to_jsonb(p)) from (
          select alias,tastes,exists(select 1 from oceans_private.social_follows where who=me and artist=owner) as following
          from oceans_private.social_profiles where owner<>me and
            (alias like replace(coalesce(args->>'search',''),'%', '') || '%')
          order by following desc,alias limit 40) p),'[]'::jsonb),
        'rooms',coalesce((select jsonb_agg(jsonb_build_object('room',c.id,'title',c.title) order by c.title)
          from oceans_private.circles c join oceans_private.circle_members m on c.id=m.circle where m.member=me),'[]'::jsonb));
end $$;
revoke all on function public.oceans_connect(uuid,text,uuid,uuid,text),public.oceans_together(text,jsonb) from public,anon,authenticated;
grant execute on function public.oceans_connect(uuid,text,uuid,uuid,text),public.oceans_together(text,jsonb) to authenticated;
notify pgrst,'reload schema';
commit;

select
 to_regprocedure('public.oceans_connect(uuid,text,uuid,uuid,text)') is not null as connect_b2,
 to_regprocedure('public.oceans_together(text,jsonb)') is not null as together_b2,
 to_regprocedure('public.oceans_playback_poll(uuid,text,uuid)') is not null as transferencias,
 to_regprocedure('public.oceans_read_library()') is not null as biblioteca,
 to_regprocedure('public.oceans_my_pass()') is not null as pase;
