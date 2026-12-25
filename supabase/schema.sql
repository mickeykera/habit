-- HabitTracker Supabase Schema
-- Run this in your Supabase SQL Editor
-- Privacy: NO habit names are ever stored. Only anonymized daily aggregate counts.

-- ============================================================
-- 1. PROFILES
-- ============================================================

CREATE TABLE IF NOT EXISTS profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    display_name TEXT NOT NULL DEFAULT 'Habit Tracker',
    email TEXT,
    friend_code TEXT UNIQUE NOT NULL,
    is_pro BOOLEAN NOT NULL DEFAULT FALSE,
    is_admin BOOLEAN NOT NULL DEFAULT FALSE,
    pro_expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE profiles ADD COLUMN IF NOT EXISTS email TEXT;
ALTER TABLE profiles ADD COLUMN IF NOT EXISTS is_pro BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE profiles ADD COLUMN IF NOT EXISTS is_admin BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE profiles ADD COLUMN IF NOT EXISTS pro_expires_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_profiles_email_lower ON profiles(LOWER(email));

-- ============================================================
-- 1B. ADMIN & COMPLIMENTARY PRO GRANTS (by Email)
-- ============================================================

CREATE TABLE IF NOT EXISTS pro_grants (
    email TEXT PRIMARY KEY,
    expires_at TIMESTAMPTZ,
    grant_admin BOOLEAN NOT NULL DEFAULT FALSE,
    note TEXT,
    granted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE pro_grants ADD COLUMN IF NOT EXISTS grant_admin BOOLEAN NOT NULL DEFAULT FALSE;

CREATE OR REPLACE FUNCTION is_current_user_admin()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM profiles
        WHERE id = auth.uid() AND is_admin = TRUE
    );
$$;

-- Created before the profiles policy below, which refers to it (see section 2 for its own policies)
CREATE TABLE IF NOT EXISTS friend_connections (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id_a UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    user_id_b UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(user_id_a, user_id_b),
    CHECK (user_id_a < user_id_b)  -- enforce canonical ordering: smaller UUID first
);

ALTER TABLE profiles ENABLE ROW LEVEL SECURITY;

-- Users can read their own profile OR profiles of connected friends (prevents public email scraping)
DROP POLICY IF EXISTS "profiles_select" ON profiles;
CREATE POLICY "profiles_select" ON profiles
    FOR SELECT USING (
        auth.uid() = id
        OR EXISTS (
            SELECT 1 FROM friend_connections fc
            WHERE (fc.user_id_a = auth.uid() AND fc.user_id_b = profiles.id)
               OR (fc.user_id_b = auth.uid() AND fc.user_id_a = profiles.id)
        )
    );

-- Safe RPC for friend-code lookup without exposing emails or admin flags
CREATE OR REPLACE FUNCTION lookup_friend_by_code(target_code TEXT)
RETURNS UUID
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT id FROM profiles
    WHERE UPPER(TRIM(friend_code)) = UPPER(TRIM(target_code))
    LIMIT 1;
$$;
REVOKE ALL ON FUNCTION lookup_friend_by_code(TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION lookup_friend_by_code(TEXT) TO authenticated;

-- Users can only insert their own profile
DROP POLICY IF EXISTS "profiles_insert" ON profiles;
CREATE POLICY "profiles_insert" ON profiles
    FOR INSERT WITH CHECK (auth.uid() = id);

-- Users can update their own profile, and admins can manage any profile
DROP POLICY IF EXISTS "profiles_update" ON profiles;
CREATE POLICY "profiles_update" ON profiles
    FOR UPDATE USING (auth.uid() = id OR is_current_user_admin());

ALTER TABLE pro_grants ENABLE ROW LEVEL SECURITY;

-- Signed-in users can check their own email grant; admins can view all grants
DROP POLICY IF EXISTS "pro_grants_select" ON pro_grants;
CREATE POLICY "pro_grants_select" ON pro_grants
    FOR SELECT USING (
        LOWER(email) = LOWER(COALESCE(auth.jwt() ->> 'email', ''))
        OR is_current_user_admin()
    );

DROP POLICY IF EXISTS "pro_grants_insert" ON pro_grants;
CREATE POLICY "pro_grants_insert" ON pro_grants
    FOR INSERT WITH CHECK (is_current_user_admin() AND grant_admin = FALSE);

DROP POLICY IF EXISTS "pro_grants_update" ON pro_grants;
CREATE POLICY "pro_grants_update" ON pro_grants
    FOR UPDATE
    USING (is_current_user_admin())
    WITH CHECK (is_current_user_admin() AND grant_admin = FALSE);

DROP POLICY IF EXISTS "pro_grants_delete" ON pro_grants;
CREATE POLICY "pro_grants_delete" ON pro_grants
    FOR DELETE USING (is_current_user_admin());

-- Normalize emails & sync matching profiles when grants change
CREATE OR REPLACE FUNCTION normalize_and_sync_pro_grant()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        UPDATE profiles
        SET is_pro = FALSE, pro_expires_at = NULL
        WHERE is_admin = FALSE
          AND (
              LOWER(COALESCE(email, '')) = LOWER(OLD.email)
              OR id IN (SELECT id FROM auth.users WHERE LOWER(email) = LOWER(OLD.email))
          );
        RETURN OLD;
    END IF;

    NEW.email := LOWER(TRIM(NEW.email));
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_pro_grants_before ON pro_grants;
CREATE TRIGGER trg_pro_grants_before
    BEFORE INSERT OR UPDATE ON pro_grants
    FOR EACH ROW EXECUTE FUNCTION normalize_and_sync_pro_grant();

CREATE OR REPLACE FUNCTION apply_pro_grant_to_profiles()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
BEGIN
    UPDATE profiles
    SET
        email = LOWER(NEW.email),
        is_pro = (NEW.expires_at IS NULL OR NEW.expires_at > NOW() OR NEW.grant_admin = TRUE),
        is_admin = CASE WHEN NEW.grant_admin = TRUE THEN TRUE ELSE is_admin END,
        pro_expires_at = NEW.expires_at
    WHERE LOWER(COALESCE(email, '')) = LOWER(NEW.email)
       OR id IN (SELECT id FROM auth.users WHERE LOWER(email) = LOWER(NEW.email));
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_pro_grants_after ON pro_grants;
CREATE TRIGGER trg_pro_grants_after
    AFTER INSERT OR UPDATE ON pro_grants
    FOR EACH ROW EXECUTE FUNCTION apply_pro_grant_to_profiles();

DROP TRIGGER IF EXISTS trg_pro_grants_after_delete ON pro_grants;
CREATE TRIGGER trg_pro_grants_after_delete
    AFTER DELETE ON pro_grants
    FOR EACH ROW EXECUTE FUNCTION normalize_and_sync_pro_grant();

-- Protect is_admin from client self-promotion & automatically apply email grants
CREATE OR REPLACE FUNCTION guard_and_apply_profile_pro()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    auth_email TEXT;
    matched_expiry TIMESTAMPTZ;
    has_grant BOOLEAN := FALSE;
    want_admin BOOLEAN := FALSE;
BEGIN
    SELECT LOWER(email) INTO auth_email FROM auth.users WHERE id = NEW.id;
    NEW.email := LOWER(TRIM(COALESCE(NULLIF(NEW.email, ''), auth_email, '')));
    IF NEW.email = '' THEN
        NEW.email := NULL;
    END IF;

    -- Prevent non-service clients from elevating is_admin themselves
    IF auth.uid() IS NOT NULL AND COALESCE(current_setting('request.jwt.claim.role', true), '') <> 'service_role' THEN
        IF TG_OP = 'INSERT' THEN
            NEW.is_admin := FALSE;
        ELSE
            NEW.is_admin := OLD.is_admin;
        END IF;
    END IF;

    IF NEW.email IS NOT NULL THEN
        SELECT TRUE, g.expires_at, g.grant_admin
        INTO has_grant, matched_expiry, want_admin
        FROM pro_grants g
        WHERE LOWER(g.email) = NEW.email
          AND (g.expires_at IS NULL OR g.expires_at > NOW() OR g.grant_admin = TRUE)
        LIMIT 1;
    END IF;

    IF want_admin THEN
        NEW.is_admin := TRUE;
    END IF;

    IF NEW.is_admin = TRUE THEN
        NEW.is_pro := TRUE;
    ELSIF has_grant THEN
        NEW.is_pro := TRUE;
        NEW.pro_expires_at := matched_expiry;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_profiles_guard_pro ON profiles;
CREATE TRIGGER trg_profiles_guard_pro
    BEFORE INSERT OR UPDATE ON profiles
    FOR EACH ROW EXECUTE FUNCTION guard_and_apply_profile_pro();

-- One-line SQL helper functions for Supabase SQL Editor:
--   SELECT grant_pro('someone@example.com');
--   SELECT revoke_pro('someone@example.com');
--   SELECT make_admin('owner@example.com');
CREATE OR REPLACE FUNCTION grant_pro(target_email TEXT, duration_days INT DEFAULT NULL, grant_note TEXT DEFAULT 'VIP')
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    normalized TEXT := LOWER(TRIM(target_email));
    expiry TIMESTAMPTZ;
BEGIN
    IF normalized = '' THEN
        RAISE EXCEPTION 'Email cannot be empty';
    END IF;
    IF duration_days IS NOT NULL AND duration_days > 0 THEN
        expiry := NOW() + make_interval(days => duration_days);
    ELSE
        expiry := NULL;
    END IF;

    INSERT INTO pro_grants (email, expires_at, note, granted_at)
    VALUES (normalized, expiry, grant_note, NOW())
    ON CONFLICT (email) DO UPDATE
    SET expires_at = EXCLUDED.expires_at,
        note = EXCLUDED.note,
        granted_at = NOW();
END;
$$;

CREATE OR REPLACE FUNCTION revoke_pro(target_email TEXT)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    normalized TEXT := LOWER(TRIM(target_email));
BEGIN
    DELETE FROM pro_grants WHERE LOWER(email) = normalized;
END;
$$;

CREATE OR REPLACE FUNCTION make_admin(target_email TEXT)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    normalized TEXT := LOWER(TRIM(target_email));
BEGIN
    INSERT INTO pro_grants (email, expires_at, grant_admin, note, granted_at)
    VALUES (normalized, NULL, TRUE, 'Owner / Admin', NOW())
    ON CONFLICT (email) DO UPDATE
    SET expires_at = NULL,
        grant_admin = TRUE,
        note = COALESCE(pro_grants.note, 'Owner / Admin'),
        granted_at = NOW();

    UPDATE profiles
    SET is_admin = TRUE, is_pro = TRUE, email = normalized
    WHERE LOWER(COALESCE(email, '')) = normalized
       OR id IN (SELECT id FROM auth.users WHERE LOWER(email) = normalized);
END;
$$;

-- Backfill emails onto existing profiles when running schema migration
UPDATE profiles p
SET email = LOWER(u.email)
FROM auth.users u
WHERE p.id = u.id AND (p.email IS NULL OR p.email = '');

CREATE INDEX IF NOT EXISTS idx_profiles_friend_code ON profiles(friend_code);

-- ============================================================
-- 2. FRIEND CONNECTIONS (bidirectional, canonical ordering)
-- ============================================================

-- (table created above, before the profiles policy that reads it)

ALTER TABLE friend_connections ENABLE ROW LEVEL SECURITY;

-- Users can see their own connections
DROP POLICY IF EXISTS "friends_select" ON friend_connections;
CREATE POLICY "friends_select" ON friend_connections
    FOR SELECT USING (
        auth.uid() = user_id_a OR auth.uid() = user_id_b
    );

-- Users can create connections they are part of
DROP POLICY IF EXISTS "friends_insert" ON friend_connections;
CREATE POLICY "friends_insert" ON friend_connections
    FOR INSERT WITH CHECK (
        auth.uid() = user_id_a OR auth.uid() = user_id_b
    );

-- Users can delete connections they are part of
DROP POLICY IF EXISTS "friends_delete" ON friend_connections;
CREATE POLICY "friends_delete" ON friend_connections
    FOR DELETE USING (
        auth.uid() = user_id_a OR auth.uid() = user_id_b
    );

CREATE INDEX IF NOT EXISTS idx_friend_connections_a ON friend_connections(user_id_a);
CREATE INDEX IF NOT EXISTS idx_friend_connections_b ON friend_connections(user_id_b);

-- ============================================================
-- 3. DAILY STATS (anonymized — NO habit names, only counts)
-- ============================================================

CREATE TABLE IF NOT EXISTS daily_stats (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    date DATE NOT NULL,
    completed_count INT NOT NULL DEFAULT 0,
    scheduled_count INT NOT NULL DEFAULT 0,
    completion_rate REAL NOT NULL DEFAULT 0,
    active_streak INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(user_id, date)
);

ALTER TABLE daily_stats ENABLE ROW LEVEL SECURITY;

-- Users can insert their own stats
DROP POLICY IF EXISTS "daily_stats_insert" ON daily_stats;
CREATE POLICY "daily_stats_insert" ON daily_stats
    FOR INSERT WITH CHECK (auth.uid() = user_id);

-- Users can update their own stats
DROP POLICY IF EXISTS "daily_stats_update" ON daily_stats;
CREATE POLICY "daily_stats_update" ON daily_stats
    FOR UPDATE USING (auth.uid() = user_id);

-- Users can read their own stats OR stats of connected friends
DROP POLICY IF EXISTS "daily_stats_select" ON daily_stats;
CREATE POLICY "daily_stats_select" ON daily_stats
    FOR SELECT USING (
        auth.uid() = user_id
        OR EXISTS (
            SELECT 1 FROM friend_connections
            WHERE (user_id_a = auth.uid() AND user_id_b = daily_stats.user_id)
               OR (user_id_b = auth.uid() AND user_id_a = daily_stats.user_id)
        )
    );

-- Users can delete their own stats (e.g. cloud reset)
DROP POLICY IF EXISTS "daily_stats_delete" ON daily_stats;
CREATE POLICY "daily_stats_delete" ON daily_stats
    FOR DELETE USING (auth.uid() = user_id);

CREATE INDEX IF NOT EXISTS idx_daily_stats_user_date ON daily_stats(user_id, date);

-- ============================================================
-- 4. HABITS (Automatic Cloud Storage for Habits)
-- ============================================================

CREATE TABLE IF NOT EXISTS habits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    type TEXT NOT NULL DEFAULT 'build',
    schedule_days TEXT NOT NULL DEFAULT '0,1,2,3,4,5,6',
    reminder_hour INT,
    reminder_minute INT,
    reminder_times TEXT,
    sort_order INT NOT NULL DEFAULT 0,
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE habits ADD COLUMN IF NOT EXISTS reminder_hour INT;
ALTER TABLE habits ADD COLUMN IF NOT EXISTS reminder_minute INT;
ALTER TABLE habits ADD COLUMN IF NOT EXISTS reminder_times TEXT;
-- Icon, target, group, tags, schedule mode, dates… NULL = not sent by any device yet.
-- The keys are defined in CloudMerge.kt (Android) and CloudDetails.swift (iOS).
ALTER TABLE habits ADD COLUMN IF NOT EXISTS details JSONB;

ALTER TABLE habits ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "habits_select" ON habits;
CREATE POLICY "habits_select" ON habits
    FOR SELECT USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "habits_insert" ON habits;
CREATE POLICY "habits_insert" ON habits
    FOR INSERT WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "habits_update" ON habits;
CREATE POLICY "habits_update" ON habits
    FOR UPDATE USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "habits_delete" ON habits;
CREATE POLICY "habits_delete" ON habits
    FOR DELETE USING (auth.uid() = user_id);

CREATE INDEX IF NOT EXISTS idx_habits_user_id ON habits(user_id);

-- Remembers deleted habits, so other devices delete them too instead of uploading them again.
CREATE TABLE IF NOT EXISTS deleted_habits (
    habit_id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    deleted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE deleted_habits ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "deleted_habits_select" ON deleted_habits;
CREATE POLICY "deleted_habits_select" ON deleted_habits
    FOR SELECT USING (auth.uid() = user_id);

CREATE INDEX IF NOT EXISTS idx_deleted_habits_user_id ON deleted_habits(user_id);

-- Only this trigger writes to deleted_habits; the apps can just read their own rows.
CREATE OR REPLACE FUNCTION track_deleted_habit()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        -- Restored from a backup, or edited on another device after the deletion
        DELETE FROM deleted_habits WHERE habit_id = NEW.id AND user_id = NEW.user_id;
    ELSIF EXISTS (SELECT 1 FROM auth.users WHERE id = OLD.user_id) THEN
        INSERT INTO deleted_habits (habit_id, user_id) VALUES (OLD.id, OLD.user_id)
        ON CONFLICT (habit_id) DO UPDATE SET user_id = EXCLUDED.user_id, deleted_at = NOW();
    END IF;
    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS habits_track_deleted ON habits;
CREATE TRIGGER habits_track_deleted
    AFTER INSERT OR DELETE ON habits
    FOR EACH ROW EXECUTE FUNCTION track_deleted_habit();

-- ============================================================
-- 5. HABIT LOGS (Automatic Cloud Storage for Habit Completions)
-- ============================================================

CREATE TABLE IF NOT EXISTS habit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    habit_id UUID NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    date DATE NOT NULL,
    is_completed BOOLEAN NOT NULL DEFAULT TRUE,
    is_slip BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(habit_id, date)
);

-- NULL = not sent by any device yet
ALTER TABLE habit_logs ADD COLUMN IF NOT EXISTS is_skipped BOOLEAN;
ALTER TABLE habit_logs ADD COLUMN IF NOT EXISTS progress_value INT;
ALTER TABLE habit_logs ADD COLUMN IF NOT EXISTS memo TEXT;

ALTER TABLE habit_logs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "habit_logs_select" ON habit_logs;
CREATE POLICY "habit_logs_select" ON habit_logs
    FOR SELECT USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "habit_logs_insert" ON habit_logs;
CREATE POLICY "habit_logs_insert" ON habit_logs
    FOR INSERT WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "habit_logs_update" ON habit_logs;
CREATE POLICY "habit_logs_update" ON habit_logs
    FOR UPDATE USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "habit_logs_delete" ON habit_logs;
CREATE POLICY "habit_logs_delete" ON habit_logs
    FOR DELETE USING (auth.uid() = user_id);

CREATE INDEX IF NOT EXISTS idx_habit_logs_user_date ON habit_logs(user_id, date);

-- ============================================================
-- 6. DAILY MOODS (User Daily Mood Check-ins)
-- ============================================================

CREATE TABLE IF NOT EXISTS daily_moods (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    date DATE NOT NULL,
    mood TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(user_id, date)
);

ALTER TABLE daily_moods ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "daily_moods_select" ON daily_moods;
CREATE POLICY "daily_moods_select" ON daily_moods
    FOR SELECT USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "daily_moods_insert" ON daily_moods;
CREATE POLICY "daily_moods_insert" ON daily_moods
    FOR INSERT WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "daily_moods_update" ON daily_moods;
CREATE POLICY "daily_moods_update" ON daily_moods
    FOR UPDATE USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "daily_moods_delete" ON daily_moods;
CREATE POLICY "daily_moods_delete" ON daily_moods
    FOR DELETE USING (auth.uid() = user_id);

CREATE INDEX IF NOT EXISTS idx_daily_moods_user_date ON daily_moods(user_id, date);

-- ============================================================
-- 7. USER PREFERENCES (Settings Synced Across Devices)
-- ============================================================

CREATE TABLE IF NOT EXISTS user_preferences (
    user_id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    week_start_day TEXT NOT NULL DEFAULT 'Monday',
    default_habit_type TEXT NOT NULL DEFAULT 'build',
    haptics_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    daily_reminder_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    daily_reminder_hour INT NOT NULL DEFAULT 9,
    daily_reminder_minute INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE user_preferences ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "user_preferences_select" ON user_preferences;
CREATE POLICY "user_preferences_select" ON user_preferences
    FOR SELECT USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "user_preferences_insert" ON user_preferences;
CREATE POLICY "user_preferences_insert" ON user_preferences
    FOR INSERT WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "user_preferences_update" ON user_preferences;
CREATE POLICY "user_preferences_update" ON user_preferences
    FOR UPDATE USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "user_preferences_delete" ON user_preferences;
CREATE POLICY "user_preferences_delete" ON user_preferences
    FOR DELETE USING (auth.uid() = user_id);

-- ============================================================
-- SCHEMA & ROLE GRANTS (prevent "permission denied for table profiles")
-- ============================================================
GRANT USAGE ON SCHEMA public TO anon, authenticated, service_role;
-- Admin helpers are for the SQL Editor only. Functions are callable by every API client by default,
-- which would let anyone make themselves an admin.
REVOKE ALL ON FUNCTION grant_pro(TEXT, INT, TEXT) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION revoke_pro(TEXT) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION make_admin(TEXT) FROM PUBLIC, anon, authenticated;
GRANT ALL ON ALL TABLES IN SCHEMA public TO service_role;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO authenticated, service_role;
REVOKE ALL ON TABLE profiles FROM anon;
GRANT SELECT, INSERT, UPDATE ON TABLE profiles TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE pro_grants TO authenticated;
GRANT SELECT, INSERT, DELETE ON TABLE friend_connections TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE daily_stats TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE habits TO authenticated;
GRANT SELECT ON TABLE deleted_habits TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE habit_logs TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE daily_moods TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE user_preferences TO authenticated;

-- ============================================================
-- EMAIL AUTHENTICATION
-- ============================================================
-- NOTE: Cloud sync runs automatically once a user signs up or signs in
-- with their email account (Dashboard → Authentication → Providers → Email).

-- ============================================================
-- OWNER / ADMIN ACCOUNT SEED
-- ============================================================
-- Run this once in the SQL Editor with your own email. Don't save the email in this file: the repo is public.
--   SELECT make_admin('owner@example.com');
