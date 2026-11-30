import { demoAuth } from "@/lib/demo-auth";
import { apiErrorMessage, fetchWithUiNetworkError } from "@/lib/api-error-copy";

export type ApiRoom = { id: number; code: string; name: string; location: string; status: "ACTIVE" | "MAINTENANCE"; type: "THEORY" | "LAB" | "SELF_STUDY"; capacity: number };
export type ApiRoomWrite = Omit<ApiRoom, "id">;
export type ApiProfile = { id: number; code: string; name: string; email: string; faculty: string | null; roles: string[]; createdAt: string; verified: boolean; birthDate: string | null; phone: string | null; personalEmail: string | null; personalEmailVerified: boolean; className: string | null; entryYear: number | null };
export type ApiAdminUser = { id: number; code: string; name: string; email: string; faculty: string | null; role: "ADMIN" | "TEACHER" | "STUDENT"; verified: boolean };
export type ApiStudentFormImport = { total: number; imported: number; failed: number; rows: { line: number; name: string; personalEmail: string; intakeId: number | null; code: string | null; schoolEmail: string | null; error: string | null }[] };
export type ApiStudentIntake = { id: number; name: string; phone: string | null; birthDate: string | null; gender: string | null; personalEmail: string; facultyCode: string; faculty: string; entryYear: number; status: "PENDING" | "APPROVED" | "REJECTED"; userId: number | null; createdAt: string };

type RefreshResponse = { accessToken: string; expiresAt: string; id: number };
type LockManagerLike = { request<T>(name: string, callback: () => Promise<T>): Promise<T> };
let refreshPromise: Promise<string | null> | null = null;

async function rotateAccessToken(observed: ReturnType<typeof demoAuth.access>): Promise<string | null> {
  const rotate = async () => {
    const current = demoAuth.access();
    if (current && current.accessToken !== observed?.accessToken && current.expiresAt > Date.now() + 10_000)
      return current.accessToken;
    let response: Response | null = null;
    for (let attempt = 0; attempt < 5; attempt += 1) {
      response = await fetchWithUiNetworkError("/api/v1/auth/refresh", {
        method: "POST", headers: { "X-Auth-Request": "1" }, credentials: "same-origin",
      });
      if (response.status !== 409) break;
      await new Promise(resolve => window.setTimeout(resolve, 250 * (attempt + 1)));
    }
    if (!response) throw new Error("Không thể làm mới phiên đăng nhập.");
    if (response.status === 409) throw new Error("Phiên đăng nhập đang được làm mới. Vui lòng thử lại sau.");
    if (response.status === 401 || response.status === 403) return null;
    if (!response.ok) {
      const body = await response.json().catch(() => null) as { message?: string } | null;
      throw new Error(apiErrorMessage(response.status, body?.message, "/auth/refresh"));
    }
    const data = await response.json() as RefreshResponse;
    if (demoAuth.current()?.id !== data.id) {
      endLocalSession();
      throw new Error("Phiên đăng nhập đã được thay thế. Vui lòng đăng nhập lại.");
    }
    demoAuth.setAccess(data.accessToken, data.expiresAt);
    return data.accessToken;
  };

  const locks = (navigator as Navigator & { locks?: LockManagerLike }).locks;
  if (locks) return locks.request("smart-campus-auth-refresh", rotate);
  if (!refreshPromise) refreshPromise = rotate().finally(() => { refreshPromise = null; });
  return refreshPromise;
}

async function validAccessToken(): Promise<string | null> {
  const current = demoAuth.access();
  if (current && current.expiresAt > Date.now() + 30_000) return current.accessToken;
  return rotateAccessToken(current);
}

function endSession() {
  const role = demoAuth.current()?.role;
  void demoAuth.logout();
  window.location.assign(role === "ADMIN" ? "/admin/login" : "/login");
}

function endLocalSession() {
  const role = demoAuth.current()?.role;
  demoAuth.signOut();
  window.location.assign(role === "ADMIN" ? "/admin/login" : "/login");
}

export async function availableRooms(date: string, startTime: string, endTime: string): Promise<ApiRoom[]> {
  const params = new URLSearchParams({ date, startTime, endTime });
  const response = await fetchWithUiNetworkError(`/api/v1/rooms/availability?${params}`);
  if (!response.ok) {
    const body = await response.json().catch(() => null) as { message?: string; detail?: string } | null;
    throw new Error(apiErrorMessage(response.status, body?.message ?? body?.detail, "/rooms/availability"));
  }
  return response.json() as Promise<ApiRoom[]>;
}

async function api<T>(path: string, options?: RequestInit): Promise<T> {
  if (!demoAuth.current()) throw new Error("Vui lòng đăng nhập để tiếp tục.");
  let token = await validAccessToken();
  if (!token) { endSession(); throw new Error("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."); }
  let accessUsed = demoAuth.access();
  if (accessUsed && accessUsed.expiresAt > Date.now() + 10_000) {
    token = accessUsed.accessToken;
  } else {
    accessUsed = { accessToken: token, expiresAt: 0 };
  }
  const send = (accessToken: string) => fetchWithUiNetworkError(`/api/v1${path}`, { ...options, headers: { ...(options?.body instanceof FormData ? {} : { "Content-Type": "application/json" }), Authorization: `Bearer ${accessToken}`, ...options?.headers } });
  let response = await send(token);
  if (response.status === 401) {
    const refreshed = await rotateAccessToken(accessUsed);
    if (!refreshed) { endSession(); throw new Error("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."); }
    response = await send(refreshed);
    if (response.status === 401) { endSession(); throw new Error("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."); }
  }
  if (!response.ok) {
    const body = await response.json().catch(() => null) as { message?: string; detail?: string } | null;
    throw new Error(apiErrorMessage(response.status, body?.message ?? body?.detail, path, options?.method ?? "GET"));
  }
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}

export type ApiReservation = { id: number; userId: number; roomId: number; startTime: string; endTime: string; status: "PENDING" | "CONFIRMED" | "CANCELLED" | "REJECTED"; createdAt: string };
export type ApiClassSession = { id: number; bookingId: number; courseCode: string; title: string; roomId: number; startTime: string; endTime: string; calendarStatus?: "SCHEDULED" | "ABSENCE_PENDING" | "ABSENT" | "MAKEUP"; teacherId: number | null };
export type ApiSeat = { id: number; roomId: number; seatNumber: number; status: "AVAILABLE" | "PENDING" | "RESERVED" | "UNAVAILABLE" | "DISABLED" | "OCCUPIED" | "MAINTENANCE" };
export type ApiSeatReservation = { id: number; classSessionId: number; seatId: number; userId: number; roomId: number; status: string };
export type ApiSeatHold = { id: number; classSessionId: number; seatId: number; expiresAt: string };
export type ApiQr = { classSessionId: number; token: string; manualCode: string; expiresAt: string };
export type ApiCheckInMethod = "QR" | "MANUAL_CODE";
export type ApiAttendance = { id: number | null; classSessionId: number; userId: number; seatId: number; seatNumber: number; status: "PRESENT" | "NOT_CHECKED_IN" | "PENDING" | "LATE" | "ABSENT" | "EXCUSED"; checkedInAt: string | null; studentName: string | null };
export type ApiAbsenceRequest = { id: number; userId: number; classSessionId: number; type: "TEACHER" | "STUDENT"; reason: string; status: "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED"; reviewedBy: number | null; createdAt: string; reviewedAt: string | null };
export type ApiNotification = { id: number; title: string; message: string; type: string | null; bookingId: number | null; read: boolean; createdAt: string; targetTab: "absences" | "incidents" | null };
export type ApiResource = { id: number; roomId: number; name: string; type: string; quantity: number; status: "AVAILABLE" | "IN_USE" | "BROKEN" | "MAINTENANCE" };
export type ApiIncident = { id: number; roomId: number | null; roomCode: string | null; facultyCode: string | null; resourceId: number | null; reportedBy: number; reporterName: string; category: "PROJECTOR" | "AC" | "LIGHTING" | "SOUND" | "OTHER" | "SOFTWARE"; description: string; status: "OPEN" | "IN_PROGRESS" | "RESOLVED" | "REJECTED"; assignedTo: number | null; assignedTeam: "HARDWARE" | "SOFTWARE" | null; createdAt: string; resolvedAt: string | null };
export type ApiRoomSchedule = { bookingId: number; startTime: string; endTime: string; status: ApiReservation["status"] };
export const campusApi = {
  myProfile: () => api<ApiProfile>("/users/me"),
  updateProfile: (data: Pick<ApiProfile, "name" | "birthDate" | "phone" | "className" | "entryYear">) => api<ApiProfile>("/users/me", { method: "PATCH", body: JSON.stringify(data) }),
  requestPersonalEmailChange: (email: string, currentPassword: string) => api<void>("/users/me/personal-email-change", { method: "POST", body: JSON.stringify({ email, currentPassword }) }),
  changePassword: (currentPassword: string, newPassword: string) => api<void>("/users/me/password", { method: "POST", body: JSON.stringify({ currentPassword, newPassword }) }),
  teacherProfile: (id: number) => api<Pick<ApiProfile, "id" | "code" | "name" | "email" | "faculty">>(`/users/${id}/public`),
  user: (id: number) => api<ApiProfile>(`/users/${id}`),
  createTeachingSession: (data: { roomId: number; startTime: string; endTime: string; courseCode: string; title: string; makeup: boolean }) => api<{ reservation: ApiReservation; session: ApiClassSession }>("/classroom-reservations/with-session", { method: "POST", body: JSON.stringify(data) }),
  users: () => api<ApiAdminUser[]>("/users"),
  studentIntakes: () => api<ApiStudentIntake[]>("/intake/students"),
  retryStudentIntake: (id: number) => api<{ intake: ApiStudentIntake; code: string; schoolEmail: string }>(`/intake/students/${id}/retry`, { method: "POST" }),
  setStudentFaculty: (id: number, faculty: string) => api<ApiProfile>(`/users/${id}/faculty`, { method: "PATCH", body: JSON.stringify({ faculty }) }),
  inviteUser: (data: { code: string; name: string; email: string; role: "STUDENT" | "TEACHER"; faculty: string }) => api<{ id: number; email: string; role: string; faculty: string }>("/admin/invitations", { method: "POST", body: JSON.stringify(data) }),
  importStudentFormCsv: (file: File): Promise<ApiStudentFormImport> => {
    const body = new FormData(); body.append("file", file);
    return api<ApiStudentFormImport>("/intake/students/import", { method: "POST", body });
  },
  rooms: () => api<ApiRoom[]>("/rooms"),
  room: (id: number) => api<ApiRoom>(`/rooms/${id}`),
  createRoom: (data: ApiRoomWrite) => api<ApiRoom>("/rooms", { method: "POST", body: JSON.stringify(data) }),
  updateRoom: (id: number, data: ApiRoomWrite) => api<ApiRoom>(`/rooms/${id}`, { method: "PATCH", body: JSON.stringify(data) }),
  deleteRoom: (id: number) => api<void>(`/rooms/${id}`, { method: "DELETE" }),
  roomSchedule: (id: number, date: string) => api<ApiRoomSchedule[]>(`/rooms/${id}/schedule?date=${encodeURIComponent(date)}`),
  reservations: async () => [...await api<ApiReservation[]>("/classroom-reservations"), ...await api<ApiReservation[]>("/study-room-reservations")],
  reservation: (kind: "classroom" | "study", id: number) => api<ApiReservation>(`/${kind === "study" ? "study-room-reservations" : "classroom-reservations"}/${id}`),
  createReservation: (kind: "classroom" | "study", data: { roomId: number; startTime: string; endTime: string }) => api<ApiReservation>(`/${kind === "study" ? "study-room-reservations" : "classroom-reservations"}`, { method: "POST", body: JSON.stringify(data) }),
  cancelReservation: (kind: "classroom" | "study", id: number) => api<ApiReservation>(`/${kind === "study" ? "study-room-reservations" : "classroom-reservations"}/${id}/cancel`, { method: "PATCH" }),
  reviewReservation: (kind: "classroom" | "study", id: number, decision: "approve" | "reject") => api<ApiReservation>(`/${kind === "study" ? "study-room-reservations" : "classroom-reservations"}/${id}/${decision}`, { method: "PATCH" }),
  sessions: (date?: string) => api<ApiClassSession[]>(`/class-sessions${date ? `?date=${encodeURIComponent(date)}` : ""}`),
  sessionsBetween: (from: string, to: string) => api<ApiClassSession[]>(`/class-sessions?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
  session: (id: number) => api<ApiClassSession>(`/class-sessions/${id}`),
  createSession: (bookingId: number, courseCode: string, title: string, makeup = false) => api<ApiClassSession>("/class-sessions", { method: "POST", body: JSON.stringify({ bookingId, courseCode, title, makeup }) }),
  reportAbsence: (id: number, reason?: string) => api<ApiClassSession>(`/class-sessions/${id}/absence${reason ? `?reason=${encodeURIComponent(reason)}` : ""}`, { method: "PATCH" }),
  reviewAbsence: (id: number, decision: "approve" | "reject") => api<ApiClassSession>(`/class-sessions/${id}/absence/${decision}`, { method: "PATCH" }),
  absenceRequests: () => api<ApiAbsenceRequest[]>("/absence-requests"),
  requestStudentAbsence: (sessionId: number, reason: string) => api<ApiAbsenceRequest>(`/absence-requests/class-sessions/${sessionId}`, { method: "POST", body: JSON.stringify({ reason }) }),
  reviewStudentAbsence: (id: number, approve: boolean, note: string) => api<ApiAbsenceRequest>(`/absence-requests/${id}`, { method: "PATCH", body: JSON.stringify({ approve, note: note.trim() || null }) }),
  notifications: () => api<ApiNotification[]>("/notifications"),
  markAllNotificationsRead: () => api<{ updatedCount: number }>("/notifications/read-all", { method: "PATCH" }),
  resource: (id: number) => api<ApiResource>(`/resources/${id}`),
  markNotificationRead: (id: number) => api<ApiNotification>(`/notifications/${id}/read`, { method: "PATCH" }),
  resources: () => api<ApiResource[]>("/resources"),
  createResource: (roomId: number, body: { name: string; type: string; quantity: number; status: ApiResource["status"] }) => api<ApiResource>(`/resources/rooms/${roomId}`, { method: "POST", body: JSON.stringify(body) }),
  updateResource: (id: number, body: { name: string; type: string; quantity: number; status: ApiResource["status"] }) => api<ApiResource>(`/resources/${id}`, { method: "PATCH", body: JSON.stringify(body) }),
  deleteResource: (id: number) => api<void>(`/resources/${id}`, { method: "DELETE" }),
  incidents: () => api<ApiIncident[]>("/incidents"),
  reportIncident: (body: { roomId: number; resourceId: number | null; category: Exclude<ApiIncident["category"], "SOFTWARE">; description: string }) => api<ApiIncident>("/incidents", { method: "POST", body: JSON.stringify(body) }),
  updateIncident: (id: number, body: { status: ApiIncident["status"]; assignedTo?: number | null; assignedTeam?: ApiIncident["assignedTeam"] | "" }) => api<ApiIncident>(`/incidents/${id}`, { method: "PATCH", body: JSON.stringify(body) }),
  seats: (sessionId: number) => api<ApiSeat[]>(`/class-sessions/${sessionId}/seats`),
  mySeats: () => api<ApiSeatReservation[]>("/seat-reservations/mine"),
  mySeatHolds: () => api<ApiSeatHold[]>("/seat-reservations/mine/holds"),
  seatReservation: (id: number) => api<ApiSeatReservation>(`/seat-reservations/${id}`),
  chooseSeat: (classSessionId: number, seatId: number) => api<ApiSeatReservation>("/seat-reservations", { method: "POST", body: JSON.stringify({ classSessionId, seatId }) }),
  holdSeat: (classSessionId: number, seatId: number) => api<ApiSeatHold>("/seat-reservations/hold", { method: "POST", body: JSON.stringify({ classSessionId, seatId }) }),
  confirmSeat: (id: number) => api<ApiSeatReservation>(`/seat-reservations/${id}/confirm`, { method: "PATCH" }),
  cancelSeat: (id: number) => api<ApiSeatReservation>(`/seat-reservations/${id}/cancel`, { method: "PATCH" }),
  generateQr: (classSessionId: number) => api<ApiQr>(`/class-sessions/${classSessionId}/qr`, { method: "POST" }),
  checkIn: (code: string, classSessionId: number, method: ApiCheckInMethod) => api<ApiAttendance>("/attendance/check-in", { method: "POST", body: JSON.stringify({ code, classSessionId, method }) }),
  attendance: (classSessionId: number) => api<ApiAttendance[]>(`/attendance?classSessionId=${classSessionId}`),
  myAttendance: () => api<number[]>("/attendance/mine"),
  myAttendanceDetails: () => api<ApiAttendance[]>("/attendance/mine/details"),
  correctAttendance: (id: number, status: "PRESENT" | "LATE" | "ABSENT" | "EXCUSED", reason: string) => api<ApiAttendance>(`/attendance/${id}/status`, { method: "PATCH", body: JSON.stringify({ status, reason }) }),
  finalizeAttendance: (classSessionId: number) => api<{ classSessionId: number; markedAbsent: number }>(`/class-sessions/${classSessionId}/attendance/finalize`, { method: "POST" }),
  cancelAttendance: (id: number) => api<void>(`/attendance/${id}`, { method: "DELETE" }),
};
