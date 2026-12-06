import { APIRequestContext, expect } from '@playwright/test';
import { adminHeaders, authHeaders } from './api-auth';
import { getJson, postJson } from './api';

const CLASSROOM_TYPES = ['LAB', 'THEORY'];
const SLOT_HOURS_PER_DAY = 24;
const DAY_SPAN = 60_000;

// Differing bases keep separate spec files from choosing the same room interval,
// which would make one fixture reject another with the room exclusion constraint.
const slotBase = Math.floor(Math.random() * DAY_SPAN);
let slotCursor = 0;

export const teacherPassword = () => process.env.TEST_TEACHER_PASSWORD || 'Teacher@123';

export const teacherAccount = () => ({
  email: process.env.TEST_TEACHER_EMAIL || 'teacher@smartcampus.test',
  password: teacherPassword(),
});

// Provisioned separately from the QR teachers because those accounts have
// bookings in the current time window used by deadline tests.
export const deadlineTeacherAccount = () => ({
  email: 'teacher-deadline@smartcampus.test',
  password: teacherPassword(),
});

/**
 * A one-hour grid: consecutive calls never share a room interval, so a fixture cannot be
 * rejected by the room exclusion constraint that several of these rules are meant to prove.
 */
export function isolatedSlot(durationMinutes = 45) {
  const index = (slotBase + slotCursor++) % DAY_SPAN;
  const start = new Date();
  start.setUTCDate(start.getUTCDate() + 200 + Math.floor(index / SLOT_HOURS_PER_DAY));
  start.setUTCHours(index % SLOT_HOURS_PER_DAY, 0, 0, 0);
  return {
    startTime: start.toISOString(),
    endTime: new Date(start.getTime() + durationMinutes * 60_000).toISOString(),
  };
}

/** A window measured from the wall clock, for rules compared against `clock_timestamp()`. */
export function startingIn(minutes: number, durationMinutes = 45) {
  const start = new Date(Date.now() + minutes * 60_000);
  return {
    startTime: start.toISOString(),
    endTime: new Date(start.getTime() + durationMinutes * 60_000).toISOString(),
  };
}

export async function activeClassrooms(request: APIRequestContext) {
  const { res, body } = await getJson<Array<{ id: number; type: string; status: string }>>(
    request, '/rooms', await adminHeaders(request),
  );
  expect(res.status()).toBe(200);
  return body.filter((room) => CLASSROOM_TYPES.includes(room.type) && room.status === 'ACTIVE');
}

/**
 * The attendance fixtures already own the seeded classrooms around the current hour,
 * so rules measured against "now" need a room nobody else can occupy.
 * RoomWriteService derives the room type from the code prefix, hence the leading "B".
 */
export async function createClassroom(request: APIRequestContext, label: string) {
  const code = `B${Date.now()}${Math.floor(Math.random() * 1000)}`.slice(0, 20);
  const created = await postJson<{ id: number }>(
    request, '/rooms', {
      code, name: `Playwright ${label}`.slice(0, 100), location: 'Playwright only',
      status: 'ACTIVE', type: 'THEORY', capacity: 3,
    }, await adminHeaders(request),
  );
  expect(created.res.status(), `isolated classroom ${code}`).toBe(201);
  return created.body.id;
}

export async function createApprovedSession(
  request: APIRequestContext,
  options: {
    roomId: number;
    times: { startTime: string; endTime: string };
    label: string;
    owner?: Record<string, string>;
  },
) {
  const owner = options.owner ?? (await authHeaders(request, teacherAccount()));
  const admin = await adminHeaders(request);
  const created = await postJson<{ reservation: { id: number }; session: { id: number } }>(
    request, '/classroom-reservations/with-session', {
      roomId: options.roomId,
      ...options.times,
      courseCode: `QA${Date.now().toString().slice(-8)}`,
      title: `Playwright ${options.label}`,
      makeup: false,
    }, owner,
  );
  expect(created.res.status(), `session fixture "${options.label}"`).toBe(201);
  const approved = await request.patch(
    `/api/v1/classroom-reservations/${created.body.reservation.id}/approve`, { headers: admin },
  );
  expect(approved.status()).toBe(200);
  return { owner, admin, reservationId: created.body.reservation.id, sessionId: created.body.session.id };
}
