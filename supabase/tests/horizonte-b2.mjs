import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { PGlite } from '@electric-sql/pglite'

const db = new PGlite()
const repo = 'supabase/migrations/'
const userA = '11111111-1111-1111-1111-111111111111'
const userB = '22222222-2222-2222-2222-222222222222'
const phone = 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa'
const tablet = 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb'
const other = 'cccccccc-cccc-cccc-cccc-cccccccccccc'
const track = { id: 'track-1', title: 'Pulso de prueba', artist: 'Oceans', duration: 125 }

await db.exec(`
  create role anon;
  create role authenticated;
  create schema auth;
  create table auth.users (id uuid primary key, email text, email_confirmed_at timestamptz);
  create function auth.uid() returns uuid language sql stable as
    $$ select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
  insert into auth.users values ('${userA}', 'a@example.invalid', now()), ('${userB}', 'b@example.invalid', now());
`)
for (const migration of ['202612080001_oceans_pass.sql','202612090001_oceans_music_tastes.sql','202612110001_oceans_library_snapshots.sql','202612110002_oceans_playback_handoff.sql']) {
  await db.exec(await readFile(repo + migration, 'utf8'))
}
async function actingAs(user) {
  await db.exec("reset role")
  await db.query("select set_config('request.jwt.claim.sub', $1, false)", [user])
  await db.exec("set role " + (user ? 'authenticated' : 'anon'))
}
async function call(expression, args = []) {
  const result = await db.query('select ' + expression + ' as result', args)
  return result.rows[0].result
}
const artists = Array.from({length: 5}, (_, i) => ({id: 'artist' + i, title: 'Artist ' + i}))
const genres = ['Rock', 'Pop', 'Salsa']
const saveTaste = (a, g = genres) => call('public.oceans_save_taste($1,$2)', [JSON.stringify(a),JSON.stringify(g)])
const readTaste = () => call('public.oceans_read_taste()')
await actingAs(userA)
const passBefore = await call('public.oceans_my_pass()')
assert.ok(passBefore)
await saveTaste(artists)
await assert.rejects(() => saveTaste(artists.slice(0,3)))
await db.exec('reset role')
const sql = await readFile(repo+'202612190001_oceans_horizonte_b2.sql','utf8')
await db.exec(sql)
await db.exec(sql)
await db.exec(await readFile(repo+'20261229015157_oceans_three_artist_taste.sql','utf8'))
const tables = (await db.query(`select tablename, rowsecurity,
  has_table_privilege('anon',format('%I.%I',schemaname,tablename),'SELECT, INSERT, UPDATE, DELETE') as anon_access,
  has_table_privilege('authenticated',format('%I.%I',schemaname,tablename),'SELECT, INSERT, UPDATE, DELETE') as auth_access
  from pg_tables where schemaname='oceans_private'`)).rows
assert.equal(tables.length,11)
assert.ok(tables.every(t => t.rowsecurity && !t.anon_access && !t.auth_access))
const endpoints = (await db.query(`select p.proname,
  has_function_privilege('anon',p.oid,'EXECUTE') as anon_access,
  has_function_privilege('authenticated',p.oid,'EXECUTE') as auth_access
  from pg_proc p join pg_namespace n on p.pronamespace=n.oid
  where n.nspname='public' and p.proname like 'oceans_%'`)).rows
assert.equal(endpoints.length,10)
assert.ok(endpoints.every(e => !e.anon_access && e.auth_access))

await actingAs(userA)
assert.equal(await call('public.oceans_my_pass()'),passBefore)
assert.deepEqual(await readTaste(),{artists,genres})
await saveTaste(artists.slice(0,3))
assert.deepEqual(await readTaste(),{artists:artists.slice(0,3),genres})
await assert.rejects(() => saveTaste(artists.slice(0,2)))
await assert.rejects(() => saveTaste(artists.slice(0,3),genres.slice(0,2)))
await assert.rejects(() => saveTaste([...artists.slice(0,3),artists[0]]))
await assert.rejects(() => saveTaste(artists.slice(0,3),[...genres,genres[0]]))
await actingAs(userB)
assert.equal(await readTaste(),null)
await actingAs('')
await assert.rejects(() => readTaste())
await assert.rejects(() => saveTaste(artists.slice(0,3)))

const together=(op,args={})=>call('public.oceans_together($1,$2)',[op,JSON.stringify(args)])
const poll=(device,target=null,cmd=null)=>call("public.oceans_connect($1,'android',null,$2,$3)",[device,target,cmd])
await actingAs('')
await assert.rejects(()=>together('browse'))
await assert.rejects(()=>poll(phone))
await actingAs(userA)
await poll(phone)
await poll(tablet)
await poll(phone,tablet,'pause')
assert.equal((await poll(tablet)).command,'pause')
assert.equal((await poll(tablet)).command,null)
await together('profile',{alias:'lucas',tastes:'Rock, Funk'})
const {room}=(await together('create',{title:'Mar'})).active
const song={id:'123456789ab',title:'Sol',artist:'Mar'}
const entry=(await together('add',{room,track:song})).active.tracks[0].entry
await actingAs(userB)
await assert.rejects(()=>poll(other,tablet,'play'))
await assert.rejects(()=>together('view',{room}))
await assert.rejects(()=>db.query('select * from oceans_private.circles'))
assert.equal((await together('follow',{alias:'lucas'})).people[0].following,true)
assert.equal((await together('join',{room})).active.members,2)
await assert.rejects(()=>together('remove',{room,entry}))
await assert.rejects(()=>together('live',{room,track:song,ms:1200,playing:true}))
assert.equal((await together('add',{room,track:song})).active.tracks.length,2)
await actingAs(userA)
await together('live',{room,track:song,ms:1200,playing:true})
await actingAs(userB)
assert.equal((await together('view',{room})).active.live.ms,1200)
await together('leave',{room})
await assert.rejects(()=>together('view',{room}))
await actingAs(userA)
await together('hide')
await together('leave',{room})
await actingAs(userB)
assert.deepEqual((await together('browse')).people,[])
await assert.rejects(()=>together('join',{room}))
await db.close()
console.log("B2 OK")
