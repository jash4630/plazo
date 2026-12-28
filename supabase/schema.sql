-- =====================================================================
--  PLAZO · Esquema completo de la base de datos
--  Ejecutar UNA vez en Supabase > SQL Editor > New query > Run.
--  La seguridad vive aquí: aunque alguien manipule la web o la app,
--  la base de datos solo le entrega y le deja cambiar lo que le toca.
-- =====================================================================

-- ---------- 1. TABLAS ------------------------------------------------

-- Una ficha por usuario. "active" = aprobado por un administrador.
create table public.profiles (
  id         uuid primary key references auth.users(id) on delete cascade,
  email      text not null,
  full_name  text not null default '' check (char_length(full_name) <= 80),
  role       text not null default 'member' check (role in ('admin','member','guest')),
  active     boolean not null default false,
  created_at timestamptz not null default now()
);

-- "owner_id" autoriza a "grantee_id" a asignarle tareas.
create table public.assign_permissions (
  owner_id   uuid not null references public.profiles(id) on delete cascade,
  grantee_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (owner_id, grantee_id),
  check (owner_id <> grantee_id)
);

create table public.tasks (
  id                  uuid primary key default gen_random_uuid(),
  owner_id            uuid not null references public.profiles(id) on delete cascade,
  created_by          uuid references public.profiles(id) on delete set null,
  title               text not null check (char_length(btrim(title)) between 1 and 200),
  description         text not null default '' check (char_length(description) <= 10000),
  category            text not null default '' check (char_length(category) <= 40),
  priority            smallint not null default 2 check (priority between 1 and 4), -- 1 baja … 4 urgente
  due_date            date,
  due_time            time,
  status              text not null default 'open' check (status in ('open','done')),
  request_status      text not null default 'accepted' check (request_status in ('pending','accepted','rejected')),
  response_note       text not null default '' check (char_length(response_note) <= 1000),
  recurrence          text not null default 'none' check (recurrence in ('none','daily','weekly','monthly','yearly')),
  recurrence_interval smallint not null default 1 check (recurrence_interval between 1 and 365),
  recurrence_until    date,
  recurrence_anchor   date,   -- fecha original: evita que "día 31" acabe siendo "día 28"
  next_id             uuid references public.tasks(id) on delete set null,
  completed_at        timestamptz,
  created_at          timestamptz not null default now(),
  updated_at          timestamptz not null default now(),
  check (recurrence = 'none' or due_date is not null)
);
create index tasks_owner_idx   on public.tasks (owner_id, status, due_date);
create index tasks_creator_idx on public.tasks (created_by);

create table public.comments (
  id         uuid primary key default gen_random_uuid(),
  task_id    uuid not null references public.tasks(id) on delete cascade,
  author_id  uuid default auth.uid() references public.profiles(id) on delete set null,
  body       text not null check (char_length(btrim(body)) between 1 and 4000),
  created_at timestamptz not null default now()
);
create index comments_task_idx on public.comments (task_id, created_at);

create table public.attachments (
  id          uuid primary key default gen_random_uuid(),
  task_id     uuid not null references public.tasks(id) on delete cascade,
  uploader_id uuid default auth.uid() references public.profiles(id) on delete set null,
  name        text not null check (char_length(name) between 1 and 255),
  path        text not null unique,
  size        bigint not null check (size between 0 and 10485760),
  mime        text not null default 'application/octet-stream',
  created_at  timestamptz not null default now(),
  check (path like task_id::text || '/%')
);
create index attachments_task_idx on public.attachments (task_id);

create table public.notifications (
  id         uuid primary key default gen_random_uuid(),
  user_id    uuid not null references public.profiles(id) on delete cascade,
  type       text not null,
  task_id    uuid references public.tasks(id) on delete cascade,
  message    text not null,
  read_at    timestamptz,
  created_at timestamptz not null default now()
);
create index notifications_user_idx on public.notifications (user_id, created_at desc);

-- ---------- 2. FUNCIONES DE APOYO ------------------------------------

create function public.is_active() returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.profiles where id = auth.uid() and active);
$$;

create function public.is_admin() returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.profiles where id = auth.uid() and active and role = 'admin');
$$;

-- ¿Puede el usuario actual crear una tarea en la lista de "target"?
create function public.can_assign_to(target uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.profiles
                 where id = auth.uid() and active and role in ('admin','member'))
     and (target = auth.uid()
          or exists (select 1 from public.assign_permissions a
                     join public.profiles p on p.id = a.owner_id and p.active
                     where a.owner_id = target and a.grantee_id = auth.uid()));
$$;

create function public.display_name(uid uuid) returns text
language sql stable security definer set search_path = '' as $$
  select coalesce((select coalesce(nullif(full_name,''), email) from public.profiles where id = uid), 'Alguien');
$$;

-- ---------- 3. AUTOMATISMOS (TRIGGERS) -------------------------------

-- Alta de usuario: el primero es administrador; el resto espera aprobación.
create function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = '' as $$
declare first_user boolean;
begin
  perform pg_advisory_xact_lock(727001);
  select not exists (select 1 from public.profiles) into first_user;
  insert into public.profiles (id, email, full_name, role, active)
  values (new.id, coalesce(new.email,''), left(coalesce(new.raw_user_meta_data->>'full_name',''), 80),
          case when first_user then 'admin' else 'member' end, first_user);
  if not first_user then
    insert into public.notifications (user_id, type, message)
    select id, 'user_pending', coalesce(new.email,'Un usuario') || ' quiere acceder. Apruébalo en Personas.'
    from public.profiles where role = 'admin' and active;
  end if;
  return new;
end $$;
create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.handle_new_user();

-- Solo un administrador cambia roles y accesos, y siempre queda al menos uno.
create function public.guard_profile() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  if (new.role, new.active) is distinct from (old.role, old.active) then
    if auth.uid() is not null and not public.is_admin() then
      raise exception 'Solo un administrador puede cambiar roles o accesos';
    end if;
    perform pg_advisory_xact_lock(727001);
    if old.role = 'admin' and old.active and not (new.role = 'admin' and new.active)
       and not exists (select 1 from public.profiles where role = 'admin' and active and id <> old.id) then
      raise exception 'Debe quedar al menos un administrador activo';
    end if;
  end if;
  return new;
end $$;
create trigger profiles_guard before update on public.profiles
  for each row execute function public.guard_profile();

-- Creación: si la tarea es para otra persona, nace como solicitud pendiente.
create function public.task_before_insert() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is not null and new.created_by = auth.uid() then
    new.request_status := case when new.owner_id = new.created_by then 'accepted' else 'pending' end;
    new.status := 'open';
    new.completed_at := null;
    new.next_id := null;
    new.response_note := '';
    new.recurrence_anchor := new.due_date;
    new.created_at := now();
  end if;
  new.updated_at := now();
  return new;
end $$;
create trigger tasks_before_insert before insert on public.tasks
  for each row execute function public.task_before_insert();

-- Modificación: reglas de quién cambia qué, y siguiente repetición.
create function public.task_before_update() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := auth.uid();
  step interval;
  k int := 0;
  next_due date;
  created uuid;
begin
  if uid is not null and pg_trigger_depth() = 1 then
    if (new.id, new.owner_id, new.created_by, new.created_at, new.next_id)
       is distinct from (old.id, old.owner_id, old.created_by, old.created_at, old.next_id) then
      raise exception 'No se puede cambiar el responsable ni el origen de una tarea';
    end if;
    if uid <> old.owner_id then
      -- Quien asigna solo puede corregir la solicitud mientras no haya respuesta.
      if old.request_status <> 'pending' then
        raise exception 'La solicitud ya fue respondida; solo su destinatario puede cambiarla';
      end if;
      if (new.status, new.request_status, new.response_note)
         is distinct from (old.status, old.request_status, old.response_note) then
        raise exception 'Solo el destinatario puede responder o completar la tarea';
      end if;
    elsif new.request_status <> old.request_status
      and (new.request_status = 'pending' or old.request_status = 'accepted') then
      raise exception 'Cambio de estado no permitido';
    end if;
  end if;

  if new.status = 'done' and new.request_status <> 'accepted' then
    raise exception 'Acepta la solicitud antes de completarla';
  end if;

  if new.due_date is distinct from old.due_date or new.recurrence <> old.recurrence
     or new.recurrence_interval <> old.recurrence_interval then
    new.recurrence_anchor := new.due_date;
  else
    new.recurrence_anchor := old.recurrence_anchor;
  end if;

  if new.status = 'done' and old.status = 'open' then
    new.completed_at := now();
    if new.recurrence <> 'none' and new.next_id is null then
      step := case new.recurrence when 'daily' then interval '1 day' when 'weekly' then interval '7 days'
                                  when 'monthly' then interval '1 month' else interval '1 year' end;
      -- Primera fecha de la serie posterior al vencimiento y no anterior a hoy.
      loop
        k := k + 1;
        next_due := (new.recurrence_anchor + step * (k * new.recurrence_interval))::date;
        exit when next_due > new.due_date and next_due >= current_date;
      end loop;
      if new.recurrence_until is null or next_due <= new.recurrence_until then
        insert into public.tasks (owner_id, created_by, title, description, category, priority, due_date, due_time,
                                  recurrence, recurrence_interval, recurrence_until, recurrence_anchor)
        values (new.owner_id, new.created_by, new.title, new.description, new.category, new.priority, next_due, new.due_time,
                new.recurrence, new.recurrence_interval, new.recurrence_until, new.recurrence_anchor)
        returning id into created;
        -- El alta normal reinicia el ancla y el estado: se restauran.
        update public.tasks set recurrence_anchor = new.recurrence_anchor, request_status = 'accepted' where id = created;
        new.next_id := created;
      end if;
    end if;
  elsif new.status = 'open' then
    new.completed_at := null;
  else
    new.completed_at := old.completed_at;
  end if;
  new.updated_at := now();
  return new;
end $$;
create trigger tasks_before_update before update on public.tasks
  for each row execute function public.task_before_update();

-- Avisos entre quien asigna y quien recibe.
create function public.task_notify() returns trigger
language plpgsql security definer set search_path = '' as $$
declare actor text := public.display_name(auth.uid());
        target uuid; kind text; msg text;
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
      msg := actor || case when (old.title, old.description, old.due_date, old.due_time, old.priority)
                       is distinct from (new.title, new.description, new.due_date, new.due_time, new.priority)
                  then ' ha aceptado con cambios: ' else ' ha aceptado: ' end || new.title;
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
    insert into public.notifications (user_id, type, task_id, message) values (target, kind, new.id, msg);
  end if;
  return null;
end $$;
create trigger tasks_notify after insert or update on public.tasks
  for each row execute function public.task_notify();

create function public.comment_notify() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  insert into public.notifications (user_id, type, task_id, message)
  select u, 'comment', t.id, public.display_name(new.author_id) || ' ha comentado en: ' || t.title
  from public.tasks t cross join lateral (select distinct x as u from unnest(array[t.owner_id, t.created_by]) x) s
  where t.id = new.task_id and u is not null and u is distinct from new.author_id;
  return null;
end $$;
create trigger comments_notify after insert on public.comments
  for each row execute function public.comment_notify();

-- ---------- 4. SEGURIDAD POR FILAS (RLS) -----------------------------

alter table public.profiles           enable row level security;
alter table public.assign_permissions enable row level security;
alter table public.tasks              enable row level security;
alter table public.comments           enable row level security;
alter table public.attachments        enable row level security;
alter table public.notifications      enable row level security;

create policy "ver perfiles" on public.profiles for select to authenticated
  using (id = (select auth.uid()) or (select public.is_admin()) or (active and (select public.is_active())));
create policy "editar perfil" on public.profiles for update to authenticated
  using (id = (select auth.uid()) or (select public.is_admin()))
  with check (id = (select auth.uid()) or (select public.is_admin()));

create policy "ver autorizaciones" on public.assign_permissions for select to authenticated
  using ((select public.is_active()) and (select auth.uid()) in (owner_id, grantee_id));
create policy "autorizar" on public.assign_permissions for insert to authenticated
  with check ((select public.is_active()) and owner_id = (select auth.uid()));
create policy "desautorizar" on public.assign_permissions for delete to authenticated
  using ((select public.is_active()) and owner_id = (select auth.uid()));

create policy "ver tareas" on public.tasks for select to authenticated
  using ((select public.is_active()) and (select auth.uid()) in (owner_id, created_by));
create policy "crear tareas" on public.tasks for insert to authenticated
  with check (created_by = (select auth.uid()) and public.can_assign_to(owner_id));
create policy "editar tareas" on public.tasks for update to authenticated
  using ((select public.is_active()) and (select auth.uid()) in (owner_id, created_by))
  with check ((select auth.uid()) in (owner_id, created_by));
create policy "borrar tareas" on public.tasks for delete to authenticated
  using ((select public.is_active()) and (owner_id = (select auth.uid())
         or (created_by = (select auth.uid()) and request_status <> 'accepted')));

-- Las subconsultas a tasks respetan la política "ver tareas".
create policy "ver comentarios" on public.comments for select to authenticated
  using (exists (select 1 from public.tasks t where t.id = task_id));
create policy "comentar" on public.comments for insert to authenticated
  with check (author_id = (select auth.uid()) and exists (select 1 from public.tasks t where t.id = task_id));
create policy "borrar comentario propio" on public.comments for delete to authenticated
  using ((select public.is_active()) and author_id = (select auth.uid()));

create policy "ver adjuntos" on public.attachments for select to authenticated
  using (exists (select 1 from public.tasks t where t.id = task_id));
create policy "adjuntar" on public.attachments for insert to authenticated
  with check (uploader_id = (select auth.uid()) and exists (select 1 from public.tasks t where t.id = task_id));
create policy "borrar adjuntos" on public.attachments for delete to authenticated
  using (exists (select 1 from public.tasks t where t.id = task_id
                 and (uploader_id = (select auth.uid()) or t.owner_id = (select auth.uid()))));

create policy "ver avisos" on public.notifications for select to authenticated
  using (user_id = (select auth.uid()));
create policy "marcar avisos" on public.notifications for update to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

-- Permisos de tabla explícitos: sin sesión no se accede a nada.
revoke all on public.profiles, public.assign_permissions, public.tasks,
              public.comments, public.attachments, public.notifications from anon, authenticated;
grant select on public.profiles, public.assign_permissions, public.tasks,
                public.comments, public.attachments, public.notifications to authenticated;
grant update (full_name, role, active) on public.profiles to authenticated;
grant insert, delete on public.assign_permissions, public.comments, public.attachments to authenticated;
grant insert, update, delete on public.tasks to authenticated;
grant update (read_at) on public.notifications to authenticated;

revoke execute on function public.is_active(), public.is_admin(), public.can_assign_to(uuid), public.display_name(uuid),
  public.handle_new_user(), public.guard_profile(), public.task_before_insert(), public.task_before_update(),
  public.task_notify(), public.comment_notify() from public, anon, authenticated;
grant execute on function public.is_active(), public.is_admin(), public.can_assign_to(uuid) to authenticated;

-- ---------- 5. ARCHIVOS ADJUNTOS (privados, máx. 10 MB) --------------

insert into storage.buckets (id, name, public, file_size_limit)
values ('adjuntos', 'adjuntos', false, 10485760);

create policy "plazo leer archivos" on storage.objects for select to authenticated
  using (bucket_id = 'adjuntos' and exists
         (select 1 from public.tasks t where t.id::text = (storage.foldername(name))[1]));
create policy "plazo subir archivos" on storage.objects for insert to authenticated
  with check (bucket_id = 'adjuntos' and exists
         (select 1 from public.tasks t where t.id::text = (storage.foldername(name))[1]));
create policy "plazo borrar archivos" on storage.objects for delete to authenticated
  using (bucket_id = 'adjuntos' and exists
         (select 1 from public.tasks t where t.id::text = (storage.foldername(name))[1]
          and (objects.owner_id = (select auth.uid())::text or t.owner_id = (select auth.uid()))));

-- ---------- 6. SINCRONIZACIÓN EN TIEMPO REAL -------------------------

alter publication supabase_realtime add table public.tasks, public.comments, public.attachments,
  public.notifications, public.profiles, public.assign_permissions;
