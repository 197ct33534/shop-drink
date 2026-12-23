<template>
  <el-form
    v-show="getShow"
    ref="formLogin"
    :model="loginData.loginForm"
    :rules="LoginRules"
    class="login-form"
    label-position="top"
    size="large"
    @submit.prevent
  >
    <header class="login-form__intro">
      <h2>{{ t('login.login') }}</h2>
      <p>Vào trang quản lý để theo dõi đơn và doanh thu của quán.</p>
    </header>

    <el-form-item v-if="loginData.tenantEnable === 'true'" label="Tên tổ chức" prop="tenantName">
      <el-input
        v-model="loginData.loginForm.tenantName"
        :placeholder="t('login.tenantNamePlaceholder')"
        :prefix-icon="iconHouse"
      />
    </el-form-item>
    <el-form-item label="Tên đăng nhập" prop="username">
      <el-input
        v-model="loginData.loginForm.username"
        :placeholder="t('login.usernamePlaceholder')"
        :prefix-icon="iconAvatar"
        autocomplete="username"
      />
    </el-form-item>
    <el-form-item label="Mật khẩu" prop="password">
      <el-input
        v-model="loginData.loginForm.password"
        :placeholder="t('login.passwordPlaceholder')"
        :prefix-icon="iconLock"
        autocomplete="current-password"
        :type="passwordVisible ? 'text' : 'password'"
        @keyup.enter="getCode()"
      >
        <template #suffix>
          <button
            class="login-form__password-toggle"
            type="button"
            :aria-label="passwordVisible ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'"
            @click="passwordVisible = !passwordVisible"
          >
            <Icon :icon="passwordVisible ? 'ep:view' : 'ep:hide'" />
          </button>
        </template>
      </el-input>
    </el-form-item>

    <el-checkbox v-model="loginData.loginForm.rememberMe" class="login-form__remember">
      {{ t('login.remember') }}
    </el-checkbox>
    <XButton
      :loading="loginLoading"
      :title="t('login.login')"
      class="login-form__submit"
      type="primary"
      @click="getCode()"
    />

    <Verify
      ref="verify"
      :captchaType="captchaType"
      :imgSize="captchaImageSize"
      mode="pop"
      @success="handleLogin"
    />
  </el-form>
</template>

<script lang="ts" name="LoginForm" setup>
import { ElLoading } from 'element-plus'
import { useWindowSize } from '@vueuse/core'
import type { RouteLocationNormalizedLoaded } from 'vue-router'

import { useIcon } from '@/hooks/web/useIcon'

import * as authUtil from '@/utils/auth'
import { usePermissionStore } from '@/store/modules/permission'
import * as LoginApi from '@/api/login'
import { LoginStateEnum, useFormValid, useLoginState } from './useLogin'

const { t } = useI18n()
const iconHouse = useIcon({ icon: 'ep:house' })
const iconAvatar = useIcon({ icon: 'ep:avatar' })
const iconLock = useIcon({ icon: 'ep:lock' })
const formLogin = ref()
const { validForm } = useFormValid(formLogin)
const { getLoginState } = useLoginState()
const { currentRoute, push } = useRouter()
const permissionStore = usePermissionStore()
const redirect = ref<string>('')
const loginLoading = ref(false)
const passwordVisible = ref(false)
const verify = ref()
const { width } = useWindowSize()
const captchaImageSize = computed(() => {
  const imageWidth = Math.min(400, width.value - 48)
  return { width: imageWidth + 'px', height: Math.round(imageWidth / 2) + 'px' }
})
const captchaType = ref('blockPuzzle') // blockPuzzle 滑块 clickWord 点击文字

const getShow = computed(() => unref(getLoginState) === LoginStateEnum.LOGIN)

const LoginRules = {
  tenantName: [required],
  username: [required],
  password: [required]
}
const loginData = reactive({
  isShowPassword: false,
  captchaEnable: import.meta.env.VITE_APP_CAPTCHA_ENABLE,
  tenantEnable: import.meta.env.VITE_APP_TENANT_ENABLE,
  loginForm: {
    tenantName: 'yshop',
    // Chỉ điền sẵn khi chạy dev, bản build không chứa tài khoản mẫu
    username: import.meta.env.DEV ? 'admin' : '',
    password: import.meta.env.DEV ? 'admin123' : '',
    captchaVerification: '',
    rememberMe: false
  }
})

// 获取验证码
const getCode = async () => {
  // 情况一，未开启：则直接登录
  if (loginData.captchaEnable === 'false') {
    await handleLogin({})
  } else {
    // 情况二，已开启：则展示验证码；只有完成验证码的情况，才进行登录
    // 弹出验证码
    verify.value.show()
  }
}
//获取租户ID
const getTenantId = async () => {
  if (loginData.tenantEnable === 'true') {
    const res = await LoginApi.getTenantIdByName(loginData.loginForm.tenantName)
    authUtil.setTenantId(res)
  }
}
// 记住我
const getCookie = () => {
  const loginForm = authUtil.getLoginForm()
  if (loginForm) {
    loginData.loginForm = {
      ...loginData.loginForm,
      username: loginForm.username ? loginForm.username : loginData.loginForm.username,
      password: loginForm.password ? loginForm.password : loginData.loginForm.password,
      rememberMe: loginForm.rememberMe ? true : false,
      tenantName: loginForm.tenantName ? loginForm.tenantName : loginData.loginForm.tenantName
    }
  }
}
// 登录
const handleLogin = async (params) => {
  loginLoading.value = true
  try {
    await getTenantId()
    const data = await validForm()
    if (!data) {
      return
    }
    loginData.loginForm.captchaVerification = params.captchaVerification
    const res = await LoginApi.login(loginData.loginForm)
    if (!res) {
      return
    }
    ElLoading.service({
      lock: true,
      text: t('sys.app.menuLoading'),
      background: 'color-mix(in srgb, var(--sd-ink) 70%, transparent)'
    })
    if (loginData.loginForm.rememberMe) {
      authUtil.setLoginForm(loginData.loginForm)
    } else {
      authUtil.removeLoginForm()
    }
    authUtil.setToken(res)
    if (!redirect.value) {
      redirect.value = '/'
    }
    // 判断是否为SSO登录
    if (redirect.value.indexOf('sso') !== -1) {
      window.location.href = window.location.href.replace('/login?redirect=', '')
    } else {
      push({ path: redirect.value || permissionStore.addRouters[0].path })
    }
  } catch {
    loginLoading.value = false
  } finally {
    setTimeout(() => {
      const loadingInstance = ElLoading.service()
      loadingInstance.close()
    }, 400)
  }
}

watch(
  () => currentRoute.value,
  (route: RouteLocationNormalizedLoaded) => {
    redirect.value = route?.query?.redirect as string
  },
  {
    immediate: true
  }
)
onMounted(() => {
  getCookie()
})
</script>

<style scoped>
.login-form__intro {
  margin-bottom: var(--sd-s8);
}

.login-form__intro h2 {
  margin: 0 0 var(--sd-s2);
  font-size: var(--sd-fs-display);
  font-weight: var(--sd-fw-bold);
  letter-spacing: -0.035em;
  line-height: 1.15;
}

.login-form__intro p {
  margin: 0;
  color: var(--sd-ink-2);
  font-size: var(--sd-fs-body);
  line-height: 1.5;
}

.login-form :deep(.el-form-item) {
  margin-bottom: var(--sd-s6);
}

.login-form :deep(.el-form-item__label) {
  margin-bottom: var(--sd-s2);
  color: var(--sd-ink);
  font-weight: var(--sd-fw-semi);
}

.login-form :deep(.el-input__wrapper) {
  min-height: 48px;
  --el-input-border-color: color-mix(in srgb, var(--sd-muted) 77%, var(--sd-line));
  --el-input-hover-border-color: var(--sd-brand);
}

.login-form :deep(.el-input__icon) {
  font-size: 16px;
}

.login-form .login-form__remember {
  display: flex;
  width: fit-content;
  min-height: 44px;
  margin: 0 0 var(--sd-s4);
  --el-checkbox-input-border: 1px solid var(--sd-muted);
}

.login-form__password-toggle {
  display: grid;
  width: 44px;
  height: 44px;
  place-items: center;
  margin-right: calc(-1 * var(--sd-s2));
  padding: 0;
  border: 0;
  border-radius: var(--sd-r-sm);
  background: none;
  color: var(--sd-ink-2);
  cursor: pointer;
}

.login-form__password-toggle:focus-visible {
  outline-offset: -3px;
}

.login-form .login-form__submit {
  width: 100%;
  min-height: 48px;
}

.login-form :deep(.verifybox) {
  border-color: var(--sd-line);
  border-radius: var(--sd-r-md);
  box-shadow: var(--sd-shadow-2);
}

@media (max-width: 767px) {
  .login-form__intro h2 {
    font-size: 32px;
  }
}
</style>
