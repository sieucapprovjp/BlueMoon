import { expect, type APIRequestContext, type Page } from '@playwright/test'

export const apiUrl = process.env.E2E_API_URL ?? 'http://localhost:8080'
export const mailpitUrl = process.env.E2E_MAILPIT_URL ?? 'http://localhost:8025'
export const adminEmail = process.env.E2E_ADMIN_EMAIL ?? 'admin@example.com'
// Meets the ADR-012 policy: 8+ characters with upper case, lower case and a digit.
export const adminPassword = process.env.E2E_ADMIN_PASSWORD ?? 'E2eAdmin123'

/** Signs in through the API and returns the access token, or null when the credentials are rejected. */
export async function apiLogin(request: APIRequestContext): Promise<string | null> {
  const response = await request.post(`${apiUrl}/api/v1/auth`, {
    data: { email: adminEmail, password: adminPassword },
  })
  if (!response.ok()) return null
  return ((await response.json()) as { accessToken: string }).accessToken
}

/** Finds the newest activation link Mailpit captured for the administrator. */
export async function findActivationLink(request: APIRequestContext): Promise<string> {
  let link: string | undefined
  await expect(async () => {
    const list = await request.get(`${mailpitUrl}/api/v1/search`, {
      params: { query: `to:${adminEmail}` },
    })
    expect(list.ok()).toBeTruthy()
    const { messages } = (await list.json()) as { messages: { ID: string }[] }
    expect(messages.length).toBeGreaterThan(0)
    const message = await request.get(`${mailpitUrl}/api/v1/message/${messages[0].ID}`)
    const { Text: text } = (await message.json()) as { Text: string }
    link = /https?:\/\/\S+\/activate\?\S+/.exec(text)?.[0]
    expect(link).toBeTruthy()
  }).toPass({ timeout: 30_000 })
  return link!
}

export async function authedPost<T>(
  request: APIRequestContext,
  token: string,
  path: string,
  data: unknown,
): Promise<{ status: number; body: T }> {
  const response = await request.post(`${apiUrl}/api/v1${path}`, {
    data,
    headers: { Authorization: `Bearer ${token}` },
  })
  return { status: response.status(), body: (await response.json().catch(() => ({}))) as T }
}

/** Signs in through the login form and waits for the overview dashboard. */
export async function signIn(page: Page): Promise<void> {
  await page.goto('/login')
  await page.getByLabel('Email').fill(adminEmail)
  await page.getByLabel('Mật khẩu').fill(adminPassword)
  await page.getByRole('button', { name: 'Đăng nhập' }).click()
  await expect(page.getByRole('heading', { name: 'Tổng quan', exact: true })).toBeVisible()
}
