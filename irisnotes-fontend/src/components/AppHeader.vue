<script setup>
import { ref, reactive, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { login, sendRegisterCode, register } from '@/api/user'

const router = useRouter()
const authStore = useAuthStore()

const isLoggedIn = computed(() => !!authStore.token)

const dialogVisible = ref(false)
const activeTab = ref('login')
const submitting = ref(false)
const sendingCode = ref(false)
const codeCountdown = ref(0)

const loginFormRef = ref(null)
const registerFormRef = ref(null)

const loginForm = reactive({ account: '', password: '' })
const registerForm = reactive({
  username: '',
  nickname: '',
  password: '',
  confirmPassword: '',
  email: '',
  code: ''
})

let countdownTimer = null

const loginRules = {
  account: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const validateConfirmPassword = (rule, value, callback) => {
  if (value !== registerForm.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const registerRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 4, max: 50, message: '用户名长度需在4-50之间', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]+$/, message: '用户名只能包含字母、数字和下划线', trigger: ['blur', 'change'] }
  ],
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { max: 50, message: '昵称长度不能超过50', trigger: 'blur' }
  ],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { max: 100, message: '邮箱长度不能超过100', trigger: 'blur' },
    { type: 'email', message: '邮箱格式错误', trigger: ['blur', 'change'] }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度需在6-32之间', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: ['blur', 'change'] }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { pattern: /^\d{6}$/, message: '验证码为6位数字', trigger: ['blur', 'change'] }
  ]
}

function openDialog(tab = 'login') {
  activeTab.value = tab
  loginForm.account = ''
  loginForm.password = ''
  Object.keys(registerForm).forEach(k => registerForm[k] = '')
  loginFormRef.value?.resetFields()
  registerFormRef.value?.resetFields()
  dialogVisible.value = true
}

async function handleLogin() {
  const valid = await loginFormRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const data = await login(loginForm.account, loginForm.password)
    authStore.setToken(data.token)
    authStore.setUserInfo({ id: data.userId, nickname: data.nickname })
    ElMessage.success('登录成功')
    dialogVisible.value = false
  } finally {
    submitting.value = false
  }
}

async function handleSendCode() {
  try {
    await registerFormRef.value.validateField('email')
  } catch {
    ElMessage.warning('请先正确填写邮箱')
    return
  }
  sendingCode.value = true
  try {
    await sendRegisterCode(registerForm.email)
    ElMessage.success('验证码已发送至邮箱')
    codeCountdown.value = 60
    clearInterval(countdownTimer)
    countdownTimer = setInterval(() => {
      codeCountdown.value--
      if (codeCountdown.value <= 0) {
        clearInterval(countdownTimer)
        countdownTimer = null
      }
    }, 1000)
  } finally {
    sendingCode.value = false
  }
}

async function handleRegister() {
  const valid = await registerFormRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await register({
      username: registerForm.username,
      nickname: registerForm.nickname,
      password: registerForm.password,
      email: registerForm.email,
      code: registerForm.code
    })
    ElMessage.success('注册成功，请登录')
    openDialog('login')
    loginForm.account = registerForm.username
  } finally {
    submitting.value = false
  }
}

function handleSubmit() {
  if (activeTab.value === 'login') handleLogin()
  else handleRegister()
}

function handleCommand(command) {
  if (command === 'profile') {
    const id = authStore.userInfo?.id
    if (id) router.push({ name: 'author', params: { id } })
  } else if (command === 'settings') {
    router.push({ name: 'settings' })
  } else if (command === 'logout') {
    authStore.logout()
    ElMessage.success('已退出登录')
  }
}
</script>

<template>
  <header class="app-header">
    <div class="app-header__inner">
      <router-link to="/" class="app-header__logo">IrisNotes</router-link>
      <div class="app-header__right">
        <template v-if="isLoggedIn">
          <el-dropdown trigger="click" @command="handleCommand">
            <span class="app-header__user">
              <el-avatar :size="28" :src="authStore.userInfo?.avatar">
                <el-icon><User /></el-icon>
              </el-avatar>
              <span class="app-header__nickname">{{ authStore.userInfo?.nickname || authStore.userInfo?.account }}</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">我的主页</el-dropdown-item>
                <el-dropdown-item command="settings">账号设置</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <template v-else>
          <el-button type="primary" text @click="openDialog('login')">登录</el-button>
        </template>
      </div>
    </div>

    <el-dialog v-model="dialogVisible" width="400px" align-center>
      <el-tabs v-model="activeTab" stretch>
        <el-tab-pane label="登录" name="login">
          <el-form ref="loginFormRef" :model="loginForm" :rules="loginRules" label-position="top" @submit.prevent="handleLogin">
            <el-form-item label="账号" prop="account">
              <el-input v-model="loginForm.account" placeholder="请输入用户名或邮箱" clearable />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input v-model="loginForm.password" type="password" placeholder="请输入密码" show-password @keyup.enter="handleLogin" />
            </el-form-item>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="注册" name="register">
          <el-form ref="registerFormRef" :model="registerForm" :rules="registerRules" label-position="top" @submit.prevent="handleRegister">
            <el-form-item label="用户名" prop="username">
              <el-input v-model="registerForm.username" placeholder="4-50位字母、数字、下划线" maxlength="50" clearable />
            </el-form-item>
            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="registerForm.nickname" placeholder="设置你的昵称" maxlength="50" clearable />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="registerForm.email" placeholder="请输入邮箱" maxlength="100" clearable />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input v-model="registerForm.password" type="password" placeholder="6-32位密码" maxlength="32" show-password />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="registerForm.confirmPassword" type="password" placeholder="请再次输入密码" maxlength="32" show-password />
            </el-form-item>
            <el-form-item label="验证码" prop="code">
              <div class="register-code-row">
                <el-input v-model="registerForm.code" placeholder="6位验证码" maxlength="6" class="register-code-input" @keyup.enter="handleRegister" />
                <el-button :disabled="codeCountdown > 0" :loading="sendingCode" @click="handleSendCode">
                  {{ codeCountdown > 0 ? codeCountdown + 's 后重发' : '发送验证码' }}
                </el-button>
              </div>
            </el-form-item>
          </el-form>
        </el-tab-pane>
      </el-tabs>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">
          {{ activeTab === 'login' ? '登录' : '注册' }}
        </el-button>
      </template>
    </el-dialog>
  </header>
</template>

<style lang="scss" scoped>
.app-header {
  height: 60px;
  background: var(--color-bg-header);
  border-bottom: 1px solid var(--color-border);
  display: flex;
  align-items: center;
  position: sticky;
  top: 0;
  z-index: 100;
}

.app-header__inner {
  max-width: 1080px;
  width: 100%;
  margin: 0 auto;
  padding: 0 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.app-header__logo {
  font-size: 20px;
  font-weight: 700;
  color: var(--color-primary);
  text-decoration: none;
}

.app-header__right {
  display: flex;
  align-items: center;
}

.app-header__user {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  outline: none;
}

.app-header__nickname {
  font-size: 14px;
  color: var(--color-text-primary);
}

.register-code-row {
  display: flex;
  gap: 8px;
  width: 100%;

  .register-code-input {
    flex: 1;
  }

  .el-button {
    flex-shrink: 0;
  }
}
</style>
