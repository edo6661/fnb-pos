import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { configureApiAuth } from '@/lib/apiClient'
import { authApi } from '@/features/auth/api/authApi'
import type {
  AuthTokenResponse,
  Branch,
  DemoLoginPayload,
  LoginPayload,
  User,
} from '@/features/auth/types/auth.types'

const TOKEN_STORAGE_KEY = 'kopinusa:token'
const USER_STORAGE_KEY = 'kopinusa:user'
const BRANCH_STORAGE_KEY = 'kopinusa:activeBranchId'

function loadStoredUser(): User | null {
  if (typeof window === 'undefined') return null
  const raw = localStorage.getItem(USER_STORAGE_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as User
  } catch {
    localStorage.removeItem(USER_STORAGE_KEY)
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(
    typeof window !== 'undefined' ? localStorage.getItem(TOKEN_STORAGE_KEY) : null,
  )
  const user = ref<User | null>(loadStoredUser())
  const branches = ref<Branch[]>([])
  const activeBranchId = ref<string | null>(
    typeof window !== 'undefined' ? localStorage.getItem(BRANCH_STORAGE_KEY) : null,
  )
  const hydrated = ref(false)
  const loading = ref(false)

  const isAuthenticated = computed(() => Boolean(token.value && user.value))
  const isOwner = computed(() => user.value?.role === 'OWNER')
  const isCashier = computed(() => user.value?.role === 'CASHIER')
  const isAllBranchesMode = computed(() => isOwner.value && activeBranchId.value === 'ALL')

  const activeBranch = computed<Branch | null>(() => {
    if (!activeBranchId.value || activeBranchId.value === 'ALL') return null
    return (
      branches.value.find((b) => b.id === activeBranchId.value) ??
      (user.value?.assignedBranch?.id === activeBranchId.value ? user.value.assignedBranch : null)
    )
  })

  function persistSession(auth: AuthTokenResponse): void {
    token.value = auth.accessToken
    user.value = auth.user
    localStorage.setItem(TOKEN_STORAGE_KEY, auth.accessToken)
    localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(auth.user))

    if (auth.user.role === 'CASHIER' && auth.user.assignedBranchId) {
      setActiveBranch(auth.user.assignedBranchId)
    } else if (auth.user.role === 'OWNER' && !activeBranchId.value) {
      setActiveBranch('ALL')
    }
  }

  function setActiveBranch(branchId: string): void {
    // cashiers are strictly locked to their assigned branch
    if (user.value?.role === 'CASHIER' && user.value.assignedBranchId) {
      activeBranchId.value = user.value.assignedBranchId
      localStorage.setItem(BRANCH_STORAGE_KEY, user.value.assignedBranchId)
      return
    }
    activeBranchId.value = branchId
    localStorage.setItem(BRANCH_STORAGE_KEY, branchId)
  }

  async function loadBranches(): Promise<void> {
    if (!token.value) return
    const list = await authApi.listBranches()
    branches.value = list

    if (user.value?.role === 'CASHIER' && user.value.assignedBranchId) {
      setActiveBranch(user.value.assignedBranchId)
      return
    }

    if (user.value?.role === 'OWNER') {
      const current = activeBranchId.value
      const valid = current === 'ALL' || list.some((b) => b.id === current)
      if (!valid) {
        setActiveBranch(list[0]?.id ?? 'ALL')
      }
    }
  }

  async function login(payload: LoginPayload): Promise<User> {
    loading.value = true
    try {
      const auth = await authApi.login(payload)
      persistSession(auth)
      await loadBranches()
      hydrated.value = true
      return auth.user
    } finally {
      loading.value = false
    }
  }

  async function demoLogin(payload: DemoLoginPayload): Promise<User> {
    loading.value = true
    try {
      const auth = await authApi.demoLogin(payload)
      persistSession(auth)
      await loadBranches()
      hydrated.value = true
      return auth.user
    } finally {
      loading.value = false
    }
  }

  async function hydrateSession(): Promise<boolean> {
    if (hydrated.value) {
      return isAuthenticated.value
    }
    if (!token.value) {
      hydrated.value = true
      return false
    }
    try {
      const me = await authApi.me()
      user.value = me
      localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(me))
      if (me.role === 'CASHIER' && me.assignedBranchId) {
        setActiveBranch(me.assignedBranchId)
      }
      await loadBranches()
      hydrated.value = true
      return true
    } catch {
      logout()
      hydrated.value = true
      return false
    }
  }

  function logout(): void {
    token.value = null
    user.value = null
    branches.value = []
    activeBranchId.value = null
    localStorage.removeItem(TOKEN_STORAGE_KEY)
    localStorage.removeItem(USER_STORAGE_KEY)
    localStorage.removeItem(BRANCH_STORAGE_KEY)
  }

  function getDefaultHomeRoute(): string {
    return user.value?.role === 'OWNER' ? '/dashboard' : '/pos'
  }

  configureApiAuth({
    getToken: () => token.value,
    getBranchId: () => activeBranchId.value,
    onUnauthorized: () => {
      if (token.value) {
        logout()
        if (typeof window !== 'undefined' && window.location.pathname !== '/login') {
          window.location.assign('/login')
        }
      }
    },
  })

  return {
    token,
    user,
    branches,
    activeBranchId,
    activeBranch,
    hydrated,
    loading,
    isAuthenticated,
    isOwner,
    isCashier,
    isAllBranchesMode,
    login,
    demoLogin,
    hydrateSession,
    loadBranches,
    setActiveBranch,
    logout,
    getDefaultHomeRoute,
  }
})
