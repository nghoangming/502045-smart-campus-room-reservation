import { test, expect } from '@playwright/test';
import { studentHeaders } from '../../helpers/api-auth';
import { getJson, postJson } from '../../helpers/api';
import { uniqueFutureSlot } from '../../helpers/booking-scenarios';

test('a new study-room reservation is automatically confirmed when its time slot is available', async ({ request }) => {
  const student = await studentHeaders(request);
  const { res: roomsResponse, body: rooms } = await getJson<Array<{ id: number; type: string }>>(
    request, '/rooms', student,
  );
  expect(roomsResponse.status()).toBe(200);
  const room = rooms.find((candidate) => candidate.type === 'SELF_STUDY');
  expect(room, 'test database must contain a SELF_STUDY room').toBeTruthy();
  const created = await postJson<{ id: number; status: string }>(request, '/study-room-reservations', {
    roomId: room!.id, ...uniqueFutureSlot(), note: 'Playwright auto-confirm fixture',
  }, student);
  expect(created.res.status()).toBe(201);
  expect(created.body.status).toBe('CONFIRMED');
});
