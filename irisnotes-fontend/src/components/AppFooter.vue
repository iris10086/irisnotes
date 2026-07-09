<script setup>
</script>

<template>
  <footer class="app-footer">
    <p class="app-footer__text">IrisNotes &copy; {{ new Date().getFullYear() }}</p>
  </footer>
</template>

<style lang="scss" scoped>
.app-footer {
  height: 60px;
  background: var(--color-bg-header);
  border-top: 1px solid var(--color-border);
  display: flex;
  align-items: center;
  justify-content: center;
}

.app-footer__text {
  color: var(--color-text-secondary);
  font-size: 13px;
}
</style>
