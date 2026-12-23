<script setup>
import { computed, ref, watch } from 'vue'
import { VUE_APP_API_URL } from '@/config/index.js'
import { drinkImageUrl } from '@/utils/drinkImage.mjs'
import { drinkVisual } from '@/utils/drinkVisual.js'

const props = defineProps({
  name: { type: String, default: '' },
  size: { type: Number, default: 56 },
  src: { type: String, default: '' },
  fluid: Boolean,
})
const photo = computed(() => drinkImageUrl(props.src, import.meta.env.VITE_MALL_API_URL || VUE_APP_API_URL))
const failed = ref(false)
watch(() => props.src, () => { failed.value = false })
const visual = computed(() => drinkVisual(props.name))
</script>

<template>
  <span class="drink-cup" :style="{ width: fluid ? '100%' : size + 'px', backgroundColor: visual.tile }" aria-hidden="true">
    <img v-if="photo && !failed" :key="photo" :src="photo" loading="lazy" alt="" @error="failed = true" />
    <svg v-else viewBox="0 0 64 80" xmlns="http://www.w3.org/2000/svg">
      <rect x="35" y="1" width="5" height="24" rx="2.5" fill="var(--sd-brand)" transform="rotate(14 37.5 13)" />
      <path d="M11 22 Q32 9 53 22 Z" fill="var(--sd-surface)" stroke="var(--sd-ink)" stroke-opacity=".08" />
      <rect x="8" y="20" width="48" height="7" rx="3.5" fill="var(--sd-surface)" stroke="var(--sd-ink)" stroke-opacity=".1" />
      <path d="M11 27 L53 27 L48 74 Q47.4 78 43 78 L21 78 Q16.6 78 16 74 Z"
        fill="var(--sd-surface)" fill-opacity=".7" stroke="var(--sd-ink)" stroke-opacity=".1" />
      <path d="M12 35 L52 35 L48 74 Q47.4 78 43 78 L21 78 Q16.6 78 16 74 Z" :fill="visual.tint" />
      <path d="M13 46 L51 46 L49.7 58 L14.3 58 Z" fill="var(--sd-brand)" />
      <path d="M27 52 q5 -6 10 0 q-5 6 -10 0 Z" fill="var(--sd-surface)" fill-opacity=".9" />
      <g v-if="visual.pearls" fill="var(--sd-ink)">
        <circle cx="22" cy="72" r="2.6" /><circle cx="28" cy="74" r="2.6" />
        <circle cx="34" cy="72.5" r="2.6" /><circle cx="40" cy="74" r="2.6" />
        <circle cx="25" cy="67.5" r="2.6" /><circle cx="37" cy="68" r="2.6" />
      </g>
      <path d="M17.5 31 L20.5 72" stroke="var(--sd-surface)" stroke-opacity=".55" stroke-width="3" stroke-linecap="round" />
    </svg>
  </span>
</template>

<style scoped>
.drink-cup { position: relative; display: block; flex: none; aspect-ratio: 1; border-radius: var(--sd-r-md); }
.drink-cup img { position: absolute; inset: 0; width: 100%; height: 100%; border-radius: inherit; object-fit: cover; }
.drink-cup svg { position: absolute; inset: 14% 0; height: 72%; width: 100%; }
</style>
