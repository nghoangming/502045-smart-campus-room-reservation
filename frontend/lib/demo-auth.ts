import { apiErrorMessage, fetchWithUiNetworkError } from "@/lib/api-error-copy";

export type Role = "ADMIN" | "TEACHER" | "STUDENT";
export type DemoAccount = { id: number; name: string; email: string; role: Role };
type LoginResponse = { accessToken: string; expiresAt: string; id: number; name: string; email: string; roles: string[] };
type StoredSession = { account: DemoAccount };
type AccessSession = { accessToken: string; expiresAt: number };

const SESSION_KEY = "tdtu-campus-auth-session";
let accessSession: AccessSession | null = null;
const authChannel = typeof window !== "undefined" && typeof BroadcastChannel !== "undefined"
  ? new BroadcastChannel("smart-campus-auth") : null;
export const demoAccounts: Array<{ email: string; password: string; role: Role; name: string }> = [
  { email: "admin@smartcampus.test", password: "Admin@123", role: "ADMIN", name: "Campus Administrator" },
  { email: "teacher@smartcampus.test", password: "Teacher@123", role: "TEACHER", name: "Demo Teacher" },
  { email: "student@smartcampus.test", password: "Student@123", role: "STUDENT", name: "Demo Student" },
];

if (authChannel) authChannel.onmessage = () => {
  const role = stored()?.account.role;
  clearLocalSession();
  if (role) window.location.assign(role === "ADMIN" ? "/admin/login" : "/login");
};

function stored(): StoredSession | null {
  try {
    const raw = sessionStorage.getItem(SESSION_KEY);
    if (!raw) return null;
    const value = JSON.parse(raw) as StoredSession;
    if (!value.account?.role || !value.account.id) {
      sessionStorage.removeItem(SESSION_KEY);
      return null;
    }
    const legacy = value as StoredSession & { accessToken?: unknown; expiresAt?: unknown };
    if (legacy.accessToken || legacy.expiresAt)
      sessionStorage.setItem(SESSION_KEY, JSON.stringify({ account: value.account } satisfies StoredSession));
    return value;
  } catch { return null; }
}

function clearLocalSession() {
  accessSession = null;
  try { sessionStorage.removeItem(SESSION_KEY); } catch { /* storage can be unavailable in restricted browsers */ }
}

export const demoAuth = {
  async signIn(email: string, password: string, requestedRole: Role): Promise<DemoAccount> {
    clearLocalSession();
    const response = await fetchWithUiNetworkError("/api/v1/auth/login", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: email.trim(), password }),
    });
    if (!response.ok) {
      const body = await response.json().catch(() => null) as { message?: string; detail?: string } | null;
      throw new Error(apiErrorMessage(response.status, body?.message ?? body?.detail, "/auth/login") || "Không thể đăng nhập. Kiểm tra email và mật khẩu.");
    }
    const data = await response.json() as LoginResponse;
    authChannel?.postMessage({ type: "session-replaced" });
    if (!data.roles.includes(requestedRole)) {
      try {
        await fetchWithUiNetworkError("/api/v1/auth/logout", { method: "POST", headers: { "X-Auth-Request": "1" } });
      } catch { /* the login error remains the user-facing result */ }
      throw new Error("Tài khoản không có vai trò đã chọn.");
    }
    const account: DemoAccount = { id: data.id, name: data.name, email: data.email, role: requestedRole };
    accessSession = { accessToken: data.accessToken, expiresAt: new Date(data.expiresAt).getTime() };
    sessionStorage.setItem(SESSION_KEY, JSON.stringify({ account } satisfies StoredSession));
    return account;
  },
  current(): DemoAccount | null { return stored()?.account ?? null; },
  access(): AccessSession | null { return accessSession; },
  setAccess(accessToken: string, expiresAt: string) {
    accessSession = { accessToken, expiresAt: new Date(expiresAt).getTime() };
  },
  signOut() { clearLocalSession(); },
  async logout() {
    try {
      await fetchWithUiNetworkError("/api/v1/auth/logout", {
        method: "POST", headers: { "X-Auth-Request": "1" },
      });
    } catch { /* clear the local account even when the backend cannot be reached */ }
    clearLocalSession();
    authChannel?.postMessage({ type: "signed-out" });
  },
};
export const rolePath = (role: Role) => `/${role.toLowerCase()}`;
