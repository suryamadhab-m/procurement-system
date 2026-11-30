# Users, Audit Log and Notifications — Milestone 2

**Owner:** Amar · **Modules:** 2 (Workflow support) and 5 (Security foundation) · **Merged in:** PR #11
**Code:** `UserController`, `AuditLogController`, `NotificationController`, `UserService`,
`AuditLogService`, `AuditQueryService`, `NotificationService`, `NotificationInboxService`,
entities `AuditLog`, `Notification`

## 1. What it does

| Part | Purpose |
|---|---|
| **Users and roles** | Who works in the system, their department, their manager (= level-1 approver) and their roles |
| **Audit log** | A permanent record of who did what and when — every supplier, requisition and approval action |
| **Notifications** | In-app messages: an approver is told a request is waiting; a requester is told it was approved, rejected or returned |

The audit log and notifications are **shared services**: the supplier module, requisition workflow and
approval engine call them, so every module records and notifies the same way.

## 2. Endpoints

| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/api/users` | Anyone | List users with department, manager and roles (never the password) |
| GET | `/api/users/{id}` | Anyone | One user |
| POST | `/api/admin/users` | ADMIN | Create a user (password stored as a BCrypt hash) |
| PUT | `/api/admin/users/{id}/roles` | ADMIN | Replace a user's roles |
| GET | `/api/audit-logs?entityType=&entityId=` | ADMIN, FINANCE | History of one record, newest first |
| GET | `/api/notifications` | The user (X-User-Id) | My notifications, newest first |
| PATCH | `/api/notifications/{id}/read` | Owner only | Mark one of my notifications as read |

### Example – create a user
`POST /api/admin/users` · header `X-User-Id: 5` (Admin)
```json
{
  "employeeCode": "EMP-003",
  "fullName": "Sneha Patra",
  "email": "sneha.patra@demo.local",
  "password": "Welcome@123",
  "departmentId": 1,
  "managerId": 1,
  "roles": ["EMPLOYEE"]
}
```
The response contains the new user without any password field.

### Example – audit history of a requisition
`GET /api/audit-logs?entityType=REQUISITION&entityId=1` · header `X-User-Id: 4` (Finance) →
CREATE, SUBMIT, APPROVAL_STARTED, APPROVE_L1, APPROVE_L2, APPROVE_L3, APPROVED — each with the acting user and time.

## 3. Rules

| Rule | Result if broken |
|---|---|
| Employee code, full name, valid email, password 8–72 characters, department and at least one role required | 400 |
| Employee code and email must be unique | 409 |
| Only ADMIN can create users or change roles | 403 |
| Only ADMIN and FINANCE can read audit logs | 403 |
| A user can only mark their **own** notifications as read | 403 |
| Unknown user / notification | 404 |
| Passwords are hashed with **BCrypt** and never returned by any API | — |

## 4. How other modules use these services

| Service method | Called by | Example |
|---|---|---|
| `AuditLogService.log(entityType, entityId, action, userId, details)` | Suppliers, requisitions, approval engine | `log("SUPPLIER", 25, "STATUS_CHANGE", 3, "ACTIVE to BLACKLISTED")` |
| `NotificationService.notifyUser(...)` | Approval engine | Tell Anita (L1) a request is waiting; tell Rahul it was approved |
| `NotificationService.notifyRole(...)` | Approval engine | Tell every FINANCE user a level-3 approval is waiting |

These method signatures were fixed in the shared foundation (PR #8) so every module could call them
before Amar's implementation was merged.

## 5. Data

| Table | Use |
|---|---|
| `users`, `user_roles`, `roles` | Users, their roles (EMPLOYEE, MANAGER, PROCUREMENT_OFFICER, FINANCE, ADMIN), department and manager |
| `audit_logs` | entity type, entity id, action, performed by, details, time |
| `notifications` | user, type, title, message, related requisition, read / unread |

Sample users (fake demo data): Anita (1, IT manager), Karan (2, HR manager), Vikram (3, procurement),
Neha (4, finance), Admin (5), Rahul (6, IT employee → Anita), Priya (7, HR employee → Karan).

## 6. Tests

| Test class | Test | Proves |
|---|---|---|
| UserServiceTest | employeeCannotCreateUser | Only ADMIN can create users (403) |
| UserServiceTest | duplicateEmailIsRejected | Duplicate email → 409 |
| UserServiceTest | passwordIsStoredAsHash | Password saved as a BCrypt hash, not plain text |
| AuditNotificationServiceTest | logSavesOneAuditRow | `log()` writes one audit row with all fields |
| AuditNotificationServiceTest | notifyUserSavesAnUnreadNotification | `notifyUser()` creates an unread notification |
| AuditNotificationServiceTest | notifyRoleReachesEveryUserWithThatRole | `notifyRole()` notifies every active user with the role |

All tests pass with the full suite (right-click `src/test/java` → **Run 'All Tests'**).

## 7. Planned next

- **Milestone 4:** JWT login replaces the temporary `X-User-Id` header; Spring Security enforces the
  same role rules on every endpoint.
- **Email notifications:** the `email_sent` column is ready for sending the same notifications by email (SMTP).