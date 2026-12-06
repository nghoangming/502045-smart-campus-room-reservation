import { test, expect } from '@playwright/test';
import { getJson, postJson } from '../../helpers/api';
import { reserveStudentSeat } from '../../helpers/booking-scenarios';
import { activeClassrooms, createApprovedSession, isolatedSlot } from '../../helpers/rule-scenarios';

test.describe('BR-28 Một yêu cầu đang chờ mỗi cặp', () => {
  test('a student cannot file a second absence request while one is pending', async ({ request }) => {
    const rooms = await activeClassrooms(request);
    test.skip(rooms.length < 1, 'the configured database must contain an ACTIVE classroom');

    const session = await createApprovedSession(request, {
      roomId: rooms[0].id, times: isolatedSlot(), label: 'duplicate student absence',
    });
    const { student } = await reserveStudentSeat(request, session.sessionId);

    const first = await postJson<{ id: number; status: string }>(
      request, `/absence-requests/class-sessions/${session.sessionId}`, { reason: 'Em bị sốt' }, student,
    );
    expect(first.res.status()).toBe(201);
    expect(first.body.status).toBe('PENDING');

    const second = await postJson(
      request, `/absence-requests/class-sessions/${session.sessionId}`, { reason: 'Em bận việc đột xuất' }, student,
    );
    expect(second.res.status()).toBe(409);

    const list = await getJson<Array<{ classSessionId: number; status: string }>>(
      request, '/absence-requests', student,
    );
    expect(list.body.filter((row) => row.classSessionId === session.sessionId)).toHaveLength(1);
  });

  test('a teacher cannot file a second absence report while one is pending', async ({ request }) => {
    const rooms = await activeClassrooms(request);
    test.skip(rooms.length < 1, 'the configured database must contain an ACTIVE classroom');

    const session = await createApprovedSession(request, {
      roomId: rooms[0].id, times: isolatedSlot(), label: 'duplicate teacher absence',
    });
    const report = `/api/v1/class-sessions/${session.sessionId}/absence?reason=Tr%E1%BA%A7n%20n%E1%BA%B5ng`;

    const first = await request.patch(report, { headers: session.owner });
    expect(first.status()).toBe(200);
    const second = await request.patch(report, { headers: session.owner });
    expect(second.status()).toBe(409);
  });
});
