<script setup>
import { onMounted, ref, watch } from 'vue'
import Vditor from 'vditor'
import 'vditor/dist/index.css'

const props = defineProps({
  content: {
    type: String,
    default: ''
  }
})

const el = ref(null)

const render = () => {
  if (el.value && props.content) {
    Vditor.preview(el.value, props.content, {
      hljs: { enable: true, lineNumber: true },
      anchor: 1
    })
  }
}

onMounted(render)
watch(() => props.content, render)
</script>

<template>
  <div ref="el" class="markdown-viewer"></div>
</template>

<style lang="scss" scoped>
.markdown-viewer {
  line-height: 1.8;
  font-size: 16px;
  color: var(--color-text-primary);
}
</style>
