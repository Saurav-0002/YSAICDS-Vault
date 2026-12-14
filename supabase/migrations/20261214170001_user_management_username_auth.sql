-- Step 2: User Account Management, Username-Based Authentication, and Student RBAC/RLS
-- Preserves all existing tables, rows, templates, PhD schema, and Super Admin account.

ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS username text,
  ADD COLUMN IF NOT EXISTS employee_id text,
  ADD COLUMN IF NOT EXISTS linked_faculty_id text REFERENCES public.faculty(faculty_id) ON UPDATE CASCADE ON DELETE SET NULL,
  ADD COLUMN IF NOT EXISTS linked_staff_id text REFERENCES public.staff(staff_id) ON UPDATE CASCADE ON DELETE SET NULL,
  ADD COLUMN IF NOT EXISTS linked_student_reg_no text REFERENCES public.students(reg_no) ON UPDATE CASCADE ON DELETE SET NULL,
  ADD COLUMN IF NOT EXISTS department text,
  ADD COLUMN IF NOT EXISTS designation text,
  ADD COLUMN IF NOT EXISTS mobile text,
  ADD COLUMN IF NOT EXISTS qualification text,
  ADD COLUMN IF NOT EXISTS faculty_type text,
  ADD COLUMN IF NOT EXISTS specialization text,
  ADD COLUMN IF NOT EXISTS invited_at timestamptz,
  ADD COLUMN IF NOT EXISTS last_password_reset_at timestamptz,
  ADD COLUMN IF NOT EXISTS created_by uuid;

-- Preserve existing Super Admin / existing accounts by populating username from email where unset.
UPDATE public.profiles
SET username = btrim(email)
WHERE (username IS NULL OR btrim(username) = '')
  AND email IS NOT NULL
  AND btrim(email) <> '';

-- Enforce uniqueness for non-empty usernames, employee IDs, and linked directory identities.
CREATE UNIQUE INDEX IF NOT EXISTS profiles_username_lower_uidx
  ON public.profiles (lower(btrim(username)))
  WHERE username IS NOT NULL AND btrim(username) <> '';

CREATE UNIQUE INDEX IF NOT EXISTS profiles_employee_id_lower_uidx
  ON public.profiles (lower(btrim(employee_id)))
  WHERE employee_id IS NOT NULL AND btrim(employee_id) <> '';

CREATE UNIQUE INDEX IF NOT EXISTS profiles_linked_faculty_uidx
  ON public.profiles (linked_faculty_id)
  WHERE linked_faculty_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS profiles_linked_staff_uidx
  ON public.profiles (linked_staff_id)
  WHERE linked_staff_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS profiles_linked_student_uidx
  ON public.profiles (linked_student_reg_no)
  WHERE linked_student_reg_no IS NOT NULL;

-- Helper returning linked student registration number only when user is an active student.
CREATE OR REPLACE FUNCTION public.current_student_reg_no()
RETURNS text
LANGUAGE sql
STABLE
SET search_path = public
AS $$
  SELECT linked_student_reg_no
  FROM public.profiles
  WHERE id = (SELECT auth.uid())
    AND status = 'active'
    AND role = 'student'::public.app_role
  LIMIT 1;
$$;

-- Helper returning linked faculty ID for active faculty users.
CREATE OR REPLACE FUNCTION public.current_faculty_id()
RETURNS text
LANGUAGE sql
STABLE
SET search_path = public
AS $$
  SELECT linked_faculty_id
  FROM public.profiles
  WHERE id = (SELECT auth.uid())
    AND status = 'active'
    AND role = 'faculty'::public.app_role
  LIMIT 1;
$$;

-- Server-only login identifier resolver for the auth-username-login Edge Function.
-- Not executable by anon or authenticated clients to prevent username/email enumeration.
CREATE OR REPLACE FUNCTION public.resolve_auth_profile(p_identifier text)
RETURNS TABLE (
  id uuid,
  email text,
  full_name text,
  role public.app_role,
  status text,
  username text,
  employee_id text,
  linked_faculty_id text,
  linked_staff_id text,
  linked_student_reg_no text
)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT
    p.id,
    p.email,
    p.full_name,
    p.role,
    p.status,
    p.username,
    p.employee_id,
    p.linked_faculty_id,
    p.linked_staff_id,
    p.linked_student_reg_no
  FROM public.profiles p
  WHERE btrim(COALESCE(p_identifier, '')) <> ''
    AND (
      lower(btrim(COALESCE(p.username, ''))) = lower(btrim(p_identifier))
      OR lower(btrim(COALESCE(p.email, ''))) = lower(btrim(p_identifier))
      OR lower(btrim(COALESCE(p.employee_id, ''))) = lower(btrim(p_identifier))
      OR lower(btrim(COALESCE(p.linked_student_reg_no, ''))) = lower(btrim(p_identifier))
      OR lower(btrim(COALESCE(p.linked_faculty_id, ''))) = lower(btrim(p_identifier))
      OR lower(btrim(COALESCE(p.linked_staff_id, ''))) = lower(btrim(p_identifier))
    )
  ORDER BY
    CASE
      WHEN lower(btrim(COALESCE(p.username, ''))) = lower(btrim(p_identifier)) THEN 1
      WHEN lower(btrim(COALESCE(p.email, ''))) = lower(btrim(p_identifier)) THEN 2
      ELSE 3
    END
  LIMIT 1;
$$;

REVOKE ALL ON FUNCTION public.resolve_auth_profile(text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.resolve_auth_profile(text) TO service_role;

-- RLS updates for profiles, student self-access, faculty/staff directory scoping, and deactivated-user blocks.
DROP POLICY IF EXISTS profile_read_self_or_super_admin ON public.profiles;
CREATE POLICY profile_read_self_or_super_admin ON public.profiles
  FOR SELECT
  TO authenticated
  USING (
    id = (SELECT auth.uid())
    OR current_app_role() = 'super_admin'::public.app_role
    OR (current_app_role() = 'dept_admin'::public.app_role AND role <> 'super_admin'::public.app_role)
  );

DROP POLICY IF EXISTS students_read_authenticated ON public.students;
CREATE POLICY students_read_authenticated ON public.students
  FOR SELECT
  TO authenticated
  USING (
    current_app_role() = ANY (ARRAY['super_admin'::public.app_role, 'dept_admin'::public.app_role, 'staff'::public.app_role, 'read_only'::public.app_role])
    OR (
      current_app_role() = 'faculty'::public.app_role
      AND EXISTS (
        SELECT 1
        FROM public.faculty_student_assignments fsa
        WHERE fsa.student_reg_no = students.reg_no
          AND (
            fsa.faculty_user_id = (SELECT auth.uid())
            OR (COALESCE(fsa.faculty_id, '') <> '' AND fsa.faculty_id = current_faculty_id())
            OR (COALESCE(fsa.faculty_email, '') <> '' AND lower(fsa.faculty_email) = lower(COALESCE((SELECT auth.jwt() ->> 'email'), '')))
            OR EXISTS (
              SELECT 1
              FROM public.faculty f
              WHERE f.faculty_id = fsa.faculty_id
                AND COALESCE(f.email, '') <> ''
                AND lower(f.email) = lower(COALESCE((SELECT auth.jwt() ->> 'email'), ''))
            )
          )
      )
    )
    OR (
      current_app_role() = 'student'::public.app_role
      AND reg_no = current_student_reg_no()
    )
  );

DROP POLICY IF EXISTS documents_read_authenticated ON public.documents;
CREATE POLICY documents_read_authenticated ON public.documents
  FOR SELECT
  TO authenticated
  USING (
    current_app_role() = ANY (ARRAY['super_admin'::public.app_role, 'dept_admin'::public.app_role, 'staff'::public.app_role, 'read_only'::public.app_role])
    OR (
      current_app_role() = 'faculty'::public.app_role
      AND (
        student_reg_no IS NULL
        OR EXISTS (
          SELECT 1
          FROM public.faculty_student_assignments fsa
          WHERE fsa.student_reg_no = documents.student_reg_no
            AND (
              fsa.faculty_user_id = (SELECT auth.uid())
              OR (COALESCE(fsa.faculty_id, '') <> '' AND fsa.faculty_id = current_faculty_id())
              OR (COALESCE(fsa.faculty_email, '') <> '' AND lower(fsa.faculty_email) = lower(COALESCE((SELECT auth.jwt() ->> 'email'), '')))
              OR EXISTS (
                SELECT 1
                FROM public.faculty f
                WHERE f.faculty_id = fsa.faculty_id
                  AND COALESCE(f.email, '') <> ''
                  AND lower(f.email) = lower(COALESCE((SELECT auth.jwt() ->> 'email'), ''))
              )
            )
        )
      )
    )
    OR (
      current_app_role() = 'student'::public.app_role
      AND student_reg_no IS NOT NULL
      AND student_reg_no = current_student_reg_no()
    )
  );

DROP POLICY IF EXISTS fsa_read_authorized ON public.faculty_student_assignments;
CREATE POLICY fsa_read_authorized ON public.faculty_student_assignments
  FOR SELECT
  TO authenticated
  USING (
    current_app_role() = ANY (ARRAY['super_admin'::public.app_role, 'dept_admin'::public.app_role, 'staff'::public.app_role, 'read_only'::public.app_role])
    OR (
      current_app_role() = 'faculty'::public.app_role
      AND (
        faculty_user_id = (SELECT auth.uid())
        OR (COALESCE(faculty_id, '') <> '' AND faculty_id = current_faculty_id())
        OR (COALESCE(faculty_email, '') <> '' AND lower(faculty_email) = lower(COALESCE((SELECT auth.jwt() ->> 'email'), '')))
        OR EXISTS (
          SELECT 1
          FROM public.faculty f
          WHERE f.faculty_id = faculty_student_assignments.faculty_id
            AND COALESCE(f.email, '') <> ''
            AND lower(f.email) = lower(COALESCE((SELECT auth.jwt() ->> 'email'), ''))
        )
      )
    )
    OR (
      current_app_role() = 'student'::public.app_role
      AND student_reg_no = current_student_reg_no()
    )
  );

DROP POLICY IF EXISTS faculty_read_authenticated ON public.faculty;
CREATE POLICY faculty_read_authenticated ON public.faculty
  FOR SELECT
  TO authenticated
  USING (
    current_app_role() = ANY (ARRAY['super_admin'::public.app_role, 'dept_admin'::public.app_role, 'faculty'::public.app_role, 'staff'::public.app_role, 'read_only'::public.app_role])
  );

DROP POLICY IF EXISTS staff_read_authenticated ON public.staff;
CREATE POLICY staff_read_authenticated ON public.staff
  FOR SELECT
  TO authenticated
  USING (
    current_app_role() = ANY (ARRAY['super_admin'::public.app_role, 'dept_admin'::public.app_role, 'faculty'::public.app_role, 'staff'::public.app_role, 'read_only'::public.app_role])
  );

DROP POLICY IF EXISTS templates_read_authenticated ON public.templates;
CREATE POLICY templates_read_authenticated ON public.templates
  FOR SELECT
  TO authenticated
  USING (
    current_app_role() = ANY (ARRAY['super_admin'::public.app_role, 'dept_admin'::public.app_role, 'faculty'::public.app_role, 'staff'::public.app_role, 'read_only'::public.app_role])
  );

DROP POLICY IF EXISTS app_settings_read_authenticated ON public.app_settings;
CREATE POLICY app_settings_read_authenticated ON public.app_settings
  FOR SELECT
  TO authenticated
  USING (
    current_app_role() = ANY (ARRAY['super_admin'::public.app_role, 'dept_admin'::public.app_role, 'faculty'::public.app_role, 'staff'::public.app_role, 'read_only'::public.app_role])
    OR (current_app_role() = 'student'::public.app_role AND key = 'notices')
  );

DROP POLICY IF EXISTS activity_logs_insert_authenticated ON public.activity_logs;
CREATE POLICY activity_logs_insert_authenticated ON public.activity_logs
  FOR INSERT
  TO authenticated
  WITH CHECK (
    current_app_role() IS NOT NULL
    AND (user_id = (SELECT auth.uid()) OR user_id IS NULL)
  );

-- Storage bucket read policy: preserve existing access and allow active student to read only own documents under students/<reg_no>/...
DROP POLICY IF EXISTS vault_docs_read_authenticated ON storage.objects;
CREATE POLICY vault_docs_read_authenticated ON storage.objects
  FOR SELECT
  TO authenticated
  USING (
    bucket_id = 'ysaicds-vault-documents'::text
    AND (
      current_app_role() = ANY (ARRAY['super_admin'::public.app_role, 'dept_admin'::public.app_role, 'staff'::public.app_role, 'read_only'::public.app_role])
      OR (
        current_app_role() = 'faculty'::public.app_role
        AND (
          name !~~ 'students/%'::text
          OR EXISTS (
            SELECT 1
            FROM public.faculty_student_assignments fsa
            WHERE fsa.student_reg_no = split_part(objects.name, '/'::text, 2)
              AND (
                fsa.faculty_user_id = (SELECT auth.uid())
                OR (COALESCE(fsa.faculty_id, '') <> '' AND fsa.faculty_id = current_faculty_id())
                OR (COALESCE(fsa.faculty_email, ''::text) <> ''::text AND lower(fsa.faculty_email) = lower(COALESCE((SELECT auth.jwt() ->> 'email'::text), ''::text)))
                OR EXISTS (
                  SELECT 1
                  FROM public.faculty f
                  WHERE f.faculty_id = fsa.faculty_id
                    AND COALESCE(f.email, ''::text) <> ''::text
                    AND lower(f.email) = lower(COALESCE((SELECT auth.jwt() ->> 'email'::text), ''::text))
                )
              )
          )
        )
      )
      OR (
        current_app_role() = 'student'::public.app_role
        AND split_part(objects.name, '/'::text, 1) = 'students'::text
        AND split_part(objects.name, '/'::text, 2) = current_student_reg_no()
      )
    )
  );
