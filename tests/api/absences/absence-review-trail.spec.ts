import { test, expect } from '@playwright/test';
import { getJson, postJson } from '../../helpers/api';
import { reserveStudentSeat } from '../../helpers/booking-scenarios';
import { activeClassrooms, createApprovedSession, isolatedSlot } from '../../helpers/rule-scenarios';

test.describe('BR-29 Lưu vết quyết định', () => {
  test('a reviewed absence request records who decided and when', async ({ request }) => {
    const rooms = await activeClassrooms(request);
    test.skip(rooms.length < 1, 'the configured database must contain an ACTIVE classroom');

    const session = await createApprovedSession(request, {
      roomId: rooms[0].id, times: isolatedSlot(), label: 'absence review trail',
    });
    const { student } = await reserveStudentSeat(request, session.sessionId);
    const teacher = await getJson<{ id: number }>(request, '/users/me', session.owner);
    expect(teacher.res.status()).toBe(200);

    const created = await postJson<{ id: number; reviewedBy: number | null; reviewedAt: string | null }>(
      request, `/absence-requests/class-sessions/${session.sessionId}`, { reason: 'Em bị sốt' }, student,
    );
    expect(created.res.status()).toBe(201);
    expect(created.body.reviewedBy).toBeNull();
    expect(created.body.reviewedAt).toBeNull();

    const decidedAt = Date.now();
    const reviewed = await request.patch(`/api/v1/absence-requests/${created.body.id}`, {
      headers: session.owner, data: { approve: true, note: 'Giáo viên xác nhận nghỉ phép' },
    });
    expect(reviewed.status()).toBe(200);
    const trail = await reviewed.json() as { status: string; reviewedBy: number; reviewedAt: string };
    expect(trail.status).toBe('APPROVED');
    expect(trail.reviewedBy).toBe(teacher.body.id);
    expect(Math.abs(new Date(trail.reviewedAt).getTime() - decidedAt)).toBeLessThan(300_000);

    const list = await getJson<Array<{ id: number; reviewedBy: number; reviewedAt: string }>>(
      request, '/absence-requests', student,
    );
    expect(list.res.status()).toBe(200);
    const row = list.body.find((entry) => entry.id === created.body.id);
    expect(row?.reviewedBy).toBe(trail.reviewedBy);
    expect(row?.reviewedAt).toBe(trail.reviewedAt);
  });
});
