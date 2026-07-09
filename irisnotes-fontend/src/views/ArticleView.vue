<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getBlogDetail } from '@/api/blog'
import { formatDate, formatNumber } from '@/utils/format'
import MarkdownViewer from '@/components/MarkdownViewer.vue'

const route = useRoute()
const router = useRouter()
const blog = ref(null)
const loading = ref(true)
const error = ref(null)

onMounted(async () => {
  try {
    blog.value = await getBlogDetail(route.params.id)
  } catch (err) {
    error.value = err.message || '加载失败'
  } finally {
    loading.value = false
  }
})

function goAuthor(id) {
  router.push({ name: 'author', params: { id } })
}
</script>

<template>
  <div class="article-page container container--narrow">
    <div v-if="loading" class="article-page__loading">
      <el-skeleton :rows="8" animated />
    </div>

    <div v-else-if="error" class="article-page__error">
      <el-result icon="error" :title="error">
        <template #extra>
          <el-button type="primary" @click="router.push('/')">返回首页</el-button>
        </template>
      </el-result>
    </div>

    <template v-else>
      <header class="article-header">
        <h1 class="article-header__title">{{ blog?.title }}</h1>
        <div class="article-header__meta">
          <span class="article-header__author" @click="goAuthor(blog?.authorId)">{{ blog?.authorName || blog?.nickname }}</span>
          <span class="blog-card__sep">·</span>
          <span>{{ formatDate(blog?.createTime) }}</span>
          <span class="blog-card__sep">·</span>
          <span>{{ formatNumber(blog?.viewCount) }} 阅读</span>
          <span class="blog-card__sep">·</span>
          <span>{{ formatNumber(blog?.likeCount) }} 赞</span>
        </div>
      </header>
      <MarkdownViewer :content="blog?.content" />
    </template>
  </div>
</template>

<style lang="scss" scoped>
.article-page {
  padding-top: 32px;
  padding-bottom: 40px;
}

.article-header {
  margin-bottom: 32px;
  padding-bottom: 24px;
  border-bottom: 1px solid var(--color-border);
}

.article-header__title {
  font-size: 28px;
  font-weight: 700;
  line-height: 1.4;
  margin-bottom: 12px;
}

.article-header__meta {
  font-size: 14px;
  color: var(--color-text-secondary);
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
}

.article-header__author {
  color: var(--color-primary);
  cursor: pointer;

  &:hover {
    color: var(--color-primary-hover);
  }
}

.article-page__loading,
.article-page__error {
  padding: 80px 0;
}
</style>
