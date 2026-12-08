begin;

create schema if not exists oceans_private;
revoke all on schema oceans_private from public, anon, authenticated;

create table oceans_private.passes (
    user_id uuid primary key references auth.users(id) on delete cascade,
    pass_number bigint generated always as identity (start with 1 no cycle) unique not null
);
alter table oceans_private.passes enable row level security;
revoke all on table oceans_private.passes from public, anon, authenticated;

create function oceans_private.issue_pass_on_confirmation()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if new.email_confirmed_at is not null and new.email is not null then
        if tg_op = 'UPDATE' then
            if old.email_confirmed_at is not null then
                return new;
            end if;
        end if;
        insert into oceans_private.passes (user_id) values (new.id)
        on conflict (user_id) do nothing;
    end if;
    return new;
end;
$$;

revoke all on function oceans_private.issue_pass_on_confirmation() from public, anon, authenticated;

create trigger oceans_issue_pass
after insert or update of email_confirmed_at on auth.users
for each row execute function oceans_private.issue_pass_on_confirmation();

-- Include accounts already confirmed when installing the feature.
insert into oceans_private.passes (user_id)
select id from auth.users
where email_confirmed_at is not null and email is not null
order by email_confirmed_at, id
on conflict (user_id) do nothing;

create function public.oceans_my_pass()
returns text
language sql
stable
security definer
set search_path = ''
as $$
    select pass_number::text
    from oceans_private.passes
    where user_id = (select auth.uid())
$$;

revoke all on function public.oceans_my_pass() from public, anon, authenticated;
grant execute on function public.oceans_my_pass() to authenticated;
commit;
