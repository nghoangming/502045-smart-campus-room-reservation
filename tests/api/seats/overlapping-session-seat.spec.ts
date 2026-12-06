import { test, expect } from '@playwright/test';
import { adminHeaders, tokenFor } from '../../helpers/api-auth';
import { getJson, postJson } from '../../helpers/api';
import { reserveStudentSeat } from '../../helpers/booking-scenarios';
import {
  activeClassrooms, createApprovedSession, isolatedSlot, teacherAccount, teacherPassword,
} from '../../helpers/rule-scenarios';

test.describe('BR-15 Không trùng lịch học khi đặt ghế', () => {
  test('a student cannot hold seats in two overlapping class sessions', async ({ request }) => {
    const rooms = await activeClassrooms(request);
    test.skip(rooms.length < 2, 'the configured database must contain two ACTIVE classrooms');

    // Two overlapping sessions need two owners: the booking owner rule blocks one
    // teacher from holding both.
    const staff = await getJson<Array<{ email: string; role: string }>>(request, '/users', await adminHeaders(request));
    expect(staff.res.status()).toBe(200);
    const otherTeacher = staff.body.find((user) => user.role === 'TEACHER' && user.email !== teacherAccount().email);
    test.skip(!otherTeacher, 'the configured database must contain a second teacher account');
    let secondOwner: Record<string, string>;
    try {
      const token = await tokenFor(request, { email: otherTeacher!.email, password: teacherPassword() });
      secondOwner = { Authorization: `Bearer ${token}` };
    } catch {
      test.skip(true, 'the second teacher must be reachable with the seeded password');
      return;
    }

    const times = isolatedSlot();
    const first = await createApprovedSession(request, {
      roomId: rooms[0].id, times, label: 'overlap first session',
    });
    const second = await createApprovedSession(request, {
      roomId: rooms[1].id, times, label: 'overlap second session', owner: secondOwner,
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
