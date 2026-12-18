<script setup>
import { computed } from 'vue'
import GuestIcon from './GuestIcon.vue'

const props = defineProps({
  status: { type: String, required: true },
  label: { type: String, required: true },
})
const steps = [
  { tone: 'pending', label: 'Đã nhận' },
  { tone: 'preparing', label: 'Đang pha' },
  { tone: 'done', label: 'Hoàn tất' },
]
const current = computed(() => ({ PENDING: 0, PREPARING: 1, READY: 2, COMPLETED: 2 })[props.status] ?? -1)
</script>

<template>
  <section class="progress" aria-label="Tiến trình đơn">
    <p v-if="status === 'CANCELED'" class="canceled"><span></span>{{ label }}</p>
    <template v-else>
      <ol>
        <li v-for="(step, index) in steps" :key="step.tone" :class="[step.tone, { reached: index <= current }]"
          :aria-current="index === current ? 'step' : undefined">
          <span class="dot"><GuestIcon v-if="index < current" name="check" /></span>
          <span>{{ step.label }}</span>
        </li>
      </ol>
      <p v-if="status === 'READY' || status === 'COMPLETED'" class="status-detail">{{ label }}</p>
    </template>
  </section>
</template>

<style scoped>
.progress { padding: var(--sd-s3); margin-bottom: var(--sd-s3); border-radius: var(--sd-r-md); background: var(--sd-surface); box-shadow: var(--sd-shadow-1); }
.progress ol { display: grid; grid-template-columns: repeat(3, 1fr); margin: 0; padding: 0; list-style: none; }
.progress li { position: relative; display: grid; justify-items: center; gap: var(--sd-s1); color: var(--sd-ink-2); font-size: var(--sd-fs-caption); text-align: center; }
.progress li + li::before { position: absolute; top: 11px; right: calc(50% + 16px); width: calc(100% - 32px); height: 2px; background: var(--sd-line); content: ''; }
.progress li.pending { --step-color: var(--sd-pending); --step-bg: var(--sd-pending-soft); }
.progress li.preparing { --step-color: var(--sd-preparing); --step-bg: var(--sd-preparing-soft); }
.progress li.done { --step-color: var(--sd-done); --step-bg: var(--sd-done-soft); }
.dot { display: grid; box-sizing: border-box; width: 24px; height: 24px; place-items: center; border: 2px solid var(--sd-line); border-radius: var(--sd-r-pill); background: var(--sd-bg); }
.reached .dot { border-color: var(--step-color); background: var(--step-bg); }
.dot svg { width: 16px; height: 16px; color: var(--sd-ink); }
.progress [aria-current="step"] { color: var(--sd-ink); font-weight: var(--sd-fw-bold); }
.progress [aria-current="step"] .dot::after, .canceled span { width: 8px; height: 8px; border-radius: var(--sd-r-pill); background: var(--step-color); content: ''; }
.progress .canceled { --step-color: var(--sd-danger); display: flex; align-items: center; gap: var(--sd-s2); margin: 0; padding: var(--sd-s2); background: var(--sd-danger-soft); color: var(--sd-ink); border-radius: var(--sd-r-sm); }
.progress .status-detail { margin: var(--sd-s2) 0 0; text-align: center; color: var(--sd-ink-2); font-size: var(--sd-fs-caption); }
</style>
