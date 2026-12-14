-- Step 1: Add 'student' value to existing public.app_role enum.
-- Kept in its own migration so subsequent policies can reference 'student'::public.app_role safely.
ALTER TYPE public.app_role ADD VALUE IF NOT EXISTS 'student';
