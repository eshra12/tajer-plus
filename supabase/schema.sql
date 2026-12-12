-- Tajer Plus initial multi-tenant database schema.
-- Run in Supabase SQL Editor. Keep service_role key on trusted server only.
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
 role text not null check(role in ('owner','manager','cashier','stock','accountant','staff')),
 active boolean not null default true,
 created_at timestamptz not null default now(),
 unique(business_id,user_id)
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
 name text not null, barcode text,
 purchase_price numeric(14,2) not null default 0 check(purchase_price>=0),
 sale_price numeric(14,2) not null default 0 check(sale_price>=0),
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
 amount numeric(14,2) not null check(amount>0),
 note text, expense_date date not null default current_date,
 created_at timestamptz not null default now()
);
create table if not exists public.sales (
 id uuid primary key default gen_random_uuid(),
 business_id uuid not null references public.businesses(id) on delete cascade,
 branch_id uuid references public.branches(id) on delete set null,
 created_by uuid not null references auth.users(id),
 total numeric(14,2) not null check(total>=0),
 discount numeric(14,2) not null default 0,
 payment_method text not null default 'cash',
 created_at timestamptz not null default now()
);
create table if not exists public.sale_items (
 id uuid primary key default gen_random_uuid(),
 sale_id uuid not null references public.sales(id) on delete cascade,
 product_id uuid references public.products(id) on delete set null,
 product_name text not null,
 quantity numeric(14,3) not null check(quantity>0),
 unit_price numeric(14,2) not null check(unit_price>=0),
 cost_price numeric(14,2) not null default 0
);
create table if not exists public.customers (
 id uuid primary key default gen_random_uuid(),
 business_id uuid not null references public.businesses(id) on delete cascade,
 name text not null, phone text, balance numeric(14,2) not null default 0,
 created_at timestamptz not null default now()
);
create table if not exists public.suppliers (
 id uuid primary key default gen_random_uuid(),
 business_id uuid not null references public.businesses(id) on delete cascade,
 name text not null, phone text, balance numeric(14,2) not null default 0,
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
create index if not exists memberships_user_idx on public.memberships(user_id,business_id);
create index if not exists products_business_idx on public.products(business_id);
create index if not exists expenses_business_date_idx on public.expenses(business_id,expense_date);
create index if not exists sales_business_date_idx on public.sales(business_id,created_at);

create or replace function public.is_business_member(target uuid)
returns boolean language sql stable security definer set search_path=public
as $$ select exists(select 1 from public.memberships m where m.business_id=target and m.user_id=auth.uid() and m.active); $$;
create or replace function public.is_business_manager(target uuid)
returns boolean language sql stable security definer set search_path=public
as $$ select exists(select 1 from public.memberships m where m.business_id=target and m.user_id=auth.uid() and m.active and m.role in ('owner','manager')); $$;

alter table public.profiles enable row level security;
alter table public.businesses enable row level security;
alter table public.memberships enable row level security;
alter table public.branches enable row level security;
alter table public.products enable row level security;
alter table public.expenses enable row level security;
alter table public.sales enable row level security;
alter table public.sale_items enable row level security;
alter table public.customers enable row level security;
alter table public.suppliers enable row level security;
alter table public.app_releases enable row level security;

create policy "profile own select" on public.profiles for select to authenticated using(id=auth.uid());
create policy "profile own insert" on public.profiles for insert to authenticated with check(id=auth.uid());
create policy "profile own update" on public.profiles for update to authenticated using(id=auth.uid()) with check(id=auth.uid());
create policy "membership visible" on public.memberships for select to authenticated using(user_id=auth.uid() or public.is_business_member(business_id));
create policy "business member select" on public.businesses for select to authenticated using(public.is_business_member(id));
create policy "business creator insert" on public.businesses for insert to authenticated with check(created_by=auth.uid());
create policy "business manager update" on public.businesses for update to authenticated using(public.is_business_manager(id)) with check(public.is_business_manager(id));
create policy "branches member read" on public.branches for select to authenticated using(public.is_business_member(business_id));
create policy "branches manager all" on public.branches for all to authenticated using(public.is_business_manager(business_id)) with check(public.is_business_manager(business_id));
create policy "products member read" on public.products for select to authenticated using(public.is_business_member(business_id));
create policy "products manager all" on public.products for all to authenticated using(public.is_business_manager(business_id)) with check(public.is_business_manager(business_id));
create policy "expenses member read" on public.expenses for select to authenticated using(public.is_business_member(business_id));
create policy "expenses manager all" on public.expenses for all to authenticated using(public.is_business_manager(business_id)) with check(public.is_business_manager(business_id));
create policy "sales member read" on public.sales for select to authenticated using(public.is_business_member(business_id));
create policy "sales member insert" on public.sales for insert to authenticated with check(public.is_business_member(business_id) and created_by=auth.uid());
create policy "sale items read" on public.sale_items for select to authenticated using(exists(select 1 from public.sales s where s.id=sale_id and public.is_business_member(s.business_id)));
create policy "sale items insert" on public.sale_items for insert to authenticated with check(exists(select 1 from public.sales s where s.id=sale_id and public.is_business_member(s.business_id)));
create policy "customers member read" on public.customers for select to authenticated using(public.is_business_member(business_id));
create policy "customers manager all" on public.customers for all to authenticated using(public.is_business_manager(business_id)) with check(public.is_business_manager(business_id));
create policy "suppliers member read" on public.suppliers for select to authenticated using(public.is_business_member(business_id));
create policy "suppliers manager all" on public.suppliers for all to authenticated using(public.is_business_manager(business_id)) with check(public.is_business_manager(business_id));
create policy "active releases public read" on public.app_releases for select to anon,authenticated using(active=true);

-- SECURITY TODO BEFORE PRODUCTION:
-- Add secure server-side invitation/member management, owner-only role protections,
-- super-admin authorization using trusted app_metadata/custom claims, and update signing checks.
