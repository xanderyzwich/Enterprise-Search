<script setup lang="ts">
// Placeholder page: shows whether the API answers through the /api proxy.
const apiStatus = ref<'checking' | 'up' | 'down'>('checking')

onMounted(async () => {
  try {
    const health = await $fetch<{ status: string }>('/api/actuator/health')
    apiStatus.value = health.status === 'UP' ? 'up' : 'down'
  } catch {
    apiStatus.value = 'down'
  }
})
</script>

<template>
  <main>
    <h1>Enterprise Search</h1>
    <p>API status: {{ apiStatus }}</p>
  </main>
</template>
