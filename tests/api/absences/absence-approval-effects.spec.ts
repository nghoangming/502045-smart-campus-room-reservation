import { test, expect } from '@playwright/test';
import { authHeaders } from '../../helpers/api-auth';
import { apiUsers } from '../../fixtures/users';
import { getJson, postJson } from '../../helpers/api';
import { reserveStudentSeat } from '../../helpers/booking-scenarios';
import { activeClassrooms, createApprovedSession, isolatedSlot } from '../../helpers/rule-scenarios';

test.describe('BR-27 Phê duyệt có tác động tự động', () => {
  test('approving a teacher absence cancels the booking and releases every seat', async ({ request }) => {
    const rooms = await activeClassrooms(request);
    test.skip(rooms.length < 1, 'the configured database must contain an ACTIVE classroom');

    const session = await createApprovedSession(request, {
      roomId: rooms[0].id, times: isolatedSlot(), label: 'absence approval effects',
    });
    const studentHeaders = await authHeaders(request, apiUsers.student);
    const seatMap = await getJson<Array<{ id: number; status: string }>>(
      request, `/class-sessions/${session.sessionId}/seats`, studentHeaders,
    );
    expect(seatMap.res.status()).toBe(200);
    const freeSeat = seatMap.body.find((seat) => seat.status === 'AVAILABLE');
    expect(freeSeat, 'the test classroom must have an available seat').toBeTruthy();

    const { student, seatReservationId } = await reserveStudentSeat(request, session.sessionId);

    const reported = await request.patch(
      `/api/v1/class-sessions/${session.sessionId}/absence?reason=Tr%E1%BA%A7n%20n%E1%BA%B5ng`,
      { headers: session.owner },
    );
    expect(reported.status()).toBe(200);
    const approved = await request.patch(
      `/api/v1/class-sessions/${session.sessionId}/absence/approve`, { headers: session.admin },
    );
    expect(approved.status()).toBe(200);

    const detail = await getJson<{ calendarStatus: string }>(
      request, `/class-sessions/${session.sessionId}`, session.owner,
    );
    expect(detail.body.calendarStatus).toBe('ABSENT');

    const booking = await getJson<{ status: string }>(
      request, `/classroom-reservations/${session.reservationId}`, session.owner,
    );
    expect(booking.body.status).toBe('CANCELLED');

    const released = await getJson<{ id: number; status: string }>(
      request, `/seat-reservations/${seatReservationId}`, student,
    );
    expect(released.body.id).toBe(seatReservationId);
    expect(released.body.status).toBe('CANCELLED');

    const rebook = await postJson(request, '/seat-reservations', {
      classSessionId: session.sessionId, seatId: freeSeat!.id,
    }, student);
    expect(rebook.res.status()).toBe(400);
  });
});
