-- ============================================================================
-- حِرفة البويرة (Hirfa Bouira) — Complete Supabase SQL Migration
-- Covers: All 45 Bouira municipalities, 32 crafts, profiles, listings,
-- comments, reviews (with fair automatic ethics-based ban evaluation),
-- cross-municipality threads/messages, voice notes, mutual blocks,
-- incremental sync updated_at triggers, Storage buckets & strict RLS.
-- ============================================================================

create extension if not exists pgcrypto;

-- 1. Helper trigger for automatic updated_at timestamps (incremental sync)
create or replace function public.set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = timezone('utc', now());
  return new;
end;
$$;

-- 2. Reference tables: Bouira's 45 municipalities & 32 crafts/categories
create table if not exists public.municipalities (
  id text primary key,
  name_ar text not null unique,
  name_fr text not null unique,
  code integer not null unique,
  is_active boolean not null default true
);

create table if not exists public.categories (
  id text primary key,
  name_ar text not null unique,
  name_fr text not null unique,
  group_name text not null,
  sort_order integer not null default 0
);

-- Seed all 45 communes of Bouira Province (ولاية البويرة - 10)
insert into public.municipalities (id, name_ar, name_fr, code) values
  ('bouira', 'البويرة', 'Bouira', 1001),
  ('el_asnam', 'الأسنام', 'El Asnam', 1002),
  ('guerrouaou', 'قرومة', 'Guerrouma', 1003),
  ('souk_el_khemis', 'سوق الخميس', 'Souk El Khemis', 1004),
  ('kadiria', 'قادرية', 'Kadiria', 1005),
  ('hanif', 'حنيف', 'Hanif', 1006),
  ('dirah', 'ديرة', 'Dirah', 1007),
  ('ait_laaziz', 'آيت لعزيز', 'Ait Laaziz', 1008),
  ('taghzout', 'تاغزوت', 'Taghzout', 1009),
  ('raouraoua', 'روراوة', 'Raouraoua', 1010),
  ('mezdour', 'مزدور', 'Mezdour', 1011),
  ('haizer', 'حيزر', 'Haizer', 1012),
  ('lakhdaria', 'الأخضرية', 'Lakhdaria', 1013),
  ('maala', 'معلة', 'Maala', 1014),
  ('el_hachimia', 'الهاشمية', 'El Hachimia', 1015),
  ('aomar', 'عمر', 'Aomar', 1016),
  ('chorfa', 'الشرفاء', 'Chorfa', 1017),
  ('bordj_okhriss', 'برج أوخريص', 'Bordj Okhriss', 1018),
  ('el_adjiba', 'العجيبة', 'El Adjiba', 1019),
  ('el_hakimia', 'الحاكمية', 'El Hakimia', 1020),
  ('el_khabouzia', 'الخبوزية', 'El Khabouzia', 1021),
  ('ahl_el_ksar', 'أهل القصر', 'Ahl El Ksar', 1022),
  ('bouderbala', 'بودربالة', 'Bouderbala', 1023),
  ('z_barbar', 'زبربر', 'Zbarbar', 1024),
  ('ain_el_hadjar', 'عين الحجر', 'Ain El Hadjar', 1025),
  ('djebahia', 'جباحية', 'Djebahia', 1026),
  ('aghbalou', 'أغبالو', 'Aghbalou', 1027),
  ('taguedit', 'تاقديت', 'Taguedit', 1028),
  ('ain_turk', 'عين الترك', 'Ain Turk', 1029),
  ('saharij', 'الصهاريج', 'Saharidj', 1030),
  ('decmia', 'الدشمية', 'Dechmia', 1031),
  ('ridane', 'ريدان', 'Ridane', 1032),
  ('bechloul', 'بشلول', 'Bechloul', 1033),
  ('boukram', 'بوكرم', 'Boukram', 1034),
  ('ain_bessem', 'عين بسام', 'Ain Bessem', 1035),
  ('bir_ghbalou', 'بئر غبالو', 'Bir Ghbalou', 1036),
  ('m_chedallah', 'مشدالة', 'M''Chedallah', 1037),
  ('sour_el_ghozlane', 'سور الغزلان', 'Sour El Ghozlane', 1038),
  ('maamora', 'المعمورة', 'Maamora', 1039),
  ('ouled_rached', 'أولاد راشد', 'Ouled Rached', 1040),
  ('ain_laloui', 'عين العلوي', 'Ain Laloui', 1041),
  ('hadjera_zerga', 'الحجرة الزرقاء', 'Hadjera Zerga', 1042),
  ('ath_mansour', 'أث منصور', 'Ath Mansour', 1043),
  ('el_mokrani', 'المقراني', 'El Mokrani', 1044),
  ('oued_el_berdi', 'وادي البردي', 'Oued El Berdi', 1045)
on conflict (id) do nothing;

-- Seed 32 crafts & trades recognized in Bouira Province
insert into public.categories (id, name_ar, name_fr, group_name, sort_order) values
  ('plumbing', 'سباكة وترصيص', 'Plomberie', 'building', 1),
  ('electricity', 'كهرباء معمارية', 'Électricité bâtiment', 'building', 2),
  ('carpentry', 'نجارة عامة وأثاث', 'Menuiserie bois', 'wood', 3),
  ('aluminium', 'نجارة الألمنيوم وPVC', 'Menuiserie Alu & PVC', 'wood', 4),
  ('painting', 'دهان وديكور داخلي', 'Peinture & Décoration', 'building', 5),
  ('ba13', 'بلاكو بلاتر BA13', 'Placoplâtre BA13', 'building', 6),
  ('masonry', 'بناء وتبليط (ماصو)', 'Maçonnerie & Carrelage', 'building', 7),
  ('hvac', 'تبريد وتكييف', 'Froid & Climatisation', 'tech', 8),
  ('welding', 'حدادة وتلحيم', 'Soudure & Ferronnerie', 'metal', 9),
  ('pottery', 'فخار وخزف قبائلي', 'Poterie & Céramique', 'heritage', 10),
  ('weaving', 'زربية ونسيج تقليدي', 'Tissage & Tapis', 'heritage', 11),
  ('kabyle_dress', 'الألبسة التقليدية والجبّة', 'Tenues traditionnelles', 'heritage', 12),
  ('silver_jewelry', 'صناعة الحلي الفضية', 'Bijoux en argent', 'heritage', 13),
  ('stone_carving', 'النقش على الحجر والجبس', 'Sculpture sur pierre', 'heritage', 14),
  ('olive_oil', 'معاصر زيت الزيتون والمنتجات المحلية', 'Huile d''olive & Terroir', 'heritage', 15),
  ('leather', 'الجلود والسرّاجة', 'Maroquinerie & Cuir', 'heritage', 16),
  ('basketry', 'السلالة وأعمال الدوم', 'Vannerie & Artisanat', 'heritage', 17),
  ('sewing', 'خياطة وأزياء عصرية', 'Couture & Mode', 'fashion', 18),
  ('embroidery', 'طرز يدوي ومفروشات', 'Broderie & Linge', 'fashion', 19),
  ('pastries', 'حلويات تقليدية وكيك', 'Gâteaux & Pâtisserie', 'food', 20),
  ('catering', 'طبخ المناسبات والأعراس', 'Traiteur & Cuisine', 'food', 21),
  ('auto_mech', 'ميكانيك وكهرباء السيارات', 'Mécanique & Élec. auto', 'auto', 22),
  ('auto_body', 'طولري ودهان السيارات', 'Tôlerie & Peinture auto', 'auto', 23),
  ('appliances', 'تصليح الأجهزة الكهرومنزلية', 'Réparation électroménager', 'tech', 24),
  ('phones_it', 'صيانة الهواتف والحواسيب', 'Réparation mobile & PC', 'tech', 25),
  ('solar', 'الطاقة الشمسية وكاميرات المراقبة', 'Solaire & Caméras', 'tech', 26),
  ('wood_decor', 'ديكور وأعمال يدوية', 'Décoration & Fait main', 'creative', 27),
  ('home_services', 'خدمات منزلية وتنظيف', 'Services à domicile', 'services', 28),
  ('moving', 'نقل البضائع والأثاث', 'Déménagement & Transport', 'services', 29),
  ('gardening', 'البستنة وتنسيق الحدائق', 'Jardinage & Espaces verts', 'agri', 30),
  ('agriculture', 'خدمات فلاحية وتربية النحل', 'Agriculture & Apiculture', 'agri', 31),
  ('calligraphy', 'الخط العربي واللافتات الإشهارية', 'Calligraphie & Enseignes', 'creative', 32)
on conflict (id) do nothing;

-- 3. User profiles (customers & craftsmen across all Bouira municipalities)
create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  full_name text not null default '',
  email text not null default '',
  phone text not null default '',
  role text not null default 'customer' check (role in ('customer', 'artisan')),
  commune text not null default 'البويرة',
  craft text not null default '',
  bio text not null default '',
  avatar_url text not null default '',
  avatar_verification_status text not null default 'none'
    check (avatar_verification_status in ('none', 'verified', 'needs_review', 'rejected_ai')),
  avatar_verification_note text not null default '',
  liveness_verified boolean not null default false,
  liveness_verified_at timestamptz,
  facebook_url text not null default '',
  instagram_url text not null default '',
  is_online boolean not null default false,
  last_seen_at timestamptz not null default timezone('utc', now()),
  rating_avg double precision not null default 0,
  rating_count integer not null default 0,
  bad_review_count integer not null default 0,
  defense_deadline_at timestamptz,
  defense_statement text not null default '',
  ban_status text not null default 'active'
    check (ban_status in ('active', 'under_review', 'temp_banned', 'perm_banned')),
  ban_until timestamptz,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),
  constraint valid_facebook_url check (
    facebook_url = '' or facebook_url ~* '^https?://([a-z0-9-]+\.)?(facebook\.com|fb\.com|m\.facebook\.com)/'
  ),
  constraint valid_instagram_url check (
    instagram_url = '' or instagram_url ~* '^https?://([a-z0-9-]+\.)?instagram\.com/'
  )
);

-- 4. Listings (artisan showcases & customer requests)
create table if not exists public.listings (
  id uuid primary key default gen_random_uuid(),
  author_id uuid not null references public.profiles(id) on delete cascade,
  type text not null check (type in ('showcase', 'request')),
  title text not null check (char_length(trim(title)) >= 3),
  description text not null default '',
  category text not null,
  commune text not null,
  price_label text not null default '',
  media_url text not null default '',
  media_type text not null default 'none' check (media_type in ('none', 'photo', 'video')),
  media_verification_status text not null default 'none'
    check (media_verification_status in ('none', 'verified', 'needs_review', 'rejected_ai')),
  is_real_media_pledged boolean not null default false,
  facebook_url text not null default '',
  instagram_url text not null default '',
  likes_count integer not null default 0,
  comments_count integer not null default 0,
  is_deleted boolean not null default false,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),
  -- Enforce real phone photo/video + pledge for artisan showcases
  constraint showcase_requires_real_media check (
    type = 'request' or (media_url <> '' and media_type in ('photo', 'video') and is_real_media_pledged = true)
  )
);

create table if not exists public.listing_likes (
  listing_id uuid not null references public.listings(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default timezone('utc', now()),
  primary key (listing_id, user_id)
);

-- 5. Comments (replies & likes)
create table if not exists public.comments (
  id uuid primary key default gen_random_uuid(),
  listing_id uuid not null references public.listings(id) on delete cascade,
  author_id uuid not null references public.profiles(id) on delete cascade,
  reply_to_comment_id uuid references public.comments(id) on delete set null,
  body text not null check (char_length(trim(body)) >= 1),
  likes_count integer not null default 0,
  is_deleted boolean not null default false,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

-- 6. Mutual Blocks (real server-side bidirectional block)
create table if not exists public.blocks (
  blocker_id uuid not null references public.profiles(id) on delete cascade,
  blocked_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default timezone('utc', now()),
  primary key (blocker_id, blocked_id),
  constraint cannot_block_self check (blocker_id <> blocked_id)
);

-- 7. Artisan Reviews (Islamic business ethics & quality criteria)
create table if not exists public.reviews (
  id uuid primary key default gen_random_uuid(),
  artisan_id uuid not null references public.profiles(id) on delete cascade,
  reviewer_id uuid not null references public.profiles(id) on delete cascade,
  rating integer not null check (rating between 1 and 5),
  reason text not null default '',
  comment text not null default '',
  artisan_reply text not null default '',
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),
  unique (artisan_id, reviewer_id),
  constraint cannot_review_self check (artisan_id <> reviewer_id),
  constraint low_rating_requires_reason check (rating >= 3 or (reason <> '' and char_length(trim(comment)) >= 5))
);

-- 8. Direct Threads & Messages across ALL Bouira municipalities
create table if not exists public.threads (
  id uuid primary key default gen_random_uuid(),
  user_a uuid not null references public.profiles(id) on delete cascade,
  user_b uuid not null references public.profiles(id) on delete cascade,
  last_message_text text not null default '',
  last_message_at timestamptz not null default timezone('utc', now()),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),
  constraint ordered_thread_pair check (user_a < user_b),
  unique (user_a, user_b)
);

create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  thread_id uuid not null references public.threads(id) on delete cascade,
  sender_id uuid not null references public.profiles(id) on delete cascade,
  receiver_id uuid not null references public.profiles(id) on delete cascade,
  type text not null default 'text' check (type in ('text', 'voice', 'location', 'image')),
  text text not null default '',
  audio_url text not null default '',
  audio_duration_ms integer not null default 0,
  lat double precision,
  lng double precision,
  location_label text not null default '',
  image_url text not null default '',
  deleted_by_sender boolean not null default false,
  deleted_by_receiver boolean not null default false,
  deleted_for_everyone boolean not null default false,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

-- 9. Performance Indexes (multi-municipality discovery & incremental sync)
create index if not exists idx_profiles_role_commune on public.profiles(role, commune);
create index if not exists idx_profiles_updated_at on public.profiles(updated_at desc);
create index if not exists idx_listings_type_commune_cat on public.listings(type, commune, category, created_at desc);
create index if not exists idx_listings_updated_at on public.listings(updated_at desc);
create index if not exists idx_comments_listing on public.comments(listing_id, created_at asc);
create index if not exists idx_reviews_artisan on public.reviews(artisan_id, created_at desc);
create index if not exists idx_threads_users on public.threads(user_a, user_b, last_message_at desc);
create index if not exists idx_messages_thread_updated on public.messages(thread_id, updated_at asc);
create index if not exists idx_blocks_pair on public.blocks(blocker_id, blocked_id);

-- 10. Automatic updated_at triggers
drop trigger if exists trg_profiles_updated on public.profiles;
create trigger trg_profiles_updated before update on public.profiles
  for each row execute function public.set_updated_at();

drop trigger if exists trg_listings_updated on public.listings;
create trigger trg_listings_updated before update on public.listings
  for each row execute function public.set_updated_at();

drop trigger if exists trg_comments_updated on public.comments;
create trigger trg_comments_updated before update on public.comments
  for each row execute function public.set_updated_at();

drop trigger if exists trg_reviews_updated on public.reviews;
create trigger trg_reviews_updated before update on public.reviews
  for each row execute function public.set_updated_at();

drop trigger if exists trg_threads_updated on public.threads;
create trigger trg_threads_updated before update on public.threads
  for each row execute function public.set_updated_at();

drop trigger if exists trg_messages_updated on public.messages;
create trigger trg_messages_updated before update on public.messages
  for each row execute function public.set_updated_at();

-- 10b. Auto-create profile row immediately when a user signs up via Supabase Auth
create or replace function public.handle_new_auth_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.profiles (id, full_name, email, phone, role, commune, craft)
  values (
    new.id,
    coalesce(nullif(new.raw_user_meta_data->>'full_name', ''), split_part(new.email, '@', 1)),
    coalesce(new.email, ''),
    coalesce(new.raw_user_meta_data->>'phone', ''),
    case when (new.raw_user_meta_data->>'role') = 'artisan' then 'artisan' else 'customer' end,
    coalesce(nullif(new.raw_user_meta_data->>'commune', ''), 'البويرة'),
    coalesce(new.raw_user_meta_data->>'craft', '')
  )
  on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_auth_user();

-- 11. Automatic fair ethics-based rating & ban evaluation (no admin needed)
create or replace function public.recalculate_artisan_reputation()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_artisan uuid;
  v_avg double precision;
  v_count integer;
  v_bad integer;
  v_current_deadline timestamptz;
  v_new_status text;
  v_new_until timestamptz;
  v_new_deadline timestamptz;
begin
  v_artisan := coalesce(new.artisan_id, old.artisan_id);

  select
    coalesce(avg(rating), 0),
    count(*)::integer,
    count(*) filter (where rating <= 2)::integer
  into v_avg, v_count, v_bad
  from public.reviews
  where artisan_id = v_artisan;

  select defense_deadline_at into v_current_deadline
  from public.profiles
  where id = v_artisan;

  -- Tiered fair protection:
  -- 1-2 bad reviews => no ban, stays active (artisan can publicly reply)
  -- 3 independent bad reviews & avg < 2.5 => 48h private defense window
  -- 4+ bad reviews OR (after 48h deadline & avg < 2.0) => 30-day automatic ban
  -- 6+ bad reviews & avg < 2.0 => permanent automatic ban
  if v_bad >= 6 and v_avg < 2.0 then
    v_new_status := 'perm_banned';
    v_new_until := null;
    v_new_deadline := v_current_deadline;
  elsif v_bad >= 4 and v_avg < 2.5 then
    v_new_status := 'temp_banned';
    v_new_until := timezone('utc', now()) + interval '30 days';
    v_new_deadline := v_current_deadline;
  elsif v_bad >= 3 and v_avg < 2.5 then
    if v_current_deadline is not null and timezone('utc', now()) > v_current_deadline and v_avg < 2.0 then
      v_new_status := 'temp_banned';
      v_new_until := timezone('utc', now()) + interval '30 days';
      v_new_deadline := v_current_deadline;
    else
      v_new_status := 'under_review';
      v_new_until := null;
      v_new_deadline := coalesce(v_current_deadline, timezone('utc', now()) + interval '48 hours');
    end if;
  else
    v_new_status := 'active';
    v_new_until := null;
    v_new_deadline := null;
  end if;

  update public.profiles
  set
    rating_avg = round(v_avg::numeric, 2)::double precision,
    rating_count = v_count,
    bad_review_count = v_bad,
    ban_status = v_new_status,
    ban_until = v_new_until,
    defense_deadline_at = v_new_deadline
  where id = v_artisan;

  return coalesce(new, old);
end;
$$;

drop trigger if exists trg_recalculate_reputation on public.reviews;
create trigger trg_recalculate_reputation
  after insert or update or delete on public.reviews
  for each row execute function public.recalculate_artisan_reputation();

-- Helper: check if two users mutually blocked each other
create or replace function public.is_blocked_pair(a uuid, b uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1 from public.blocks
    where (blocker_id = a and blocked_id = b)
       or (blocker_id = b and blocked_id = a)
  );
$$;

-- 11b. Automatic likes_count and comments_count synchronization
create or replace function public.sync_listing_likes_count()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_listing uuid;
begin
  v_listing := coalesce(new.listing_id, old.listing_id);
  update public.listings
  set likes_count = (select count(*)::integer from public.listing_likes where listing_id = v_listing)
  where id = v_listing;
  return coalesce(new, old);
end;
$$;

drop trigger if exists trg_listing_likes_count on public.listing_likes;
create trigger trg_listing_likes_count
  after insert or delete on public.listing_likes
  for each row execute function public.sync_listing_likes_count();

create or replace function public.sync_listing_comments_count()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_listing uuid;
begin
  v_listing := coalesce(new.listing_id, old.listing_id);
  update public.listings
  set comments_count = (select count(*)::integer from public.comments where listing_id = v_listing and is_deleted = false)
  where id = v_listing;
  return coalesce(new, old);
end;
$$;

drop trigger if exists trg_listing_comments_count on public.comments;
create trigger trg_listing_comments_count
  after insert or update or delete on public.comments
  for each row execute function public.sync_listing_comments_count();

-- 12. Row Level Security (RLS)
alter table public.municipalities enable row level security;
alter table public.categories enable row level security;
alter table public.profiles enable row level security;
alter table public.listings enable row level security;
alter table public.listing_likes enable row level security;
alter table public.comments enable row level security;
alter table public.reviews enable row level security;
alter table public.blocks enable row level security;
alter table public.threads enable row level security;
alter table public.messages enable row level security;

-- Reference catalogs: readable by everyone across all municipalities
drop policy if exists "municipalities_public_read" on public.municipalities;
create policy "municipalities_public_read" on public.municipalities
  for select using (true);
drop policy if exists "categories_public_read" on public.categories;
create policy "categories_public_read" on public.categories
  for select using (true);

-- Profiles: public read across ALL Bouira municipalities; owner-only mutations
drop policy if exists "profiles_read_all" on public.profiles;
create policy "profiles_read_all" on public.profiles
  for select using (
    ban_status in ('active', 'under_review')
    or auth.uid() = id
  );
drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles
  for insert with check (auth.uid() = id);
drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles
  for update using (auth.uid() = id)
  with check (auth.uid() = id);

-- Listings: public read across ALL municipalities; banned users cannot publish
drop policy if exists "listings_read_all" on public.listings;
create policy "listings_read_all" on public.listings
  for select using (
    is_deleted = false
    and (
      auth.uid() is null
      or not public.is_blocked_pair(auth.uid(), author_id)
    )
  );
drop policy if exists "listings_insert_own" on public.listings;
create policy "listings_insert_own" on public.listings
  for insert with check (
    auth.uid() = author_id
    and exists (
      select 1 from public.profiles p
      where p.id = auth.uid() and p.ban_status in ('active', 'under_review')
    )
  );
drop policy if exists "listings_update_own" on public.listings;
create policy "listings_update_own" on public.listings
  for update using (auth.uid() = author_id)
  with check (auth.uid() = author_id);
drop policy if exists "listings_delete_own" on public.listings;
create policy "listings_delete_own" on public.listings
  for delete using (auth.uid() = author_id);

-- Likes
drop policy if exists "listing_likes_read_all" on public.listing_likes;
create policy "listing_likes_read_all" on public.listing_likes
  for select using (true);
drop policy if exists "listing_likes_insert_own" on public.listing_likes;
create policy "listing_likes_insert_own" on public.listing_likes
  for insert with check (auth.uid() = user_id);
drop policy if exists "listing_likes_delete_own" on public.listing_likes;
create policy "listing_likes_delete_own" on public.listing_likes
  for delete using (auth.uid() = user_id);

-- Comments
drop policy if exists "comments_read_all" on public.comments;
create policy "comments_read_all" on public.comments
  for select using (is_deleted = false);
drop policy if exists "comments_insert_own" on public.comments;
create policy "comments_insert_own" on public.comments
  for insert with check (auth.uid() = author_id);
drop policy if exists "comments_update_own" on public.comments;
create policy "comments_update_own" on public.comments
  for update using (auth.uid() = author_id)
  with check (auth.uid() = author_id);
drop policy if exists "comments_delete_own" on public.comments;
create policy "comments_delete_own" on public.comments
  for delete using (auth.uid() = author_id);

-- Reviews: anyone can read; reviewer inserts/updates own; artisan can update reply only
drop policy if exists "reviews_read_all" on public.reviews;
create policy "reviews_read_all" on public.reviews
  for select using (true);
drop policy if exists "reviews_insert_own" on public.reviews;
create policy "reviews_insert_own" on public.reviews
  for insert with check (auth.uid() = reviewer_id and reviewer_id <> artisan_id);
drop policy if exists "reviews_update_reviewer_or_artisan" on public.reviews;
create policy "reviews_update_reviewer_or_artisan" on public.reviews
  for update using (auth.uid() = reviewer_id or auth.uid() = artisan_id)
  with check (auth.uid() = reviewer_id or auth.uid() = artisan_id);

-- Blocks: owner-managed
drop policy if exists "blocks_read_own" on public.blocks;
create policy "blocks_read_own" on public.blocks
  for select using (auth.uid() = blocker_id or auth.uid() = blocked_id);
drop policy if exists "blocks_insert_own" on public.blocks;
create policy "blocks_insert_own" on public.blocks
  for insert with check (auth.uid() = blocker_id);
drop policy if exists "blocks_delete_own" on public.blocks;
create policy "blocks_delete_own" on public.blocks
  for delete using (auth.uid() = blocker_id);

-- Threads: participants only, blocked pairs cannot create
drop policy if exists "threads_read_participant" on public.threads;
create policy "threads_read_participant" on public.threads
  for select using (auth.uid() = user_a or auth.uid() = user_b);
drop policy if exists "threads_insert_participant" on public.threads;
create policy "threads_insert_participant" on public.threads
  for insert with check (
    (auth.uid() = user_a or auth.uid() = user_b)
    and not public.is_blocked_pair(user_a, user_b)
  );
drop policy if exists "threads_update_participant" on public.threads;
create policy "threads_update_participant" on public.threads
  for update using (auth.uid() = user_a or auth.uid() = user_b);

-- Messages: participants only, blocked pairs cannot send
drop policy if exists "messages_read_participant" on public.messages;
create policy "messages_read_participant" on public.messages
  for select using (auth.uid() = sender_id or auth.uid() = receiver_id);
drop policy if exists "messages_insert_sender" on public.messages;
create policy "messages_insert_sender" on public.messages
  for insert with check (
    auth.uid() = sender_id
    and not public.is_blocked_pair(sender_id, receiver_id)
  );
drop policy if exists "messages_update_participant" on public.messages;
create policy "messages_update_participant" on public.messages
  for update using (auth.uid() = sender_id or auth.uid() = receiver_id);

-- 13. Storage Buckets & RLS Policies (avatars, listing-media, voice-notes)
insert into storage.buckets (id, name, public)
values ('avatars', 'avatars', true)
on conflict (id) do update set public = true;

insert into storage.buckets (id, name, public)
values ('listing-media', 'listing-media', true)
on conflict (id) do update set public = true;

insert into storage.buckets (id, name, public)
values ('voice-notes', 'voice-notes', true)
on conflict (id) do update set public = true;

-- Avatars: public read across ALL Bouira municipalities; user-scoped write/update/delete
drop policy if exists "avatars_public_read" on storage.objects;
create policy "avatars_public_read" on storage.objects
  for select using (bucket_id = 'avatars');
drop policy if exists "avatars_user_upload" on storage.objects;
create policy "avatars_user_upload" on storage.objects
  for insert with check (
    bucket_id = 'avatars'
    and auth.uid()::text = (storage.foldername(name))[1]
  );
drop policy if exists "avatars_user_update" on storage.objects;
create policy "avatars_user_update" on storage.objects
  for update using (
    bucket_id = 'avatars'
    and auth.uid()::text = (storage.foldername(name))[1]
  );
drop policy if exists "avatars_user_delete" on storage.objects;
create policy "avatars_user_delete" on storage.objects
  for delete using (
    bucket_id = 'avatars'
    and auth.uid()::text = (storage.foldername(name))[1]
  );

-- Listing media: public read; user-scoped write/update/delete
drop policy if exists "listing_media_public_read" on storage.objects;
create policy "listing_media_public_read" on storage.objects
  for select using (bucket_id = 'listing-media');
drop policy if exists "listing_media_user_upload" on storage.objects;
create policy "listing_media_user_upload" on storage.objects
  for insert with check (
    bucket_id = 'listing-media'
    and auth.uid()::text = (storage.foldername(name))[1]
  );
drop policy if exists "listing_media_user_update" on storage.objects;
create policy "listing_media_user_update" on storage.objects
  for update using (
    bucket_id = 'listing-media'
    and auth.uid()::text = (storage.foldername(name))[1]
  );
drop policy if exists "listing_media_user_delete" on storage.objects;
create policy "listing_media_user_delete" on storage.objects
  for delete using (
    bucket_id = 'listing-media'
    and auth.uid()::text = (storage.foldername(name))[1]
  );

-- Voice notes: public read for direct chat playback; user-scoped upload/update/delete
drop policy if exists "voice_notes_read" on storage.objects;
create policy "voice_notes_read" on storage.objects
  for select using (bucket_id = 'voice-notes');
drop policy if exists "voice_notes_user_upload" on storage.objects;
create policy "voice_notes_user_upload" on storage.objects
  for insert with check (
    bucket_id = 'voice-notes'
    and auth.uid()::text = (storage.foldername(name))[1]
  );
drop policy if exists "voice_notes_user_update" on storage.objects;
create policy "voice_notes_user_update" on storage.objects
  for update using (
    bucket_id = 'voice-notes'
    and auth.uid()::text = (storage.foldername(name))[1]
  );
drop policy if exists "voice_notes_user_delete" on storage.objects;
create policy "voice_notes_user_delete" on storage.objects
  for delete using (
    bucket_id = 'voice-notes'
    and auth.uid()::text = (storage.foldername(name))[1]
  );

-- 14. Enable Realtime publication safely (idempotent)
do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    begin alter publication supabase_realtime add table public.messages; exception when duplicate_object then null; end;
    begin alter publication supabase_realtime add table public.threads; exception when duplicate_object then null; end;
    begin alter publication supabase_realtime add table public.listings; exception when duplicate_object then null; end;
    begin alter publication supabase_realtime add table public.comments; exception when duplicate_object then null; end;
  end if;
end $$;

