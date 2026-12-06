import { APIRequestContext, expect } from '@playwright/test';
import { adminHeaders, authHeaders } from './api-auth';
import { getJson, postJson } from './api';

const CLASSROOM_TYPES = ['LAB', 'THEORY'];
const SLOT_HOURS_PER_DAY = 24;
const DAY_SPAN = 200_000;

let slotCursor = 0;

export const teacherAccount = () => ({
  email: process.env.TEST_TEACHER_EMAIL || 'teacher@smartcampus.test',
  password: process.env.TEST_TEACHER_PASSWORD || 'Teacher@123',
});

export const teacher2Account = () => ({
  email: process.env.TEST_TEACHER2_EMAIL || '',
  password: process.env.TEST_TEACHER2_PASSWORD || '',
});

/**
 * A one-hour grid: consecutive calls never share a room interval, so a fixture cannot be
 * rejected by the room exclusion constraint that several of these rules are meant to prove.
 */
export function isolatedSlot(durationMinutes = 45) {
  const index = ((Math.floor(Date.now() / 60_000) * 7 + slotCursor++) % DAY_SPAN);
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
