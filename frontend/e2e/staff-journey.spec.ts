import { expect, test } from '@playwright/test'
import {
  adminEmail,
  adminPassword,
  apiLogin,
  authedPost,
  findActivationLink,
  signIn,
} from './support.ts'

// One run creates its own data with a unique suffix, so the suite can be repeated on the same stack.
const suffix = String(Date.now()).slice(-6)

test.describe.configure({ mode: 'serial' })

test.describe('staff journey', () => {
  let token = ''

  test('activates the bootstrap administrator from the emailed link', async ({ page, request }) => {
    // A rerun finds the account already active; the first run activates it through the real email link.
    const existing = await apiLogin(request)
    if (existing) {
      token = existing
      test.skip(true, 'Administrator already activated by an earlier run')
    }

    await page.goto(await findActivationLink(request))
    await expect(page.getByRole('heading', { name: 'Kích hoạt tài khoản' })).toBeVisible()
    await page.getByLabel('Mật khẩu mới').fill(adminPassword)
    await page.getByLabel('Nhập lại mật khẩu').fill(adminPassword)
    await page.getByRole('button', { name: 'Kích hoạt' }).click()
    await expect(page).toHaveURL(/\/login$/)

    token = (await apiLogin(request)) ?? ''
    expect(token).not.toBe('')
  })

  test('rejects a wrong password and signs in with the right one', async ({ page }) => {
    await page.goto('/login')
    await page.getByLabel('Email').fill(adminEmail)
    await page.getByLabel('Mật khẩu').fill('WrongPassword1')
    await page.getByRole('button', { name: 'Đăng nhập' }).click()
    await expect(page.getByRole('heading', { name: 'Đăng nhập BlueMoon' })).toBeVisible()
    await expect(page.getByText('Email hoặc mật khẩu không đúng.')).toBeVisible()

    await page.getByLabel('Mật khẩu').fill(adminPassword)
    await page.getByRole('button', { name: 'Đăng nhập' }).click()
    await expect(page.getByRole('heading', { name: 'Tổng quan', exact: true })).toBeVisible()
  })

  test('sends anonymous visitors to the login page', async ({ page }) => {
    await page.goto('/apartments')
    await expect(page.getByRole('heading', { name: 'Đăng nhập BlueMoon' })).toBeVisible()
  })

  test('creates an apartment through the form and finds it in the list', async ({ page }) => {
    const code = `E${suffix}`
    await signIn(page)

    await page.goto('/apartments/new')
    await page.getByLabel('Mã căn hộ').fill(code)
    await page.getByRole('textbox', { name: 'Tầng' }).fill('7')
    await page.getByRole('textbox', { name: 'Diện tích (m²)' }).fill('72.5')
    await page.getByRole('button', { name: 'Thêm căn hộ' }).click()
    await expect(page).toHaveURL(/\/apartments\/[0-9a-f-]{36}$/)
    await expect(page.getByText(code).first()).toBeVisible()

    await page.goto('/apartments')
    await expect(page.getByText(code).first()).toBeVisible()
  })

  test('previews parking charges for an apartment without an owner, with a warning', async ({
    page,
    request,
  }) => {
    // Seed through the API: an ownerless apartment occupied by a household that registered a motorcycle.
    const code = `P${suffix}`
    const apartment = await authedPost<{ id: string }>(request, token, '/apartments', {
      code,
      floor: 8,
      areaSquareMeters: 60,
    })
    expect(apartment.status).toBe(201)
    const person = await authedPost<{ id: string }>(request, token, '/people', {
      fullName: `Nguyễn E2E ${suffix}`,
      // A household head needs a normalized email and a unique 12-digit CCCD.
      email: `head-${suffix}@example.com`,
      nationalId: `07${String(Date.now()).slice(-10)}`,
    })
    expect(person.status).toBe(201)
    const household = await authedPost<{ id: string }>(request, token, '/households', {
      headPersonId: person.body.id,
      startDate: '2026-01-01',
    })
    expect(household.status).toBe(201)
    const occupancy = await authedPost(
      request,
      token,
      `/apartments/${apartment.body.id}/occupancy`,
      {
        householdId: household.body.id,
        occupancyType: 'TENANT',
        startDate: '2026-01-01',
      },
    )
    expect(occupancy.status).toBe(201)
    // The rate is shared by every run; 409 means an earlier run already entered it.
    const rate = await authedPost(request, token, '/vehicle-fee-rates', {
      feeCode: 'MOTORCYCLE_PARKING',
      rateVndPerVehicle: 70000,
      effectiveFrom: '2026-01-01',
    })
    expect([201, 409]).toContain(rate.status)
    const vehicle = await authedPost(request, token, '/vehicles', {
      householdId: household.body.id,
      plateNumber: `59X${suffix}`,
      vehicleType: 'MOTORCYCLE',
      startDate: '2026-01-01',
    })
    expect(vehicle.status).toBe(201)

    await signIn(page)

    await page.goto('/parking-charges/new')
    await page.getByLabel('Tháng thu phí (ngày đầu tháng)').fill('2026-12-01')
    await page.getByRole('button', { name: 'Xem trước phí gửi xe' }).click()

    // The confirmed decision: no 409 for an ownerless apartment; the preview is shown with a warning.
    const preview = page.getByRole('region', { name: 'Xem trước phí gửi xe' })
    await expect(preview).toBeVisible()
    await expect(preview.getByText('Có căn hộ chưa có chủ sở hữu')).toBeVisible()
    await expect(preview.getByText(code).first()).toBeVisible()
    await expect(preview.getByRole('button', { name: 'Chốt phí gửi xe' })).toBeDisabled()
  })
})
