import { test, expect } from '@playwright/test';
import { authHeaders } from '../../helpers/api-auth';
import { getJson, postJson } from '../../helpers/api';
import { reserveStudentSeat } from '../../helpers/booking-scenarios';
import { activeClassrooms, createApprovedSession, isolatedSlot, teacher2Account } from '../../helpers/rule-scenarios';

test.describe('BR-15 Không trùng lịch học khi đặt ghế', () => {
  test('a student cannot hold seats in two overlapping class sessions', async ({ request }) => {
    test.skip(!process.env.TEST_TEACHER2_EMAIL, 'Set TEST_TEACHER2_EMAIL/PASSWORD to enable two-teacher coverage.');
    const rooms = await activeClassrooms(request);
    test.skip(rooms.length < 2, 'the configured database must contain two ACTIVE classrooms');
    const times = isolatedSlot();
    const first = await createApprovedSession(request, {
      roomId: rooms[0].id, times, label: 'overlap first session',
    });
    const second = await createApprovedSession(request, {
      roomId: rooms[1].id, times, label: 'overlap second session',
      owner: await authHeaders(request, teacher2Account()),
    });

    const { student, seatReservationId } = await reserveStudentSeat(request, first.sessionId);
    expect(seatReservationId).toBeTruthy();

    const seats = await getJson<Array<{ id: number; status: string }>>(
      request, `/class-sessions/${second.sessionId}/seats`, student,
    );
    expect(seats.res.status()).toBe(200);
    const free = seats.body.find((seat) => seat.status === 'AVAILABLE');
    expect(free, 'the overlapping session must still have a free seat').toBeTruthy();

    const clash = await postJson(request, '/seat-reservations', {
      classSessionId: second.sessionId, seatId: free!.id,
    }, student);
    expect(clash.res.status()).toBe(409);

    const mine = await getJson<Array<{ classSessionId: number }>>(request, '/seat-reservations/mine', student);
    expect(mine.body.filter((seat) => seat.classSessionId === second.sessionId)).toHaveLength(0);
  });
});
