<script setup lang="ts">
import DrinkCup from '@/components/DrinkCup/index.vue'

defineProps<{ message: string; compact?: boolean }>()
</script>

<template>
  <div class="desk-empty" :class="{ 'desk-empty--compact': compact }">
    <DrinkCup name="Trà sữa" :size="compact ? 40 : 72" :tile="false" />
    <p>{{ message }}</p>
  </div>
</template>
