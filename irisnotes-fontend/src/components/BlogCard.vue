<script setup>
import { Picture } from '@element-plus/icons-vue'
import { formatDate, formatNumber } from '@/utils/format'
import { BLOG_STATUS, BLOG_VISIBILITY } from '@/utils/constants'

defineProps({
  blog: {
    type: Object,
    required: true
  },
  owner: {
    type: Boolean,
    default: false
  }
})

defineEmits(['click', 'click-author', 'edit'])
</script>

<template>
  <article class="blog-card" @click="$emit('click', blog)">
    <div class="blog-card__cover" v-if="blog.cover">
      <el-image :src="blog.cover" :alt="blog.title" fit="cover" lazy>
        <template #error>
          <div class="blog-card__cover-error">
            <el-icon><Picture /></el-icon>
          </div>
        </template>
      </el-image>
    </div>
    <div class="blog-card__body">
      <h3 class="blog-card__title">
        <template v-if="owner">
          <el-tag v-if="blog.status === BLOG_STATUS.DRAFT" size="small" type="info" effect="plain" class="blog-card__tag">草稿</el-tag>
          <el-tag v-else-if="blog.isPublic === BLOG_VISIBILITY.PRIVATE" size="small" type="warning" effect="plain" class="blog-card__tag">私有</el-tag>
        </template>
        <span class="blog-card__title-text">{{ blog.title || '无标题' }}</span>
      </h3>
      <p class="blog-card__summary">{{ blog.summary }}</p>
      <div class="blog-card__meta">
        <span class="blog-card__author" @click.stop="$emit('click-author', blog)">
          {{ blog.authorName || blog.nickname }}
        </span>
        <span class="blog-card__sep">·</span>
        <span>{{ formatNumber(blog.viewCount) }} 阅读</span>
        <span class="blog-card__sep">·</span>
        <span>{{ formatNumber(blog.likeCount) }} 赞</span>
        <span class="blog-card__sep">·</span>
        <span>{{ formatDate(blog.createTime) }}</span>
        <template v-if="owner">
          <el-button
            class="blog-card__edit"
            type="primary"
            link
            size="small"
            @click.stop="$emit('edit', blog)"
          >
            编辑
          </el-button>
        </template>
      </div>
    </div>
  </article>
</template>

<style lang="scss" scoped>
.blog-card {
  display: flex;
  gap: 20px;
  padding: 20px;
  background: var(--color-bg-card);
  border-radius: var(--radius-base);
  cursor: pointer;
  transition: box-shadow 0.2s;

  &:hover {
    box-shadow: 0 2px 12px var(--color-shadow);
  }
}

.blog-card__cover {
  flex-shrink: 0;
  width: 200px;
  height: 130px;
  border-radius: 6px;
  overflow: hidden;
  background: var(--color-bg-page);

  .el-image {
    width: 100%;
    height: 100%;
  }
}

.blog-card__cover-error {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--color-text-placeholder);
  font-size: 28px;
}

.blog-card__body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.blog-card__title {
  font-size: 18px;
  font-weight: 600;
  margin-bottom: 8px;
  color: var(--color-text-primary);
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.blog-card__tag {
  flex-shrink: 0;
}

.blog-card__title-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.blog-card__summary {
  font-size: 14px;
  line-height: 1.6;
  color: var(--color-text-secondary);
  margin-bottom: 12px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.blog-card__meta {
  font-size: 13px;
  color: var(--color-text-secondary);
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
}

.blog-card__author {
  color: var(--color-primary);
  cursor: pointer;
  transition: color 0.2s;

  &:hover {
    color: var(--color-primary-hover);
  }
}

.blog-card__sep {
  user-select: none;
}

.blog-card__edit {
  margin-left: auto;
}

@media (max-width: 1023px) {
  .blog-card__cover {
    width: 160px;
    height: 104px;
  }
}

@media (max-width: 767px) {
  .blog-card {
    flex-direction: column;
    gap: 12px;
  }

  .blog-card__cover {
    width: 100%;
    height: auto;
    aspect-ratio: 16 / 9;
  }
}

@media (max-width: 479px) {
  .blog-card__cover {
    display: none;
  }
}
</style>
