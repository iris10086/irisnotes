<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getRecentBlogs, createBlog } from '@/api/blog'
import { useAuthStore } from '@/stores/auth'
import BlogList from '@/components/BlogList.vue'

const router = useRouter()
const authStore = useAuthStore()
const blogs = ref([])
const loading = ref(true)

onMounted(async () => {
  try {
    blogs.value = await getRecentBlogs()
  } catch {
    blogs.value = []
    ElMessage.error('文章加载失败，请稍后重试')
  } finally {
    loading.value = false
  }
})

function handleClickItem(blog) {
  router.push({ name: 'article', params: { id: blog.id } })
}

function handleClickAuthor(blog) {
  router.push({ name: 'author', params: { id: blog.authorId } })
}

async function handleWrite() {
  if (!authStore.token) {
    ElMessage.warning('请先登录')
    return
  }
  try {
    const data = await createBlog()
    router.push({ name: 'blogEdit', params: { id: data.id } })
  } catch {
    // error handled by interceptor
  }
}
</script>

<template>
  <div class="home-page">
    <section class="home-hero">
      <h1 class="home-hero__title">IrisNotes</h1>
      <p class="home-hero__subtitle">记录思考，分享知识</p>
    </section>
    <section class="container home-content">
      <div class="home-toolbar">
        <el-button type="primary" @click="handleWrite">写博客</el-button>
      </div>
      <BlogList
        :blogs="blogs"
        :loading="loading"
        @click-item="handleClickItem"
        @click-author="handleClickAuthor"
      />
    </section>
  </div>
</template>

<style lang="scss" scoped>
.home-hero {
  text-align: center;
  padding: 48px 20px 40px;
}

.home-hero__title {
  font-size: 32px;
  font-weight: 700;
  color: var(--color-primary);
  margin-bottom: 8px;
}

.home-hero__subtitle {
  font-size: 16px;
  color: var(--color-text-secondary);
}

.home-content {
  padding-bottom: 48px;
}

.home-toolbar {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 16px;
}

@media (max-width: 1023px) {
  .home-content {
    max-width: 90vw;
  }
}

@media (max-width: 767px) {
  .home-content {
    max-width: 100%;
    padding-left: 16px;
    padding-right: 16px;
  }

  .home-hero {
    padding: 32px 16px 28px;
  }

  .home-hero__title {
    font-size: 26px;
  }

  .home-hero__subtitle {
    font-size: 14px;
  }
}
</style>
