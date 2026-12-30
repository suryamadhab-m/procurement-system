import { useCallback, useEffect, useMemo, useState } from "react";
import { Plus, Search, ShieldCheck, UserCheck, UserX } from "lucide-react";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Button from "../components/ui/Button";
import Dialog from "../components/ui/Dialog";
import { LoadingCard } from "../components/ui/Skeleton";
import { useToast } from "../components/ui/toastContext";
import { useCurrentUser } from "../components/layout/userContext";
import { ROLE_LABELS } from "../lib/roles";

const INPUT = "h-10 w-full rounded-lg border border-line px-3 outline-none focus:border-amber";
// Supplier portal logins are made when Admin approves a supplier, so the Supplier role is not offered here.
const STAFF_ROLES = ["EMPLOYEE", "MANAGER", "PROCUREMENT_OFFICER", "FINANCE", "ADMIN"];
const EMPTY_FORM = {
  employeeCode: "",
  fullName: "",
  email: "",
  departmentId: "",
  managerId: "",
  roles: ["EMPLOYEE"],
  password: "",
};

// Admin: everyone who can sign in; add staff users, change roles, deactivate people who leave.
export default function Users() {
  const toast = useToast();
  const me = useCurrentUser();
  const [users, setUsers] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState("");
  const [showAdd, setShowAdd] = useState(false);
  const [form, setForm] = useState(EMPTY_FORM);
  const [rolesFor, setRolesFor] = useState(null);
  const [roleDraft, setRoleDraft] = useState([]);
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      const [usersResponse, departmentsResponse] = await Promise.all([
        api.get("/users"),
        api.get("/master/departments"),
      ]);
      setUsers(unwrap(usersResponse) || []);
      setDepartments(departmentsResponse.data || []);
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setLoading(false);
    }
  }, [toast]);

  useEffect(() => {
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load]);

  const managers = useMemo(
    () => users.filter((user) => user.isActive && user.roles?.includes("MANAGER")),
    [users]
  );

  const shown = useMemo(() => {
    const term = search.trim().toLowerCase();
    if (!term) return users;
    return users.filter((user) =>
      [user.employeeCode, user.fullName, user.email, user.department]
        .filter(Boolean)
        .some((value) => value.toLowerCase().includes(term))
    );
  }, [users, search]);

  const toggle = (list, role) => (list.includes(role) ? list.filter((r) => r !== role) : [...list, role]);

  const addUser = async (event) => {
    event.preventDefault();
    if (form.roles.length === 0) {
      toast("Choose at least one role.", "error");
      return;
    }
    setSaving(true);
    try {
      await api.post("/admin/users", {
        ...form,
        departmentId: form.departmentId ? Number(form.departmentId) : null,
        managerId: form.managerId ? Number(form.managerId) : null,
      });
      toast(
        form.password
          ? `${form.fullName} added. Give them their first password.`
          : `${form.fullName} added. They set their password with Forgot password (an email explains how).`
      );
      setShowAdd(false);
      setForm(EMPTY_FORM);
      await load();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  const openRoles = (user) => {
    setRolesFor(user);
    setRoleDraft(user.roles || []);
  };

  const saveRoles = async () => {
    if (roleDraft.length === 0) {
      toast("Choose at least one role.", "error");
      return;
    }
    setSaving(true);
    try {
      await api.put(`/admin/users/${rolesFor.id}/roles`, { roles: roleDraft });
      toast(`Roles updated for ${rolesFor.fullName}.`);
      setRolesFor(null);
      await load();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  const setActive = async (user, active) => {
    setSaving(true);
    try {
      await api.patch(`/admin/users/${user.id}/active`, { active });
      toast(active ? `${user.fullName} can sign in again.` : `${user.fullName} is deactivated and cannot sign in.`);
      await load();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  const field = (key) => ({
    value: form[key],
    onChange: (event) => setForm((previous) => ({ ...previous, [key]: event.target.value })),
  });

  return (
    <div className="space-y-6">
      <PageHeader
        title="Users"
        subtitle="Staff who can sign in, their department and roles. Supplier logins appear after Admin approves a supplier."
        actions={
          <Button icon={Plus} onClick={() => setShowAdd(true)}>
            Add user
          </Button>
        }
      />

      <Card>
        <label className="relative mb-4 block max-w-sm">
          <Search size={16} className="absolute left-3 top-3 text-muted" aria-hidden="true" />
          <input
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Search name, email, code or department"
            className={`${INPUT} pl-9`}
            aria-label="Search users"
          />
        </label>

        {loading ? (
          <LoadingCard label="Loading users" rows={6} />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[820px] text-left text-sm">
              <thead className="border-b border-line text-xs uppercase tracking-wide text-muted">
                <tr>
                  <th className="px-3 py-3">User</th>
                  <th className="px-3 py-3">Department</th>
                  <th className="px-3 py-3">Manager</th>
                  <th className="px-3 py-3">Roles</th>
                  <th className="px-3 py-3">Status</th>
                  <th className="px-3 py-3">Actions</th>
                </tr>
              </thead>
              <tbody>
                {shown.map((user) => {
                  const supplierLogin = user.roles?.includes("SUPPLIER");
                  const isMe = me?.id === user.id;
                  return (
                    <tr key={user.id} className="border-b border-line last:border-0">
                      <td className="px-3 py-4">
                        <p className="font-semibold text-ink">{user.fullName}</p>
                        <p className="text-xs text-muted">
                          {user.employeeCode} · {user.email}
                        </p>
                      </td>
                      <td className="px-3 py-4">{user.department || "—"}</td>
                      <td className="px-3 py-4">{user.managerName || "—"}</td>
                      <td className="px-3 py-4">
                        <div className="flex flex-wrap gap-1">
                          {(user.roles || []).map((role) => (
                            <span key={role} className="rounded-full bg-sand px-2 py-0.5 text-xs font-medium text-ink">
                              {ROLE_LABELS[role] ?? role}
                            </span>
                          ))}
                        </div>
                      </td>
                      <td className="px-3 py-4">
                        {user.isActive ? (
                          <span className="text-xs font-semibold text-green-700">Active</span>
                        ) : (
                          <span className="text-xs font-semibold text-danger">Deactivated</span>
                        )}
                      </td>
                      <td className="px-3 py-4">
                        {supplierLogin ? (
                          <span className="text-xs text-muted">Managed from Suppliers</span>
                        ) : (
                          <div className="flex flex-wrap gap-2">
                            <Button variant="secondary" className="h-9" icon={ShieldCheck} onClick={() => openRoles(user)}>
                              Roles
                            </Button>
                            {user.isActive ? (
                              <Button
                                variant="danger"
                                className="h-9"
                                icon={UserX}
                                disabled={isMe || saving}
                                title={isMe ? "You cannot deactivate your own account" : undefined}
                                onClick={() => setActive(user, false)}
                              >
                                Deactivate
                              </Button>
                            ) : (
                              <Button
                                variant="success"
                                className="h-9"
                                icon={UserCheck}
                                disabled={saving}
                                onClick={() => setActive(user, true)}
                              >
                                Activate
                              </Button>
                            )}
                          </div>
                        )}
                      </td>
                    </tr>
                  );
                })}
                {shown.length === 0 && (
                  <tr>
                    <td colSpan={6} className="px-3 py-8 text-center text-muted">
                      No users match your search.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <Dialog
        open={showAdd}
        title="Add user"
        onClose={() => setShowAdd(false)}
        width={600}
      >
        <form onSubmit={addUser} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block space-y-1">
              <span className="text-sm font-medium text-ink">Employee code *</span>
              <input {...field("employeeCode")} required maxLength={30} placeholder="e.g. EMP-010" className={INPUT} />
            </label>
            <label className="block space-y-1">
              <span className="text-sm font-medium text-ink">Full name *</span>
              <input {...field("fullName")} required maxLength={120} placeholder="e.g. Priya Das" className={INPUT} />
            </label>
            <label className="block space-y-1 sm:col-span-2">
              <span className="text-sm font-medium text-ink">Email *</span>
              <input {...field("email")} type="email" required maxLength={150} placeholder="e.g. priya.das@demo.local" className={INPUT} />
            </label>
            <label className="block space-y-1">
              <span className="text-sm font-medium text-ink">Department *</span>
              <select {...field("departmentId")} required className={INPUT}>
                <option value="">Select department</option>
                {departments.map((department) => (
                  <option key={department.id} value={department.id}>
                    {department.name}
                  </option>
                ))}
              </select>
            </label>
            <label className="block space-y-1">
              <span className="text-sm font-medium text-ink">Reporting manager</span>
              <select {...field("managerId")} className={INPUT}>
                <option value="">None</option>
                {managers.map((manager) => (
                  <option key={manager.id} value={manager.id}>
                    {manager.fullName} ({manager.department || "no department"})
                  </option>
                ))}
              </select>
            </label>
          </div>

          <fieldset className="space-y-2">
            <legend className="text-sm font-medium text-ink">Roles *</legend>
            <div className="flex flex-wrap gap-3">
              {STAFF_ROLES.map((role) => (
                <label key={role} className="flex items-center gap-2 text-sm">
                  <input
                    type="checkbox"
                    className="h-4 w-4"
                    checked={form.roles.includes(role)}
                    onChange={() => setForm((previous) => ({ ...previous, roles: toggle(previous.roles, role) }))}
                  />
                  {ROLE_LABELS[role]}
                </label>
              ))}
            </div>
          </fieldset>

          <label className="block space-y-1">
            <span className="text-sm font-medium text-ink">First password (optional)</span>
            <input
              {...field("password")}
              type="password"
              minLength={8}
              maxLength={72}
              autoComplete="new-password"
              placeholder="Leave empty: they set it with Forgot password"
              className={INPUT}
            />
            <span className="block text-xs text-muted">
              Left empty, the user gets an email explaining how to set their own password.
            </span>
          </label>

          <div className="flex justify-end gap-3 pt-2">
            <Button type="button" variant="secondary" onClick={() => setShowAdd(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={saving}>
              Add user
            </Button>
          </div>
        </form>
      </Dialog>

      <Dialog
        open={Boolean(rolesFor)}
        title={rolesFor ? `Roles for ${rolesFor.fullName}` : ""}
        onClose={() => setRolesFor(null)}
      >
        <div className="space-y-4">
          <div className="flex flex-wrap gap-3">
            {STAFF_ROLES.map((role) => (
              <label key={role} className="flex items-center gap-2 text-sm">
                <input
                  type="checkbox"
                  className="h-4 w-4"
                  checked={roleDraft.includes(role)}
                  onChange={() => setRoleDraft((previous) => toggle(previous, role))}
                />
                {ROLE_LABELS[role]}
              </label>
            ))}
          </div>
          <div className="flex justify-end gap-3">
            <Button type="button" variant="secondary" onClick={() => setRolesFor(null)}>
              Cancel
            </Button>
            <Button onClick={saveRoles} loading={saving}>
              Save roles
            </Button>
          </div>
        </div>
      </Dialog>
    </div>
  );
}
