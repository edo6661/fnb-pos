export type UserRole = 'CASHIER' | 'OWNER'

export interface Branch {
  id: string
  code: string
  name: string
  address: string
  phone: string
  timezone: string
  active: boolean
}

export interface User {
  id: string
  username: string
  email: string
  fullName: string
  role: UserRole
  assignedBranchId: string | null
  assignedBranch: Branch | null
}

export interface AuthTokenResponse {
  accessToken: string
  tokenType: string
  user: User
}

export interface LoginPayload {
  username: string
  password: string
}

export interface DemoLoginPayload {
  role: UserRole
  username?: string
}
