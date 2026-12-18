<script setup lang="ts">
// Hình ly đồ uống dùng chung. Đặc tả: demo/design/drink-cup.md
import { computed } from 'vue'
import { drinkVisual } from '@/utils/drinkVisual'

defineOptions({ name: 'DrinkCup' })

const props = withDefaults(defineProps<{ name?: string | null; size?: number; tile?: boolean }>(), {
  name: '',
  size: 56,
  tile: true
})
const visual = computed(() => drinkVisual(props.name))
</script>

<template>
  <span
    class="drink-cup"
    :class="{ 'drink-cup--tile': tile }"
    :style="{ width: `${size}px`, height: `${size}px`, background: tile ? visual.tile : 'transparent' }"
  >
    <svg viewBox="0 0 64 80" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
      <rect x="35" y="1" width="5" height="24" rx="2.5" fill="#0f6b4f" transform="rotate(14 37.5 13)" />
      <path d="M11 22 Q32 9 53 22 Z" fill="#ffffff" stroke="#1d1a17" stroke-opacity=".08" />
      <rect x="8" y="20" width="48" height="7" rx="3.5" fill="#ffffff" stroke="#1d1a17" stroke-opacity=".1" />
      <path
        d="M11 27 L53 27 L48 74 Q47.4 78 43 78 L21 78 Q16.6 78 16 74 Z"
        fill="#ffffff"
        fill-opacity=".7"
        stroke="#1d1a17"
        stroke-opacity=".1"
      />
      <path d="M12 35 L52 35 L48 74 Q47.4 78 43 78 L21 78 Q16.6 78 16 74 Z" :fill="visual.tint" />
      <path d="M13 46 L51 46 L49.7 58 L14.3 58 Z" fill="#0f6b4f" />
      <path d="M27 52 q5 -6 10 0 q-5 6 -10 0 Z" fill="#ffffff" fill-opacity=".9" />
      <g v-if="visual.pearls" fill="#2a1a12">
        <circle cx="22" cy="72" r="2.6" />
        <circle cx="28" cy="74" r="2.6" />
        <circle cx="34" cy="72.5" r="2.6" />
        <circle cx="40" cy="74" r="2.6" />
        <circle cx="25" cy="67.5" r="2.6" />
        <circle cx="37" cy="68" r="2.6" />
      </g>
      <path d="M17.5 31 L20.5 72" stroke="#ffffff" stroke-opacity=".55" stroke-width="3" stroke-linecap="round" />
    </svg>
  </span>
</template>

<style scoped>
.drink-cup {
  display: inline-grid;
  place-items: center;
  flex: none;
}
.drink-cup--tile {
  border-radius: var(--sd-r-md, 14px);
}
.drink-cup svg {
  height: 72%;
  width: auto;
}
</style>
