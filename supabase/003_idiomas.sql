-- =====================================================================
--  JASHFLOW · Avisos en varios idiomas
--  Ejecutar en Supabase > SQL Editor DESPUÉS de schema.sql.
--  Guarda los datos de cada aviso por separado para que la web y la app
--  lo muestren en el idioma de cada persona. No borra nada y se puede repetir.
-- =====================================================================

alter table public.notifications add column if not exists data jsonb;

create or replace function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = '' as $$
declare first_user boolean;
begin
  perform pg_advisory_xact_lock(727001);
  select not exists (select 1 from public.profiles) into first_user;
  insert into public.profiles (id, email, full_name, role, active)
  values (new.id, coalesce(new.email,''), left(coalesce(new.raw_user_meta_data->>'full_name',''), 80),
          case when first_user then 'admin' else 'member' end, first_user);
  if not first_user then
    insert into public.notifications (user_id, type, message, data)
    select id, 'user_pending', coalesce(new.email,'Un usuario') || ' quiere acceder. Apruébalo en Personas.',
           jsonb_build_object('actor', coalesce(new.email,'?'))
    from public.profiles where role = 'admin' and active;
  end if;
  return new;
end $$;

create or replace function public.task_notify() returns trigger
language plpgsql security definer set search_path = '' as $$
declare actor text := public.display_name(auth.uid());
        target uuid; kind text; msg text; changed boolean := false;
begin
  if new.created_by is null or new.created_by = new.owner_id then return null; end if;
  if tg_op = 'INSERT' then
    if new.request_status = 'pending' then
      target := new.owner_id; kind := 'task_request';
      msg := actor || ' te propone: ' || new.title
             || coalesce(' (vence el ' || to_char(new.due_date,'DD/MM/YYYY') || ')', '');
    end if;
  elsif auth.uid() = new.owner_id then
    target := new.created_by;
    if old.request_status <> new.request_status and new.request_status = 'accepted' then
      kind := 'task_accepted';
      changed := (old.title, old.description, old.due_date, old.due_time, old.priority)
                 is distinct from (new.title, new.description, new.due_date, new.due_time, new.priority);
      msg := actor || case when changed then ' ha aceptado con cambios: ' else ' ha aceptado: ' end || new.title;
    elsif old.request_status <> new.request_status and new.request_status = 'rejected' then
      kind := 'task_rejected';
      msg := actor || ' ha rechazado: ' || new.title
             || case when new.response_note <> '' then ' — ' || new.response_note else '' end;
    elsif old.status = 'open' and new.status = 'done' then
      kind := 'task_done'; msg := actor || ' ha completado: ' || new.title;
    elsif (old.title, old.due_date, old.due_time) is distinct from (new.title, new.due_date, new.due_time) then
      kind := 'task_modified'; msg := actor || ' ha modificado: ' || new.title;
    end if;
  elsif auth.uid() = new.created_by then
    target := new.owner_id; kind := 'task_modified'; msg := actor || ' ha cambiado su solicitud: ' || new.title;
  end if;
  if kind is not null then
    insert into public.notifications (user_id, type, task_id, message, data)
    values (target, kind, new.id, msg, jsonb_strip_nulls(jsonb_build_object(
      'actor', actor, 'title', new.title, 'changed', changed,
      'due', case when kind = 'task_request' then new.due_date end,
      'note', case when kind = 'task_rejected' then nullif(new.response_note, '') end)));
  end if;
  return null;
end $$;

create or replace function public.comment_notify() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  insert into public.notifications (user_id, type, task_id, message, data)
  select u, 'comment', t.id, public.display_name(new.author_id) || ' ha comentado en: ' || t.title,
         jsonb_build_object('actor', public.display_name(new.author_id), 'title', t.title)
  from public.tasks t cross join lateral (select distinct x as u from unnest(array[t.owner_id, t.created_by]) x) s
  where t.id = new.task_id and u is not null and u is distinct from new.author_id;
  return null;
end $$;
