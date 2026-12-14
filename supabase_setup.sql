-- Run this script in your Supabase SQL Editor:
-- https://supabase.com/dashboard/project/legtvvnkwvzjxyazkebl/sql/new

-- 1. Create private storage bucket for captured intruder JPEGs
INSERT INTO storage.buckets (id, name, public)
VALUES ('intruder-evidence', 'intruder-evidence', false)
ON CONFLICT (id) DO NOTHING;

-- 2. Create incident metadata table
CREATE TABLE IF NOT EXISTS public.security_incidents (
    id TEXT PRIMARY KEY,
    occurred_at_epoch_millis BIGINT NOT NULL,
    failed_attempt_count INTEGER NOT NULL,
    capture_status TEXT NOT NULL,
    capture_detail TEXT NOT NULL,
    incident_status TEXT NOT NULL,
    trigger_source TEXT NOT NULL,
    android_api_level INTEGER NOT NULL,
    storage_bucket TEXT,
    storage_object_path TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Enable Row Level Security
ALTER TABLE public.security_incidents ENABLE ROW LEVEL SECURITY;

-- 4. Policies for SentinelLock mobile client (publishable / anon key)
-- Note: For multi-user production deployments, enable Supabase Auth and scope policies to auth.uid().
DROP POLICY IF EXISTS "Allow SentinelLock insert incidents" ON public.security_incidents;
CREATE POLICY "Allow SentinelLock insert incidents"
ON public.security_incidents
FOR INSERT
TO anon, authenticated
WITH CHECK (true);

DROP POLICY IF EXISTS "Allow SentinelLock update incidents" ON public.security_incidents;
CREATE POLICY "Allow SentinelLock update incidents"
ON public.security_incidents
FOR UPDATE
TO anon, authenticated
USING (true)
WITH CHECK (true);

DROP POLICY IF EXISTS "Allow SentinelLock read incidents" ON public.security_incidents;
CREATE POLICY "Allow SentinelLock read incidents"
ON public.security_incidents
FOR SELECT
TO anon, authenticated
USING (true);

-- 5. Storage object policies for 'intruder-evidence' bucket
DROP POLICY IF EXISTS "Allow SentinelLock upload evidence" ON storage.objects;
CREATE POLICY "Allow SentinelLock upload evidence"
ON storage.objects
FOR INSERT
TO anon, authenticated
WITH CHECK (bucket_id = 'intruder-evidence');

DROP POLICY IF EXISTS "Allow SentinelLock upsert evidence" ON storage.objects;
CREATE POLICY "Allow SentinelLock upsert evidence"
ON storage.objects
FOR UPDATE
TO anon, authenticated
USING (bucket_id = 'intruder-evidence')
WITH CHECK (bucket_id = 'intruder-evidence');

DROP POLICY IF EXISTS "Allow SentinelLock read evidence" ON storage.objects;
CREATE POLICY "Allow SentinelLock read evidence"
ON storage.objects
FOR SELECT
TO anon, authenticated
USING (bucket_id = 'intruder-evidence');
