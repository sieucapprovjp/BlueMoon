export interface TokenPair {
  accessToken: string
  refreshToken: string
  accessTokenExpiresAt: string
  refreshTokenExpiresAt: string
}

export interface ResidentAccountStatus {
  householdId: string
  representativeName: string
  email: string
  status: 'NOT_INVITED' | 'PENDING_ACTIVATION' | 'ACTIVE'
}

export interface ResidentInvitationResult {
  householdId: string
  email: string
  status: 'PENDING_ACTIVATION'
  activationEmailSent: boolean
}

export interface ResidentPortal {
  householdId: string
  representativeName: string
  apartmentCode: string | null
  occupancyType: string | null
  members: Array<{
    id: string
    fullName: string
    currentHead: boolean
  }>
  mandatoryFees: Array<{
    billingMonth: string
    dueDate: string
    feeCode: 'SERVICE_FEE' | 'MANAGEMENT_FEE'
    amountDue: number
    amountCollected: number
    outstanding: number
    settlementStatus: 'PAID' | 'OVERDUE' | 'PARTIALLY_PAID' | 'UNPAID'
  }>
  contributions: Array<{
    receiptNumber: string
    campaignName: string
    amount: number
    paidAt: string
  }>
}

export interface ResidentChargeItem {
  chargeFamily: 'PARKING' | 'UTILITY'
  serviceMonth: string
  apartmentId: string
  apartmentCode: string
  vehicleType?: 'MOTORCYCLE' | 'CAR'
  plateNumber?: string
  utilityType?: 'ELECTRICITY' | 'WATER' | 'INTERNET'
  provider?: string
  amountDue: number
  amountCollected: number
  outstanding: number
  paymentStatus: 'PAID' | 'OVERDUE' | 'PARTIALLY_PAID' | 'UNPAID'
  informational: true
}

export interface ResidentCharges {
  householdId: string
  parkingCharges: ResidentChargeItem[]
  utilityCharges: ResidentChargeItem[]
}
