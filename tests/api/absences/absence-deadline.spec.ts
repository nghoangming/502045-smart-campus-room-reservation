import { test, expect } from '@playwright/test';
import { postJson } from '../../helpers/api';
import { authHeaders } from '../../helpers/api-auth';
import { reserveStudentSeat } from '../../helpers/booking-scenarios';
import { apiUsers } from '../../fixtures/users';
import { createApprovedSession, createClassroom, deadlineTeacherAccount, startingIn } from '../../helpers/rule-scenarios';

test.describe('BR-25 Ngưỡng thời gian gửi báo vắng', () => {
  test('a student cannot file an absence request inside the last 15 minutes', async ({ request }) => {
    const roomId = await createClassroom(request, 'absence deadline');
    const owner = await authHeaders(request, deadlineTeacherAccount());

    const late = await createApprovedSession(request, {
      roomId, times: startingIn(10, 15), label: 'absence deadline closed', owner,
    });
    const lateSeat = await reserveStudentSeat(request, late.sessionId, apiUsers.deadlineStudent);
    const rejected = await postJson(
      request, `/absence-requests/class-sessions/${late.sessionId}`, { reason: 'Em bị sốt' }, lateSeat.student,
    );
    expect(rejected.res.status()).toBe(400);

    const open = await createApprovedSession(request, {
      roomId, times: startingIn(180, 15), label: 'absence deadline open', owner,
    });
    const openSeat = await reserveStudentSeat(request, open.sessionId, apiUsers.deadlineStudent);
    const accepted = await postJson<{ status: string }>(
      request, `/absence-requests/class-sessions/${open.sessionId}`, { reason: 'Em bị sốt' }, openSeat.student,
    );
    expect(accepted.res.status()).toBe(201);
    expect(accepted.body.status).toBe('PENDING');
  });

  test('a teacher cannot report absence inside the last hour', async ({ request }) => {
    const roomId = await createClassroom(request, 'teacher absence deadline');
    const owner = await authHeaders(request, deadlineTeacherAccount());
    const near = await createApprovedSession(request, {
      roomId, times: startingIn(40, 20), label: 'teacher deadline closed', owner,
    });

    const rejected = await request.patch(
      `/api/v1/class-sessions/${near.sessionId}/absence?reason=Tr%E1%BA%A7n%20n%E1%BA%B5ng`,
      { headers: near.owner },
    );
    expect(rejected.status()).toBe(400);
  });
});
