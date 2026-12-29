<script setup>
import DrinkCup from './DrinkCup.vue'

defineProps({
  items: { type: Array, required: true },
  imageFor: { type: Function, required: true },
  formatPrice: { type: Function, required: true },
})
</script>

<template>
  <ul class="order-lines">
    <li v-for="line in items" :key="line.key">
      <DrinkCup :name="line.name" :src="imageFor(line)" :size="44" />
      <div>
        <h3>{{ line.name }} × {{ line.quantity }}</h3>
        <p v-if="line.options?.length">{{ line.options.join(' · ') }}</p>
        <p v-if="line.returned">Đã hoàn {{ line.returned }} ly</p>
        <p v-if="line.note">Ghi chú: {{ line.note }}</p>
      </div>
      <strong>{{ formatPrice(line.lineTotal) }}</strong>
    </li>
  </ul>
</template>

<style scoped>
.order-lines { list-style: none; margin: 0; padding: 0; }
.order-lines li { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: start; gap: var(--sd-s2); padding-block: var(--sd-s2); }
.order-lines li + li { border-top: 1px solid var(--sd-line); }
.order-lines h3, .order-lines p { margin: 0; }
.order-lines h3 { font-size: var(--sd-fs-body); font-weight: var(--sd-fw-semi); line-height: 1.25; }
.order-lines p { margin-top: var(--sd-s1); color: var(--sd-ink-2); font-size: var(--sd-fs-caption); line-height: 1.3; }
.order-lines strong { color: var(--sd-brand-strong); font-size: var(--sd-fs-small); white-space: nowrap; }
</style>
