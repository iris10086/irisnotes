<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus, Loading } from '@element-plus/icons-vue'
import { getUserInfo, updateProfile } from '@/api/user'
import { uploadFile } from '@/api/file'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()

const loading = ref(true)
const saving = ref(false)
const uploading = ref(false)
const formRef = ref(null)

const username = ref('')

const form = reactive({
  nickname: '',
  avatar: '',
  password: '',
  confirmPassword: ''
})

const validateConfirmPassword = (rule, value, callback) => {
  if (form.password && value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  nickname: [{ max: 50, message: '昵称长度不能超过50', trigger: 'blur' }],
  avatar: [{ max: 255, message: '头像URL长度不能超过255', trigger: 'blur' }],
  password: [{ min: 6, max: 32, message: '密码长度需在6-32之间', trigger: 'blur' }],
  confirmPassword: [{ validator: validateConfirmPassword, trigger: ['blur', 'change'] }]
}

function beforeAvatarUpload(file) {
  const isImage = file.type.startsWith('image/')
  const isLt5M = file.size / 1024 / 1024 < 5
  if (!isImage) {
    ElMessage.error('只能上传图片文件')
    return false
  }
  if (!isLt5M) {
    ElMessage.error('图片大小不能超过 5MB')
    return false
  }
  return true
}

async function handleAvatarUpload(options) {
  uploading.value = true
  try {
    const data = await uploadFile(options.file)
    form.avatar = data.url
    ElMessage.success('头像上传成功')
  } catch {
    // error handled by interceptor
  } finally {
    uploading.value = false
  }
}

onMounted(async () => {
  const id = authStore.userInfo?.id
  if (!id) {
    ElMessage.warning('请先登录')
    router.push('/')
    return
  }
  try {
    const data = await getUserInfo(id)
    username.value = data.username || ''
    form.nickname = data.nickname || ''
    form.avatar = data.avatar || ''
  } catch {
    ElMessage.error('加载用户信息失败')
  } finally {
    loading.value = false
  }
})

async function handleSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const payload = {}
  if (form.nickname) payload.nickname = form.nickname
  if (form.avatar) payload.avatar = form.avatar
  if (form.password) payload.password = form.password

  if (Object.keys(payload).length === 0) {
    ElMessage.info('没有需要保存的修改')
    return
  }

  saving.value = true
  try {
    await updateProfile(payload)
    if (payload.nickname) {
      authStore.setUserInfo({ ...authStore.userInfo, nickname: payload.nickname })
    }
    if (payload.avatar) {
      authStore.setUserInfo({ ...authStore.userInfo, avatar: payload.avatar })
    }
    form.password = ''
    form.confirmPassword = ''
    ElMessage.success('保存成功')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="settings-page container container--narrow">
    <h1 class="settings-page__title">账号设置</h1>

    <el-skeleton v-if="loading" :rows="5" animated />

    <el-form
      v-else
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      class="settings-form"
    >
      <el-form-item label="用户名">
        <el-input :model-value="username" disabled />
        <span class="settings-form__hint">用户名不可修改</span>
      </el-form-item>

      <el-form-item label="昵称" prop="nickname">
        <el-input v-model="form.nickname" placeholder="设置你的昵称" maxlength="50" show-word-limit clearable />
      </el-form-item>

      <el-form-item label="头像" prop="avatar">
        <el-upload
          class="settings-form__avatar"
          :show-file-list="false"
          :before-upload="beforeAvatarUpload"
          :http-request="handleAvatarUpload"
          accept="image/*"
        >
          <el-avatar v-if="form.avatar" :size="80" :src="form.avatar" />
          <div v-else class="settings-form__avatar-placeholder">
            <el-icon v-if="uploading" class="is-loading"><Loading /></el-icon>
            <el-icon v-else><Plus /></el-icon>
          </div>
        </el-upload>
        <span class="settings-form__hint">点击上传头像，支持 5MB 以内图片</span>
      </el-form-item>

      <el-form-item label="新密码" prop="password">
        <el-input v-model="form.password" type="password" placeholder="留空则不修改" maxlength="32" show-password />
      </el-form-item>

      <el-form-item label="确认新密码" prop="confirmPassword">
        <el-input v-model="form.confirmPassword" type="password" placeholder="再次输入新密码" maxlength="32" show-password />
      </el-form-item>

      <el-form-item>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<style lang="scss" scoped>
.settings-page {
  padding-top: 32px;
  padding-bottom: 48px;
}

.settings-page__title {
  font-size: 24px;
  font-weight: 600;
  margin-bottom: 24px;
}

.settings-form {
  max-width: 480px;
}

.settings-form__hint {
  font-size: 12px;
  color: var(--color-text-secondary);
  line-height: 1.4;
}

.settings-form__avatar {
  :deep(.el-upload) {
    cursor: pointer;
  }
}

.settings-form__avatar-placeholder {
  width: 80px;
  height: 80px;
  border: 1px dashed var(--color-border);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  color: var(--color-text-placeholder);
  transition: border-color 0.2s;

  &:hover {
    border-color: var(--color-primary);
    color: var(--color-primary);
  }
}
</style>
