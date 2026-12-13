-- Tajer Plus 1.8.0 additive migration. Safe to run on the existing project.
create table if not exists public.app_messages (
  id uuid primary key default gen_random_uuid(),
  recipient_user_id uuid references auth.users(id) on delete cascade,
  title text not null check (char_length(title) between 1 and 160),
  body text not null check (char_length(body) between 1 and 5000),
  message_type text not null default 'info' check (message_type in ('info','success','warning','important')),
  created_by uuid references auth.users(id),
  created_at timestamptz not null default now()
);
create table if not exists public.app_message_reads (
  message_id uuid not null references public.app_messages(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  read_at timestamptz not null default now(),
  primary key (message_id,user_id)
);
create index if not exists idx_app_messages_recipient_created on public.app_messages(recipient_user_id,created_at desc);
create index if not exists idx_app_message_reads_user on public.app_message_reads(user_id,read_at desc);
alter table public.app_messages enable row level security;
alter table public.app_message_reads enable row level security;
drop policy if exists "users read own and broadcast messages" on public.app_messages;
create policy "users read own and broadcast messages" on public.app_messages
 for select to authenticated using (recipient_user_id is null or recipient_user_id = auth.uid());
drop policy if exists "users read own message receipts" on public.app_message_reads;
create policy "users read own message receipts" on public.app_message_reads
 for select to authenticated using (user_id = auth.uid());
drop policy if exists "users mark own messages read" on public.app_message_reads;
create policy "users mark own messages read" on public.app_message_reads
 for insert to authenticated with check (user_id = auth.uid() and exists (
   select 1 from public.app_messages m where m.id = message_id
   and (m.recipient_user_id is null or m.recipient_user_id = auth.uid())
 ));
-- Admin writes are performed only by the authenticated, role-checked Edge Function.
