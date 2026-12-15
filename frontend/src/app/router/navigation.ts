import type { AccountRole } from '@/features/auth/types/auth'

export interface NavItem {
  to: string
  label: string
  adminOnly?: boolean
}

export interface NavGroup {
  id: string
  label: string
  items: NavItem[]
}

export const NAV_GROUPS: NavGroup[] = [
  {
    id: 'residency',
    label: 'Dân cư & Căn hộ',
    items: [
      { to: '/apartments', label: 'Căn hộ' },
      { to: '/people', label: 'Cư dân' },
      { to: '/households', label: 'Hộ gia đình' },
      { to: '/temporary-absences', label: 'Tạm vắng' },
      { to: '/temporary-residences', label: 'Tạm trú' },
    ],
  },
  {
    id: 'collection',
    label: 'Thu phí & Đóng góp',
    items: [
      { to: '/billing', label: 'Kỳ thu' },
      { to: '/payment-receipts', label: 'Phiếu thu' },
      { to: '/contribution-receipts', label: 'Phiếu đóng góp' },
      { to: '/fee-rates', label: 'Mức phí' },
      { to: '/contribution-campaigns', label: 'Ủng hộ' },
      { to: '/statistics', label: 'Thống kê' },
    ],
  },
  {
    id: 'services',
    label: 'Phương tiện & Tiện ích',
    items: [
      { to: '/vehicles', label: 'Phương tiện' },
      { to: '/parking-rates', label: 'Mức phí gửi xe' },
      { to: '/parking-charges', label: 'Phí gửi xe' },
      { to: '/utility-notices', label: 'Thông báo tiện ích' },
      { to: '/utility-charges', label: 'Phí tiện ích' },
    ],
  },
  {
    id: 'system',
    label: 'Hệ thống',
    items: [
      { to: '/accounts', label: 'Tài khoản', adminOnly: true },
      { to: '/account', label: 'Hồ sơ cá nhân' },
    ],
  },
]

export function getVisibleNavGroups(role: AccountRole | undefined): NavGroup[] {
  return NAV_GROUPS.map((group) => ({
    ...group,
    items: group.items.filter((item) => !item.adminOnly || role === 'ACCOUNT_ADMIN'),
  })).filter((group) => group.items.length > 0)
}
