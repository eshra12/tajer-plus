-- Tajer Plus initial multi-tenant schema.
-- Run in Supabase SQL Editor. Never put the service_role key in the Android app.

create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  full_name text not null default '',
  phone text,
  created_at timestamptz not null default now()
);

create table if not exists public.businesses (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  business_type text not null default 'general',
  created_by uuid not null references auth.users(id),
  created_at timestamptz not null default now()
);

create table if not exists public.memberships (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references public.businesses(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  role text not null check (role in ('owner','manager','cashier','stock','accountant','staff')),
  active boolean not null default true,
  created_at timestamptz not null default now(),
  unique (business_id, user_id)
);

create table if not exists public.branches (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references public.businesses(id) on delete cascade,
  name text not null,
  address text,
  created_at timestamptz not null default now()
);

create table if not exists public.products (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references public.businesses(id) on delete cascade,
  branch_id uuid references public.branches(id) on delete set null,
  name text not null,
  barcode text,
  purchase_price numeric(14,2) not null default 0 check (purchase_price >= 0),
  sale_price numeric(14,2) not null default 0 check (sale_price >= 0),
  quantity numeric(14,3) not null default 0,
  low_stock_limit numeric(14,3) not null default 0,
  created_at timestamptz not null default now()
);

create table if not exists public.expenses (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references public.businesses(id) on delete cascade,
  branch_id uuid references public.branches(id) on delete set null,
  created_by uuid not null references auth.users(id),
  category text not null,
  amount numeric(14,2) not null check (amount > 0),
  note text,
  expense_date date not null default current_date,
  created_at timestamptz not null default now()
);

create table if not exists public.app_releases (
  id uuid primary key default gen_random_uuid(),
  version_code integer not null unique,
  version_name text not null,
  apk_url text not null,
  release_notes text not null default '',
  force_update boolean not null default false,
  active boolean not null default true,
  created_at timestamptz not null default now()
);

create index if not exists idx_memberships_user on public.memberships(user_id, business_id);
create index if not exists idx_products_business on public.products(business_id);
create index if not exists idx_expenses_business_date on public.expenses(business_id, expense_date);

create or replace function public.is_business_member(target_business uuid)
returns boolean language sql stable security definer set search_path = public
as $$
  select exists (
    select 1 from public.memberships m
    where m.business_id = target_business
      and m.user_id = auth.uid()
      and m.active = true
  );
$$;

create or replace function public.is_business_manager(target_business uuid)
returns boolean language sql stable security definer set search_path = public
as $$
  select exists (
    select 1 from public.memberships m
    where m.business_id = target_business
      and m.user_id = auth.uid()
      and m.active = true
      and m.role in ('owner','manager')
  );
$$;

alter table public.profiles enable row level security;
alter table public.businesses enable row level security;
alter table public.memberships enable row level security;
alter table public.branches enable row level security;
alter table public.products enable row level security;
alter table public.expenses enable row level security;
alter table public.app_releases enable row level security;

create policy "profile read own" on public.profiles for select to authenticated using (id = auth.uid());
create policy "profile insert own" on public.profiles for insert to authenticated with check (id = auth.uid());
create policy "profile update own" on public.profiles for update to authenticated using (id = auth.uid()) with check (id = auth.uid());

create policy "members read business" on public.memberships for select to authenticated
using (user_id = auth.uid() or public.is_business_member(business_id));
create policy "business read member" on public.businesses for select to authenticated
using (public.is_business_member(id));
create policy "business create own" on public.businesses for insert to authenticated
with check (created_by = auth.uid());
create policy "business update manager" on public.businesses for update to authenticated
using (public.is_business_manager(id)) with check (public.is_business_manager(id));

create policy "branches member read" on public.branches for select to authenticated
using (public.is_business_member(business_id));
create policy "branches manager write" on public.branches for all to authenticated
using (public.is_business_manager(business_id)) with check (public.is_business_manager(business_id));

create policy "products member read" on public.products for select to authenticated
using (public.is_business_member(business_id));
create policy "products manager write" on public.products for all to authenticated
using (public.is_business_manager(business_id)) with check (public.is_business_manager(business_id));

create policy "expenses member read" on public.expenses for select to authenticated
using (public.is_business_member(business_id));
create policy "expenses manager write" on public.expenses for all to authenticated
using (public.is_business_manager(business_id)) with check (public.is_business_manager(business_id));

create policy "active app releases readable" on public.app_releases for select to anon, authenticated
using (active = true);

-- Super-admin access is intentionally NOT granted by a client-editable profile field.
-- Set app_metadata.role = 'super_admin' only from a trusted server using the Supabase service role.
-- Keep service_role secret off-device. Admin policies/API will be added in the secure admin phase.


-- Subscription management (admin writes are performed only by the Edge Function).
create table if not exists public.subscription_plans (
  code text primary key,
  name_ar text not null,
  name_en text not null,
  duration_days integer not null check (duration_days > 0),
  price numeric(12,2) not null default 0 check (price >= 0),
  active boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.subscriptions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  plan_code text not null references public.subscription_plans(code),
  status text not null default 'active' check (status in ('active','expired','cancelled')),
  starts_at timestamptz not null default now(),
  ends_at timestamptz not null,
  note text,
  created_by uuid references auth.users(id),
  created_at timestamptz not null default now()
);
create index if not exists idx_subscriptions_user_end on public.subscriptions(user_id, ends_at desc);
alter table public.subscription_plans enable row level security;
alter table public.subscriptions enable row level security;
drop policy if exists "active plans readable" on public.subscription_plans;
create policy "active plans readable" on public.subscription_plans for select to anon, authenticated using (active = true);
drop policy if exists "users read own subscriptions" on public.subscriptions;
create policy "users read own subscriptions" on public.subscriptions for select to authenticated using (user_id = auth.uid());
-- No client INSERT/UPDATE/DELETE policies by design. The Edge Function uses service role
-- only after validating app_metadata.role = 'super_admin'.
insert into public.subscription_plans(code,name_ar,name_en,duration_days,price)
values ('free','مجاني','Free',30,0),('monthly','شهري','Monthly',30,99),('quarterly','ربع سنوي','Quarterly',90,249),('yearly','سنوي','Yearly',365,899)
on conflict (code) do nothing;
