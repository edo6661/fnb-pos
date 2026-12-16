import { apiGet, apiPost } from '@/lib/apiClient'
import type {
  AuthTokenResponse,
  Branch,
  DemoLoginPayload,
  LoginPayload,
  User,
} from '../types/auth.types'

export const authApi = {
  login(payload: LoginPayload): Promise<AuthTokenResponse> {
    return apiPost<AuthTokenResponse, LoginPayload>('/auth/login', payload)
  },

  demoLogin(payload: DemoLoginPayload): Promise<AuthTokenResponse> {
    return apiPost<AuthTokenResponse, DemoLoginPayload>('/auth/demo-login', payload)
  },

  me(): Promise<User> {
    return apiGet<User>('/auth/me')
  },

  listBranches(): Promise<Branch[]> {
    return apiGet<Branch[]>('/branches')
  },
}
