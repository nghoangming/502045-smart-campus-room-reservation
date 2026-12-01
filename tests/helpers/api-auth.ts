import { APIRequestContext, expect, request as playwrightRequest } from '@playwright/test';
import { apiUsers } from '../fixtures/users';
import { API_PREFIX } from './api';

const tokens = new Map<string, Promise<string>>();

export async function tokenFor(_request: APIRequestContext, account: { email: string; password: string }): Promise<string> {
  let token = tokens.get(account.email);
  if (!token) {
    token = (async () => {
      // Keep each test account's refresh cookie jar separate. Logging in a
      // second account through the test request fixture would otherwise
      // replace the first account's refresh session and invalidate its JWT.
      const loginContext = await playwrightRequest.newContext({
        baseURL: process.env.API_URL || 'http://localhost:8080',
      });
      try {
        const response = await loginContext.post(`${API_PREFIX}/auth/login`, { data: account });
        expect(response.status(), `login for ${account.email}`).toBe(200);
        const body = await response.json() as { accessToken: string };
        expect(body.accessToken).toBeTruthy();
        return body.accessToken;
      } finally {
        await loginContext.dispose();
      }
    })();
    tokens.set(account.email, token);
  }
  return token;
}

export async function authHeaders(request: APIRequestContext, account: { email: string; password: string }) {
  return { Authorization: `Bearer ${await tokenFor(request, account)}` };
}

export const adminHeaders = (request: APIRequestContext) => authHeaders(request, apiUsers.admin);
export const studentHeaders = (request: APIRequestContext) => authHeaders(request, apiUsers.student);
