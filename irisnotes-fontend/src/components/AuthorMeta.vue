<script setup>
import { formatDate, formatNumber } from '@/utils/format'

defineProps({
  user: {
    type: Object,
    required: true
  },
  loading: {
    type: Boolean,
    default: false
  }
})
</script>

<template>
  <div class="author-meta">
    <el-skeleton v-if="loading" :rows="2" animated />
    <template v-else>
      <div class="author-meta__avatar">
        <el-avatar :size="64" :src="user.avatar">
          <span class="author-meta__avatar-text">{{ (user.nickname || '?')[0] }}</span>
        </el-avatar>
      </div>
      <div class="author-meta__info">
        <h2 class="author-meta__name">{{ user.nickname }}</h2>
        <p class="author-meta__desc">
          加入于 {{ formatDate(user.createTime) }}
          <template v-if="user.articleCount != null">
            <span class="blog-card__sep">·</span>
            {{ formatNumber(user.articleCount) }} 篇文章
          </template>
        </p>
      </div>
    </template>
  </div>
</template>

<style lang="scss" scoped>
.author-meta {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 32px 0;
  border-bottom: 1px solid var(--color-border);
  margin-bottom: 24px;
}

.author-meta__avatar {
  flex-shrink: 0;
}

.author-meta__avatar-text {
  font-size: 24px;
  color: var(--color-text-secondary);
}

.author-meta__name {
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 4px;
}

.author-meta__desc {
  font-size: 14px;
  color: var(--color-text-secondary);
}
</style>
