-- Enforce column-level guard for custom accounts that have faculty.docs.upload = true
-- without faculty.edit or faculty.import permissions.
-- Applied to Supabase project xtgoexpjjsgdxksmqwzs (migration 20261223110125).

CREATE OR REPLACE FUNCTION public.guard_faculty_doc_only_updates()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $function$
BEGIN
  IF (SELECT auth.uid()) IS NOT NULL
     AND public.current_app_role() <> 'super_admin'::public.app_role
     AND NOT public.has_permission('faculty.edit'::text)
     AND NOT public.has_permission('faculty.import'::text) THEN
    IF NOT public.has_permission('faculty.docs.upload'::text) THEN
      RAISE EXCEPTION 'Forbidden: Missing permission to update faculty record or documents.'
        USING ERRCODE = '42501';
    END IF;

    IF NEW.faculty_id IS DISTINCT FROM OLD.faculty_id
       OR COALESCE(NEW.name, '') IS DISTINCT FROM COALESCE(OLD.name, '')
       OR COALESCE(NEW.email, '') IS DISTINCT FROM COALESCE(OLD.email, '')
       OR COALESCE(NEW.designation, '') IS DISTINCT FROM COALESCE(OLD.designation, '')
       OR COALESCE(NEW.department, '') IS DISTINCT FROM COALESCE(OLD.department, '')
       OR COALESCE(NEW.status, '') IS DISTINCT FROM COALESCE(OLD.status, '')
       OR NEW.seniority_order IS DISTINCT FROM OLD.seniority_order
       OR NEW.created_at IS DISTINCT FROM OLD.created_at
       OR COALESCE(NULLIF(NEW.profile_data->>'facultyId', ''), OLD.faculty_id)
          IS DISTINCT FROM COALESCE(NULLIF(OLD.profile_data->>'facultyId', ''), OLD.faculty_id)
       OR COALESCE(NULLIF(NEW.profile_data->>'name', ''), OLD.name, '')
          IS DISTINCT FROM COALESCE(NULLIF(OLD.profile_data->>'name', ''), OLD.name, '')
       OR COALESCE(NULLIF(NEW.profile_data->>'email', ''), OLD.email, '')
          IS DISTINCT FROM COALESCE(NULLIF(OLD.profile_data->>'email', ''), OLD.email, '')
       OR COALESCE(NULLIF(NEW.profile_data->>'designation', ''), OLD.designation, '')
          IS DISTINCT FROM COALESCE(NULLIF(OLD.profile_data->>'designation', ''), OLD.designation, '')
       OR COALESCE(NULLIF(NEW.profile_data->>'department', ''), OLD.department, '')
          IS DISTINCT FROM COALESCE(NULLIF(OLD.profile_data->>'department', ''), OLD.department, '')
       OR COALESCE(NULLIF(NEW.profile_data->>'status', ''), OLD.status, '')
          IS DISTINCT FROM COALESCE(NULLIF(OLD.profile_data->>'status', ''), OLD.status, '')
       OR COALESCE(NULLIF(NEW.profile_data->>'faculty_type', ''), CASE WHEN LOWER(COALESCE(OLD.department, '')) LIKE '%math%' THEN 'Mathematics' ELSE 'CSE' END)
          IS DISTINCT FROM COALESCE(NULLIF(OLD.profile_data->>'faculty_type', ''), CASE WHEN LOWER(COALESCE(OLD.department, '')) LIKE '%math%' THEN 'Mathematics' ELSE 'CSE' END)
       OR COALESCE(NEW.profile_data->>'mobile', '') IS DISTINCT FROM COALESCE(OLD.profile_data->>'mobile', '')
       OR COALESCE(NEW.profile_data->>'joiningDate', '') IS DISTINCT FROM COALESCE(OLD.profile_data->>'joiningDate', '')
       OR COALESCE(NEW.profile_data->>'qualification', '') IS DISTINCT FROM COALESCE(OLD.profile_data->>'qualification', '')
       OR COALESCE(NEW.profile_data->>'specialization', '') IS DISTINCT FROM COALESCE(OLD.profile_data->>'specialization', '')
       OR COALESCE(NEW.profile_data->>'officeDetails', '') IS DISTINCT FROM COALESCE(OLD.profile_data->>'officeDetails', '')
       OR COALESCE(NEW.profile_data->>'facultyType', '') IS DISTINCT FROM COALESCE(OLD.profile_data->>'facultyType', '')
       OR COALESCE(NEW.profile_data->>'tNo', '') IS DISTINCT FROM COALESCE(OLD.profile_data->>'tNo', '')
       OR COALESCE(NEW.profile_data->>'srNo', '') IS DISTINCT FROM COALESCE(OLD.profile_data->>'srNo', '')
       OR (COALESCE(NEW.profile_data, '{}'::jsonb) - ARRAY['documents', 'photo', 'createdAt', 'updatedAt', 'updated_at', 'department', 'status', 'facultyId', 'name', 'email', 'designation', 'faculty_type', 'seniorityOrder'])
          IS DISTINCT FROM (COALESCE(OLD.profile_data, '{}'::jsonb) - ARRAY['documents', 'photo', 'createdAt', 'updatedAt', 'updated_at', 'department', 'status', 'facultyId', 'name', 'email', 'designation', 'faculty_type', 'seniorityOrder']) THEN
      RAISE EXCEPTION 'Forbidden: Only faculty.edit or faculty.import permissions allow modifying faculty identity, designation, department, status, or core profile fields.'
        USING ERRCODE = '42501';
    END IF;
  END IF;

  RETURN NEW;
END;
$function$;

DROP TRIGGER IF EXISTS trg_guard_faculty_doc_only_updates ON public.faculty;
CREATE TRIGGER trg_guard_faculty_doc_only_updates
  BEFORE UPDATE ON public.faculty
  FOR EACH ROW
  EXECUTE FUNCTION public.guard_faculty_doc_only_updates();
