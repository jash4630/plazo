-- =====================================================================
--  PLAZO · Notificaciones inmediatas (guía, fase 5)
--  Ejecutar en Supabase > SQL Editor DESPUÉS de schema.sql.
--  Cambia solo la dirección de la línea marcada con <<<.
--  Se puede volver a ejecutar sin perder datos.
-- =====================================================================

create extension if not exists pg_net;

-- Un registro por móvil con la sesión iniciada.
create table if not exists public.device_tokens (
  token      text primary key check (char_length(token) between 20 and 4096),
  user_id    uuid not null references public.profiles(id) on delete cascade,
  updated_at timestamptz not null default now()
);
create index if not exists device_tokens_user_idx on public.device_tokens (user_id);

-- Nadie lee ni escribe esta tabla directamente: solo la función siguiente y el servidor.
alter table public.device_tokens enable row level security;
revoke all on public.device_tokens from anon, authenticated;
grant select, delete on public.device_tokens to service_role;

-- La app registra su móvil. Si otra persona usaba ese móvil, pasa al usuario actual.
create or replace function public.register_device(device_token text) returns void
language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null then raise exception 'Inicia sesión para registrar el móvil'; end if;
  insert into public.device_tokens (token, user_id) values (device_token, auth.uid())
  on conflict (token) do update set user_id = excluded.user_id, updated_at = now();
end $$;
revoke execute on function public.register_device(text) from public, anon;
grant execute on function public.register_device(text) to authenticated;

-- Dirección de la función y contraseña interna, guardadas cifradas en Supabase Vault.
do $$
declare
  url text := 'https://TU-PROYECTO.supabase.co/functions/v1/push';  -- <<< cambia TU-PROYECTO
  old_id uuid;
begin
  if url like '%TU-PROYECTO%' then
    raise exception 'Cambia TU-PROYECTO por la dirección de tu proyecto en la línea marcada con <<<';
  end if;
  select id into old_id from vault.secrets where name = 'push_url';
  if old_id is null then perform vault.create_secret(url, 'push_url');
  else perform vault.update_secret(old_id, url); end if;
  if not exists (select 1 from vault.secrets where name = 'push_secret') then
    perform vault.create_secret(replace(gen_random_uuid()::text || gen_random_uuid()::text, '-', ''), 'push_secret');
  end if;
end $$;

-- Cada aviso nuevo despierta los móviles de su destinatario.
-- No se envía el texto: el móvil lo descarga de Supabase, así Google no ve tus tareas.
create or replace function public.push_notice() returns trigger
language plpgsql security definer set search_path = '' as $$
declare tokens jsonb; url text; secret text;
begin
  select jsonb_agg(token) into tokens from public.device_tokens where user_id = new.user_id;
  if tokens is null then return null; end if;
  select decrypted_secret into url from vault.decrypted_secrets where name = 'push_url';
  select decrypted_secret into secret from vault.decrypted_secrets where name = 'push_secret';
  perform net.http_post(
    url := url,
    body := jsonb_build_object('tokens', tokens),
    headers := jsonb_build_object('Content-Type', 'application/json', 'x-push-secret', secret),
    timeout_milliseconds := 10000
  );
  return null;
exception when others then
  raise warning 'No se pudo enviar la notificación: %', sqlerrm; -- nunca bloquea el cambio de la tarea
  return null;
end $$;
revoke execute on function public.push_notice() from public, anon, authenticated;

drop trigger if exists notifications_push on public.notifications;
create trigger notifications_push after insert on public.notifications
  for each row execute function public.push_notice();

-- Resultado: copia este valor como secreto PUSH_SECRET de la función "push".
select decrypted_secret as "PUSH_SECRET" from vault.decrypted_secrets where name = 'push_secret';
