import { test, expect } from '@playwright/test';
import { postJson } from '../../helpers/api';
import { reserveStudentSeat } from '../../helpers/booking-scenarios';
import { activeClassrooms, createApprovedSession, startingIn } from '../../helpers/rule-scenarios';

test.describe('BR-25 Ngưỡng thời gian gửi báo vắng', () => {
  test('a student cannot file an absence request inside the last 15 minutes', async ({ request }) => {
    const rooms = await activeClassrooms(request);
    test.skip(rooms.length < 2, 'the configured database must contain two ACTIVE classrooms');

    const late = await createApprovedSession(request, {
      roomId: rooms[0].id, times: startingIn(10), label: 'absence deadline closed',
    });
    const lateSeat = await reserveStudentSeat(request, late.sessionId);
    const rejected = await postJson(
      request, `/absence-requests/class-sessions/${late.sessionId}`, { reason: 'Em bị sốt' }, lateSeat.student,
    );
    expect(rejected.res.status()).toBe(400);

    const open = await createApprovedSession(request, {
      roomId: rooms[0].id, times: startingIn(180), label: 'absence deadline open',
    });
    const openSeat = await reserveStudentSeat(request, open.sessionId);
    const accepted = await postJson<{ status: string }>(
      request, `/absence-requests/class-sessions/${open.sessionId}`, { reason: 'Em bị sốt' }, openSeat.student,
    );
    expect(accepted.res.status()).toBe(201);
    expect(accepted.body.status).toBe('PENDING');
  });

  test('a teacher cannot report absence inside the last hour', async ({ request }) => {
    const rooms = await activeClassrooms(request);
    test.skip(rooms.length < 2, 'the configured database must contain two ACTIVE classrooms');

    const near = await createApprovedSession(request, {
      roomId: rooms[1].id, times: startingIn(30), label: 'teacher deadline closed',
    });
    const rejected = await request.patch(
      `/api/v1/class-sessions/${near.sessionId}/absence?reason=Tr%E1%BA%A7n%20n%E1%BA%B5ng`, { headers: near.owner },
    );
    expect(rejected.status()).toBe(400);
  });
});
