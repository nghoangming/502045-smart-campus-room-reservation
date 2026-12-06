import { test, expect } from '@playwright/test';
import { authHeaders } from '../../helpers/api-auth';
import { getJson, postJson } from '../../helpers/api';
import { activeClassrooms, isolatedSlot, teacherAccount } from '../../helpers/rule-scenarios';

test.describe('BR-04 Một người — một lịch đang hiệu lực', () => {
  test('a teacher cannot own two overlapping bookings in different classrooms', async ({ request }) => {
    const rooms = await activeClassrooms(request);
    test.skip(rooms.length < 2, 'the configured database must contain two ACTIVE classrooms');
    const teacher = await authHeaders(request, teacherAccount());
    const times = isolatedSlot();

    const before = await getJson<Array<{ id: number }>>(request, '/classroom-reservations', teacher);
    expect(before.res.status()).toBe(200);

    const first = await postJson<{ id: number }>(
      request, '/classroom-reservations', { roomId: rooms[0].id, ...times }, teacher,
    );
    expect(first.res.status()).toBe(201);

    const second = await postJson<{ message?: string }>(
      request, '/classroom-reservations', { roomId: rooms[1].id, ...times }, teacher,
    );
    expect(second.res.status()).toBe(409);
    expect(second.body?.message).toBeTruthy();

    const after = await getJson<Array<{ id: number; roomId: number }>>(request, '/classroom-reservations', teacher);
    const created = after.body.filter((booking) => !before.body.some((seen) => seen.id === booking.id));
    expect(created.map((booking) => booking.roomId)).toEqual([rooms[0].id]);
  });
});
