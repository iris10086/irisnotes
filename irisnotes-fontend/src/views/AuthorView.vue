<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getAuthorBlogs } from '@/api/blog'
import { getUserInfo } from '@/api/user'
import { useAuthStore } from '@/stores/auth'
import { PAGE_SIZE, BLOG_STATUS } from '@/utils/constants'
import AuthorMeta from '@/components/AuthorMeta.vue'
import BlogList from '@/components/BlogList.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const author = ref(null)
const blogs = ref([])
const loadingAuthor = ref(true)
const loadingBlogs = ref(true)
const error = ref(null)
const currentPage = ref(1)
const total = ref(0)

const isOwner = computed(() => {
  return authStore.token && String(authStore.userInfo?.id) === String(route.params.id)
})

onMounted(async () => {
  try {
    const [userData, blogData] = await Promise.all([
      getUserInfo(route.params.id),
      getAuthorBlogs(route.params.id, 1, PAGE_SIZE)
    ])
    author.value = userData
    blogs.value = blogData.list || []
    total.value = blogData.total || 0
  } catch (err) {
    error.value = err.message || '加载失败'
  } finally {
    loadingAuthor.value = false
    loadingBlogs.value = false
  }
})

async function handlePageChange(page) {
  loadingBlogs.value = true
  try {
    const data = await getAuthorBlogs(route.params.id, page, PAGE_SIZE)
    blogs.value = data.list || []
    total.value = data.total || 0
    currentPage.value = page
  } catch {
    blogs.value = []
  } finally {
    loadingBlogs.value = false
  }
}

function handleClickItem(blog) {
  if (isOwner.value && blog.status === BLOG_STATUS.DRAFT) {
    router.push({ name: 'blogEdit', params: { id: blog.id } })
  } else {
    router.push({ name: 'article', params: { id: blog.id } })
  }
}

function handleClickAuthor(blog) {
  router.push({ name: 'author', params: { id: blog.authorId } })
}

function handleEdit(blog) {
  router.push({ name: 'blogEdit', params: { id: blog.id } })
}
</script>

<template>
  <div class="author-page container">
    <div v-if="error && !author" class="author-page__error">
      <el-result icon="error" :title="error">
        <template #extra>
          <el-button type="primary" @click="router.push('/')">返回首页</el-button>
        </template>
      </el-result>
    </div>

    <template v-else>
      <AuthorMeta :user="author" :loading="loadingAuthor" />

      <section class="author-page__works">
        <div v-if="isOwner" class="author-page__toolbar">
          <span class="author-page__hint">我的作品（含草稿与私有）</span>
        </div>

        <BlogList
          :blogs="blogs"
          :loading="loadingBlogs"
          :owner="isOwner"
          @click-item="handleClickItem"
          @click-author="handleClickAuthor"
          @edit="handleEdit"
        />

        <div v-if="total > PAGE_SIZE" class="author-page__pagination">
          <el-pagination
            v-model:current-page="currentPage"
            :page-size="PAGE_SIZE"
            :total="total"
            layout="prev, pager, next"
            @current-change="handlePageChange"
          />
        </div>
      </section>
    </template>
  </div>
</template>

<style lang="scss" scoped>
.author-page {
  padding-top: 24px;
  padding-bottom: 40px;
}

.author-page__works {
  margin-top: 8px;
}

.author-page__toolbar {
  margin-bottom: 16px;
}

.author-page__hint {
  font-size: 14px;
  color: var(--color-text-secondary);
}

.author-page__pagination {
  display: flex;
  justify-content: center;
  margin-top: 32px;
}

.author-page__error {
  padding: 80px 0;
}
</style>
