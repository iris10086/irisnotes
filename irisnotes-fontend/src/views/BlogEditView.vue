<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import Vditor from 'vditor'
import 'vditor/dist/index.css'
import { getBlogDetail, updateBlog, publishBlog, changeBlogVisibility, deleteBlog } from '@/api/blog'
import { BLOG_STATUS, BLOG_VISIBILITY } from '@/utils/constants'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const saving = ref(false)
const publishing = ref(false)
const togglingVisibility = ref(false)
const deleting = ref(false)
const blogId = ref(Number(route.params.id))

const title = ref('')
const status = ref(BLOG_STATUS.DRAFT)
const isPublic = ref(BLOG_VISIBILITY.PRIVATE)
const loadedContent = ref('')
const editorRef = ref(null)
let vditor = null

const isPublished = computed(() => status.value === BLOG_STATUS.PUBLISHED)

onMounted(async () => {
  if (blogId.value) {
    try {
      const data = await getBlogDetail(blogId.value)
      title.value = data.title || ''
      status.value = data.status ?? BLOG_STATUS.DRAFT
      isPublic.value = data.isPublic ?? BLOG_VISIBILITY.PRIVATE
      loadedContent.value = data.content || ''
    } catch {
      ElMessage.error('加载文章失败')
    }
  }

  await nextTick()
  vditor = new Vditor(editorRef.value, {
    height: 520,
    mode: 'sv',
    placeholder: '开始写作...',
    value: loadedContent.value,
    toolbar: [
      'emoji', 'headings', 'bold', 'italic', 'strike', '|',
      'line', 'quote', 'list', 'ordered-list', 'check', 'code', 'inline-code', '|',
      'link', 'upload', '|',
      'undo', 'redo', '|',
      'outline', 'preview', 'fullscreen'
    ],
    upload: {
      url: '/api/file/upload',
      fieldName: 'file',
      headers: authStore.token ? { Authorization: `Bearer ${authStore.token}` } : {},
      format: (files, responseText) => {
        try {
          const res = JSON.parse(responseText)
          if (res.code === 0 && res.data && res.data.url) {
            return JSON.stringify({ code: 0, msg: '', data: { errFiles: [], succMap: { [files[0].name]: res.data.url } } })
          }
        } catch {
          // ignore
        }
        return JSON.stringify({ code: 1, msg: '上传失败', data: null })
      }
    },
    preview: {
      hljs: { enable: true, lineNumber: true },
      anchor: 1
    },
    cache: { enable: false },
    after: () => {
      vditor.setValue(loadedContent.value)
    }
  })
})

onBeforeUnmount(() => {
  if (vditor) vditor.destroy()
})

function getContent() {
  return vditor ? vditor.getValue() : ''
}

async function saveContent() {
  const content = getContent()
  if (!content.trim()) {
    ElMessage.warning('请输入正文内容')
    return false
  }
  await updateBlog({
    id: blogId.value,
    content,
    title: title.value || undefined
  })
  return true
}

async function handleSave() {
  saving.value = true
  try {
    if (await saveContent()) {
      ElMessage.success('保存成功')
    }
  } finally {
    saving.value = false
  }
}

async function handlePublish() {
  publishing.value = true
  try {
    if (!(await saveContent())) return
    if (!isPublished.value) {
      await publishBlog(blogId.value)
      status.value = BLOG_STATUS.PUBLISHED
    }
    ElMessage.success(isPublished.value ? '已更新' : '发布成功')
    router.push({ name: 'article', params: { id: blogId.value } })
  } finally {
    publishing.value = false
  }
}

async function handleVisibilityChange(val) {
  togglingVisibility.value = true
  try {
    await changeBlogVisibility(blogId.value, val)
    isPublic.value = val
    ElMessage.success(val === BLOG_VISIBILITY.PUBLIC ? '已设为公开' : '已设为私有')
  } catch {
    // revert on failure
    isPublic.value = val === BLOG_VISIBILITY.PUBLIC ? BLOG_VISIBILITY.PRIVATE : BLOG_VISIBILITY.PUBLIC
  } finally {
    togglingVisibility.value = false
  }
}

async function handleDelete() {
  try {
    await ElMessageBox.confirm(
      '删除后无法恢复，确定删除这篇博客吗？',
      '删除确认',
      {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        confirmButtonClass: 'el-button--danger'
      }
    )
  } catch {
    return
  }
  deleting.value = true
  try {
    await deleteBlog(blogId.value)
    ElMessage.success('已删除')
    const authorId = authStore.userInfo?.id
    if (authorId) {
      router.push({ name: 'author', params: { id: authorId } })
    } else {
      router.push('/')
    }
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <div class="edit-page container">
    <div class="edit-header">
      <el-input
        v-model="title"
        placeholder="输入文章标题..."
        class="edit-title"
        maxlength="150"
        show-word-limit
        size="large"
      />
      <div class="edit-actions">
        <el-button @click="handleSave" :loading="saving">保存草稿</el-button>
        <el-button type="primary" @click="handlePublish" :loading="publishing">
          {{ isPublished ? '更新并查看' : '发布' }}
        </el-button>
      </div>
    </div>

    <div class="edit-subbar">
      <el-tag :type="isPublished ? 'success' : 'info'" effect="plain" size="small">
        {{ isPublished ? '已发布' : '草稿' }}
      </el-tag>

      <div class="edit-visibility">
        <span class="edit-visibility__label">可见性</span>
        <el-switch
          :model-value="isPublic"
          :active-value="BLOG_VISIBILITY.PUBLIC"
          :inactive-value="BLOG_VISIBILITY.PRIVATE"
          active-text="公开"
          inactive-text="私有"
          inline-prompt
          :loading="togglingVisibility"
          @change="handleVisibilityChange"
        />
      </div>

      <el-button type="danger" plain :loading="deleting" @click="handleDelete">删除</el-button>
    </div>

    <div ref="editorRef" class="edit-editor" />
  </div>
</template>

<style lang="scss" scoped>
.edit-page {
  padding-top: 24px;
  padding-bottom: 48px;
}

.edit-header {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 16px;
}

.edit-title {
  flex: 1;
}

.edit-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.edit-subbar {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.edit-visibility {
  display: flex;
  align-items: center;
  gap: 8px;
}

.edit-visibility__label {
  font-size: 14px;
  color: var(--color-text-secondary);
}

.edit-editor {
  border-radius: var(--radius-base);
  overflow: hidden;
}
</style>
