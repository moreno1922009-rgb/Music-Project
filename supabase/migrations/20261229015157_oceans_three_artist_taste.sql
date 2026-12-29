begin;

-- Update only the preference validation; preserve existing profiles, tastes and grants.
create or replace function public.oceans_save_taste(artist_json text, genre_json text)
returns void
language plpgsql security definer set search_path = ''
as $$
declare
    uid uuid := auth.uid();
    a jsonb;
    g jsonb;
begin
    if uid is null then
        raise exception 'Authentication required';
    end if;
    if artist_json is null or genre_json is null or
       octet_length(artist_json) > 150000 or octet_length(genre_json) > 8000 then
        raise exception 'Invalid preference size';
    end if;
    a := artist_json::jsonb;
    g := genre_json::jsonb;
    if jsonb_typeof(a) <> 'array' or jsonb_typeof(g) <> 'array' then
        raise exception 'Invalid preferences';
    end if;
    if jsonb_array_length(a) not between 3 and 30 or
       jsonb_array_length(g) not between 3 and 24 then
        raise exception 'Choose at least 3 artists and 3 genres';
    end if;
    if exists (select 1 from jsonb_array_elements(a) as x(v)
        where jsonb_typeof(v) <> 'object' or
        coalesce(v->>'id', '') !~ '^[A-Za-z0-9_-]{1,128}$' or
        length(coalesce(v->>'title', '')) not between 1 and 300)
       or (select count(distinct v->>'id') from jsonb_array_elements(a) as x(v)) <> jsonb_array_length(a)
       or exists (select 1 from jsonb_array_elements(g) as x(v)
        where jsonb_typeof(v) <> 'string' or length(btrim(v #>> '{}')) not between 1 and 100)
       or (select count(distinct v) from jsonb_array_elements(g) as x(v)) <> jsonb_array_length(g) then
        raise exception 'Invalid or duplicate preferences';
    end if;
    insert into oceans_private.music_tastes (user_id, artists, genres)
    values (uid, a, g)
    on conflict (user_id) do update
    set artists = excluded.artists, genres = excluded.genres, updated_at = now();
end;
$$;

revoke all on function public.oceans_save_taste(text, text) from public, anon, authenticated;
grant execute on function public.oceans_save_taste(text, text) to authenticated;

commit;
