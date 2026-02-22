# AGENT_GUIDE

## 1) Project Goal Summary
DWPS Admission Inquiry is an Android app for managing school admission inquiries end-to-end: capturing leads, tracking follow-ups, assigning and executing field tasks, and reporting team performance with role-based access.

## 2) Roles Summary
- Admin: Full access to all modules, user management, reporting, and oversight.
- School Staff: Manage admission inquiries and follow-up activities from school operations side.
- Field Staff: Execute assigned follow-ups/tasks in the field and update outcomes.

## 3) Modules Summary
- Dashboard: High-level metrics, pending items, and operational snapshots.
- Leads: Lead capture, filtering, and follow-up planning.
- Tasks: Task assignment and execution tracking (Field Staff + Admin only).
- Users: User and role management (Admin only).
- Performance: Staff and process performance reporting (Admin only).

## 4) Data Model Plan (Names + Key Fields)
- Lead: `phone` (primary key), lead name, status, source, assigned staff, created/updated timestamps.
- Student: `id`, lead phone reference, student details (name/class/address), guardian information.
- FollowUp: `id`, lead phone reference, due date/time, notes, status, follow-up type.
- Task: `id`, title, description, assigned user, due date/time, status, created/updated timestamps.
- TaskStatusLog: `id`, task id reference, previous status, new status, changed at, changed by, optional location.
- User: `userId`, full name, role, phone, active flag, created/updated timestamps.

## 5) Offline-First + Sync Plan (High Level)
- Field staff workflows must function offline using local Room storage.
- Local writes remain source-of-truth during offline sessions.
- Manual sync and best-effort auto sync run through Firebase Firestore.
- Sync uploads local `PENDING/FAILED/DELETED` rows, downloads remote updates by `updatedAt`, and applies last-write-wins.
- Dedupe uses `serverId` for all entities and immutable `phone` for leads.
- Soft deletes are synced using `isDeleted=true` and retained locally.

## 6) Coding Standards for Future Steps
- Java only (no Kotlin).
- XML layouts only (no Compose).
- MVVM + Repository + Room pattern.
- Fragments for app screens.
- Consistent naming conventions for classes, layouts, IDs, and resources.
- No hardcoded colors in layouts/classes; always use resource references.

## 7) Navigation Rules
- Drawer navigation for top-level pages.
- Toolbar back arrow for inner pages.
- No bottom tabs/bottom navigation.
- Users screen is ADMIN-only and non-admin access must redirect to Dashboard with an access denied message.

## 8) UI Consistency Rules
- Always use shared XML components from the common UI set for toolbar, buttons, inputs, dropdowns, cards, and empty states.
- Use the same primary and secondary button styles everywhere.
- Use one consistent dropdown style everywhere.
- Inner screens must always show a toolbar back arrow.
- Drawer overlay behavior is allowed only on top-level screens.
- App orientation is portrait only (phone-first UI).

## 9) Sync & Dedupe Rules
- Every Room table must include `serverId`, `syncStatus`, `isDeleted`, `lastSyncedAt`, `createdAt`, and `updatedAt`.
- Dedupe by `serverId` whenever it is present.
- Leads additionally dedupe by immutable business key `phone`.
- Use soft delete only (`isDeleted=true`, `syncStatus=DELETED`) and do not hard-delete local rows before sync completes.

## 10) Firebase Setup Note
- Place `google-services.json` at `/Users/rniranjan/PersonalProject/DWPSHostelIKnquiry/app/google-services.json`.
- Build is configured to compile even when the file is absent (plugin applies conditionally), but Firestore/Auth runtime sync requires a valid file.

## 11) Role-based Access & Sync Scoping
- ADMIN sync scope:
  - Upload/download all collections: `users`, `leads`, `students`, `followups`, `tasks`, `taskStatusLogs`.
- FIELD_STAFF sync scope:
  - Leads: only rows where `createdByUserId == currentUserId`.
  - Tasks: only rows where `assignedToUserId == currentUserId`.
  - Students and Follow-ups: only records linked to field staff leads using denormalized `leadCreatedByUserId == currentUserId`.
  - Task status logs: only logs for tasks assigned to the current field user (via `taskServerId` mapping).
  - No `users` collection sync access.
- SCHOOL_STAFF sync scope (shared inbox policy):
  - Full leads/students/followups sync for collaboration.
  - No tasks, task status logs, or users sync.
- Firestore denormalization for scoped queries:
  - `students` documents include `leadPhone` and `leadCreatedByUserId`.
  - `followups` documents include `leadPhone` and `leadCreatedByUserId`.
- User role source:
  - Role is fetched from `users/{uid}.role` when available and cached in local session for sync scoping.
