<script setup>
import BlogCard from './BlogCard.vue'

defineProps({
  blogs: {
    type: Array,
    default: () => []
  },
  loading: {
    type: Boolean,
    default: false
  },
  owner: {
    type: Boolean,
    default: false
  }
})

defineEmits(['click-item', 'click-author', 'edit'])
</script>

<template>
  <div class="blog-list">
    <div v-if="loading" class="blog-list__items">
      <div v-for="n in 3" :key="n" class="blog-list__skeleton">
        <el-skeleton animated>
          <template #template>
            <div class="blog-list__skeleton-row">
              <el-skeleton-item variant="image" class="blog-list__skeleton-cover" />
              <div class="blog-list__skeleton-body">
                <el-skeleton-item variant="h3" style="width: 50%" />
                <el-skeleton-item variant="text" style="margin-top: 12px" />
                <el-skeleton-item variant="text" style="width: 80%" />
                <el-skeleton-item variant="text" style="width: 40%; margin-top: 12px" />
              </div>
            </div>
          </template>
        </el-skeleton>
      </div>
    </div>

    <div v-else-if="blogs.length === 0" class="blog-list__empty">
      <el-empty description="还没有文章，敬请期待" />
    </div>

    <div v-else class="blog-list__items">
      <BlogCard
        v-for="blog in blogs"
        :key="blog.id"
        :blog="blog"
        :owner="owner"
        @click="$emit('click-item', blog)"
        @click-author="$emit('click-author', blog)"
        @edit="$emit('edit', blog)"
      />
    </div>
  </div>
</template>

<style lang="scss" scoped>
.blog-list__items {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.blog-list__skeleton {
  padding: 20px;
  background: var(--color-bg-card);
  border-radius: var(--radius-base);
}

.blog-list__skeleton-row {
  display: flex;
  gap: 20px;
}

.blog-list__skeleton-cover {
  flex-shrink: 0;
  width: 200px;
  height: 130px;
  border-radius: 6px;
}

.blog-list__skeleton-body {
  flex: 1;
  min-width: 0;
}

.blog-list__empty {
  padding: 48px 0;
}

@media (max-width: 1023px) {
  .blog-list__skeleton-cover {
    width: 160px;
    height: 104px;
  }
}

@media (max-width: 767px) {
  .blog-list__skeleton-row {
    flex-direction: column;
    gap: 12px;
  }

  .blog-list__skeleton-cover {
    width: 100%;
    height: 160px;
  }
}

@media (max-width: 479px) {
  .blog-list__skeleton-cover {
    display: none;
  }
}
</style>
