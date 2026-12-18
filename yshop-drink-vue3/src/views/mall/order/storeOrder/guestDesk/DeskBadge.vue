<script setup lang="ts">
import type { DeskTone } from './status'

defineProps<{ tone: DeskTone }>()
</script>

<template>
  <span class="desk-badge" :data-tone="tone"><slot></slot></span>
</template>
