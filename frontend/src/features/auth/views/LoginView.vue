<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { toTypedSchema } from '@vee-validate/zod'
import { z } from 'zod'
import {
  ArrowLeft,
  Coffee,
  Eye,
  EyeOff,
  KeyRound,
  Receipt,
  ShieldCheck,
  Sparkles,
  Store,
  UserCheck,
} from '@lucide/vue'
import {
  Button,
  InlineAlert,
  LanguageSwitcher,
  StatusBadge,
  ThemeToggle,
} from '@/components/ui'
import { useAuthStore } from '@/stores/authStore'
import { getApiErrorMessage } from '@/lib/errorMapper'
import { formatIDR } from '@/lib/formatIDR'
import { notify } from '@/lib/notify'
import type { UserRole } from '@/features/auth/types/auth.types'

const { t } = useI18n()
const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const showPassword = ref(false)
const formError = ref<string | null>(null)
const pendingDemoRole = ref<UserRole | null>(null)

const loginSchema = computed(() =>
  toTypedSchema(
    z.object({
      username: z.string().trim().min(1, t('auth.validation.usernameRequired')),
      password: z.string().min(1, t('auth.validation.passwordRequired')),
    }),
  ),
)

const { handleSubmit, defineField, errors, isSubmitting } = useForm({
  validationSchema: loginSchema,
  initialValues: {
    username: '',
    password: '',
  },
})

const [username, usernameAttrs] = defineField('username')
const [password, passwordAttrs] = defineField('password')

function resolvePostLoginTarget(): string {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
  if (redirect && redirect.startsWith('/') && redirect !== '/login') {
    return redirect
  }
  return authStore.getDefaultHomeRoute()
}

const onSubmit = handleSubmit(async (values) => {
  formError.value = null
  try {
    const user = await authStore.login({
      username: values.username,
      password: values.password,
    })
    notify.success(t('auth.login.welcomeBack', { name: user.fullName }))
    await router.push(resolvePostLoginTarget())
  } catch (err) {
    formError.value = getApiErrorMessage(err)
  }
})

async function handleDemoLogin(role: UserRole, demoUsername: string): Promise<void> {
  formError.value = null
  pendingDemoRole.value = role
  try {
    const user = await authStore.demoLogin({ role, username: demoUsername })
    notify.success(t('auth.login.welcomeBack', { name: user.fullName }))
    await router.push(authStore.getDefaultHomeRoute())
  } catch (err) {
    formError.value = getApiErrorMessage(err)
  } finally {
    pendingDemoRole.value = null
  }
}
</script>

<template>
  <div class="min-h-screen bg-bg text-ink">
    <div class="mx-auto grid min-h-screen max-w-7xl grid-cols-1 lg:grid-cols-12">
      <!-- Left: Editorial Counter Showcase -->
      <section class="pos-fade-enter-active order-2 flex flex-col justify-between border-t border-border bg-surface-muted/40 px-6 py-8 sm:px-10 lg:order-1 lg:col-span-7 lg:border-t-0 lg:border-r lg:px-12 lg:py-12">
        <div>
          <div class="flex items-center gap-3">
            <div class="flex h-10 w-10 items-center justify-center rounded-xl bg-accent text-accent-fg">
              <Coffee class="h-5 w-5" />
            </div>
            <div>
              <span class="text-lg font-bold tracking-tight text-ink">
                {{ t('app.brand') }}
              </span>
              <p class="text-xs font-medium text-ink-muted">
                {{ t('auth.showcase.eyebrow') }}
              </p>
            </div>
          </div>

          <h1 class="mt-8 max-w-xl text-3xl font-bold tracking-tight text-balance text-ink sm:text-4xl">
            {{ t('auth.showcase.headline') }}
          </h1>
          <p class="mt-4 max-w-xl text-sm leading-relaxed text-ink-muted sm:text-base">
            {{ t('auth.showcase.subtitle') }}
          </p>

          <ul class="mt-7 grid max-w-xl grid-cols-1 gap-3 text-sm text-ink sm:grid-cols-1">
            <li class="flex items-center gap-3 rounded-xl border border-border bg-surface px-4 py-3">
              <Receipt class="h-4 w-4 shrink-0 text-accent" />
              <span class="font-medium">{{ t('auth.showcase.pillars.math') }}</span>
            </li>
            <li class="flex items-center gap-3 rounded-xl border border-border bg-surface px-4 py-3">
              <ShieldCheck class="h-4 w-4 shrink-0 text-accent" />
              <span class="font-medium">{{ t('auth.showcase.pillars.ledger') }}</span>
            </li>
            <li class="flex items-center gap-3 rounded-xl border border-border bg-surface px-4 py-3">
              <Sparkles class="h-4 w-4 shrink-0 text-accent" />
              <span class="font-medium">{{ t('auth.showcase.pillars.copilot') }}</span>
            </li>
          </ul>
        </div>

        <!-- Live Thermal Receipt Preview Card -->
        <div class="mt-8 max-w-md rounded-xl border border-border-strong bg-surface p-5">
          <div class="flex items-center justify-between gap-2 border-b border-dashed border-border-strong pb-3">
            <div>
              <p class="text-xs font-semibold text-ink">
                {{ t('auth.showcase.previewTitle') }}
              </p>
              <p class="mt-0.5 font-mono text-xs text-ink-muted tabular-nums">
                {{ t('auth.showcase.previewReceiptNo') }}
              </p>
            </div>
            <StatusBadge
              variant="success"
              :label="t('auth.showcase.previewMethod')"
            />
          </div>

          <div class="mt-3 space-y-2 font-mono text-xs tabular-nums">
            <div class="flex items-center justify-between gap-2 text-ink">
              <span>{{ t('auth.showcase.previewItem1') }}</span>
              <span>{{ formatIDR(68000) }}</span>
            </div>
            <div class="flex items-center justify-between gap-2 text-ink">
              <span>{{ t('auth.showcase.previewItem2') }}</span>
              <span>{{ formatIDR(28000) }}</span>
            </div>

            <div class="my-2 border-t border-dashed border-border-strong pt-2 space-y-1 text-ink-muted">
              <div class="flex items-center justify-between">
                <span>{{ t('auth.showcase.previewSubtotal') }}</span>
                <span>{{ formatIDR(96000) }}</span>
              </div>
              <div class="flex items-center justify-between">
                <span>{{ t('auth.showcase.previewService') }}</span>
                <span>{{ formatIDR(4800) }}</span>
              </div>
              <div class="flex items-center justify-between">
                <span>{{ t('auth.showcase.previewTax') }}</span>
                <span>{{ formatIDR(10080) }}</span>
              </div>
            </div>

            <div class="flex items-center justify-between border-t border-dashed border-border-strong pt-2 text-sm font-bold text-ink">
              <span>{{ t('auth.showcase.previewTotal') }}</span>
              <span>{{ formatIDR(110880) }}</span>
            </div>
          </div>

          <p class="mt-3 text-right font-mono text-xs text-ink-subtle">
            {{ t('auth.showcase.previewFooter') }}
          </p>
        </div>
      </section>

      <!-- Right: 1-Click Demo & Login Card -->
      <section class="order-1 flex flex-col justify-between px-6 py-8 sm:px-10 lg:order-2 lg:col-span-5 lg:px-12 lg:py-12">
        <div class="flex items-center justify-between gap-2">
          <RouterLink
            to="/"
            class="inline-flex min-h-9 items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-xs font-medium text-ink-muted transition-colors hover:bg-surface-muted hover:text-ink"
          >
            <ArrowLeft
              class="h-3.5 w-3.5"
              aria-hidden="true"
            />
            <span>{{ t('auth.login.backToHome') }}</span>
          </RouterLink>
          <div class="flex items-center gap-2">
            <LanguageSwitcher />
            <ThemeToggle />
          </div>
        </div>

        <div class="mx-auto my-8 w-full max-w-md">
          <div class="rounded-2xl border border-border bg-surface p-6 sm:p-7">
            <h2 class="text-xl font-bold tracking-tight text-ink">
              {{ t('auth.login.title') }}
            </h2>
            <p class="mt-1 text-sm text-ink-muted">
              {{ t('auth.login.subtitle') }}
            </p>

            <InlineAlert
              v-if="formError"
              class="mt-4"
              variant="danger"
              :message="formError"
            />

            <!-- 1-Click Role Login Switcher -->
            <div class="mt-5">
              <p class="text-xs font-semibold uppercase tracking-wide text-ink-muted">
                {{ t('auth.login.quickLoginTitle') }}
              </p>
              <div class="mt-2.5 grid grid-cols-1 gap-2.5">
                <button
                  type="button"
                  :disabled="authStore.loading"
                  class="flex min-h-[52px] w-full items-center gap-3 rounded-xl border border-border-strong bg-surface-muted/60 px-4 py-2.5 text-left transition-transform duration-150 hover:border-accent hover:bg-accent-soft/40 active:scale-[0.98] disabled:opacity-50 cursor-pointer"
                  @click="handleDemoLogin('CASHIER', 'cashier_bsd')"
                >
                  <div class="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-primary text-primary-fg">
                    <Store class="h-4 w-4" />
                  </div>
                  <div class="min-w-0 flex-1">
                    <p class="text-sm font-semibold text-ink">
                      {{ t('auth.login.quickCashierTitle') }}
                    </p>
                    <p class="text-xs leading-snug text-ink-muted">
                      {{ t('auth.login.quickCashierDesc') }}
                    </p>
                  </div>
                  <span
                    v-if="pendingDemoRole === 'CASHIER'"
                    class="text-xs font-medium text-accent"
                  >
                    {{ t('actions.loading') }}
                  </span>
                </button>

                <button
                  type="button"
                  :disabled="authStore.loading"
                  class="flex min-h-[52px] w-full items-center gap-3 rounded-xl border border-border-strong bg-surface-muted/60 px-4 py-2.5 text-left transition-transform duration-150 hover:border-accent hover:bg-accent-soft/40 active:scale-[0.98] disabled:opacity-50 cursor-pointer"
                  @click="handleDemoLogin('OWNER', 'owner')"
                >
                  <div class="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-accent text-accent-fg">
                    <UserCheck class="h-4 w-4" />
                  </div>
                  <div class="min-w-0 flex-1">
                    <p class="text-sm font-semibold text-ink">
                      {{ t('auth.login.quickOwnerTitle') }}
                    </p>
                    <p class="text-xs leading-snug text-ink-muted">
                      {{ t('auth.login.quickOwnerDesc') }}
                    </p>
                  </div>
                  <span
                    v-if="pendingDemoRole === 'OWNER'"
                    class="text-xs font-medium text-accent"
                  >
                    {{ t('actions.loading') }}
                  </span>
                </button>
              </div>
            </div>

            <div class="my-6 flex items-center gap-3">
              <div class="h-px flex-1 bg-border" />
              <span class="text-xs font-medium text-ink-subtle">
                {{ t('auth.login.divider') }}
              </span>
              <div class="h-px flex-1 bg-border" />
            </div>

            <!-- Standard Credential Form -->
            <form
              class="space-y-4"
              novalidate
              @submit.prevent="onSubmit"
            >
              <div>
                <label
                  for="login-username"
                  class="block text-sm font-medium text-ink"
                >
                  {{ t('auth.login.usernameLabel') }}
                </label>
                <input
                  id="login-username"
                  v-model="username"
                  v-bind="usernameAttrs"
                  type="text"
                  autocomplete="username"
                  :placeholder="t('auth.login.usernamePlaceholder')"
                  class="mt-1.5 h-11 w-full rounded-lg border border-border-strong bg-surface px-3.5 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
                >
                <p
                  v-if="errors.username"
                  class="mt-1 text-xs text-danger-ink"
                >
                  {{ errors.username }}
                </p>
              </div>

              <div>
                <label
                  for="login-password"
                  class="block text-sm font-medium text-ink"
                >
                  {{ t('auth.login.passwordLabel') }}
                </label>
                <div class="relative mt-1.5">
                  <input
                    id="login-password"
                    v-model="password"
                    v-bind="passwordAttrs"
                    :type="showPassword ? 'text' : 'password'"
                    autocomplete="current-password"
                    :placeholder="t('auth.login.passwordPlaceholder')"
                    class="h-11 w-full rounded-lg border border-border-strong bg-surface pr-11 pl-3.5 text-sm text-ink placeholder:text-ink-subtle focus:border-accent focus:outline-none"
                  >
                  <button
                    type="button"
                    class="absolute top-1/2 right-2 flex h-8 w-8 -translate-y-1/2 items-center justify-center rounded-md text-ink-muted hover:bg-surface-muted hover:text-ink cursor-pointer"
                    :aria-label="showPassword ? t('auth.login.hidePassword') : t('auth.login.showPassword')"
                    @click="showPassword = !showPassword"
                  >
                    <EyeOff
                      v-if="showPassword"
                      class="h-4 w-4"
                    />
                    <Eye
                      v-else
                      class="h-4 w-4"
                    />
                  </button>
                </div>
                <p
                  v-if="errors.password"
                  class="mt-1 text-xs text-danger-ink"
                >
                  {{ errors.password }}
                </p>
              </div>

              <Button
                type="submit"
                variant="primary"
                size="lg"
                class="w-full"
                :loading="isSubmitting || (authStore.loading && pendingDemoRole === null)"
              >
                {{ t('auth.login.submitBtn') }}
              </Button>
            </form>

            <!-- Demo Hints -->
            <div class="mt-5 rounded-xl border border-border bg-surface-muted/50 px-3.5 py-3 text-xs text-ink-muted">
              <div class="flex items-center gap-1.5 font-semibold text-ink">
                <KeyRound class="h-3.5 w-3.5 text-accent" />
                <span>{{ t('auth.login.demoHintTitle') }}</span>
              </div>
              <div class="mt-1 flex flex-wrap items-center justify-between gap-2 font-mono tabular-nums">
                <span>{{ t('auth.login.demoPinHint') }}</span>
                <span>{{ t('auth.login.demoPasswordHint') }}</span>
              </div>
            </div>
          </div>
        </div>

        <p class="text-center text-xs text-ink-subtle">
          {{ t('app.brand') }} — {{ t('app.tagline') }}
        </p>
      </section>
    </div>
  </div>
</template>
