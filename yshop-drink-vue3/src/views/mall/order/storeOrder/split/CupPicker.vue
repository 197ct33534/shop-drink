<template>
  <ul class="cups">
    <li v-for="line in lines" :key="line.id">
      <div class="cups__name">
        <strong>{{ line.name }}</strong>
        <span v-if="line.options.length" class="desk-subtle">{{ line.options.join(' · ') }}</span>
        <span v-if="line.note" class="desk-subtle">Ghi chú: {{ line.note }}</span>
        <span class="desk-subtle">{{ formatMoney(line.unitPrice, 'VND') }} · {{ line.hint }}</span>
      </div>
      <div v-if="line.left" class="cups__stepper">
        <button
          type="button"
          :aria-label="`Bớt một ly ${line.name}`"
          :disabled="disabled || !picked[line.id]"
          @click="change(line, -1)"
        >−</button>
        <output :aria-label="`Số ly ${line.name} ${purpose}`">{{ picked[line.id] ?? 0 }}</output>
        <button
          type="button"
          :aria-label="`Thêm một ly ${line.name}`"
          :disabled="disabled || (picked[line.id] ?? 0) >= line.left"
          @click="change(line, 1)"
        >+</button>
      </div>
    </li>
  </ul>
</template>

<script setup lang="ts">
import { formatMoney } from '@/utils/formatMoney'

interface CupLine {
  id: number
  name: string
  options: string[]
  note: string | null
  unitPrice: string
  /** Số ly còn chọn được. Bằng 0 thì chỉ hiện món, không hiện nút. */
  left: number
  hint: string
}

/** Chọn số ly ở từng dòng món, dùng cho tách tiền và hoàn món. */
defineProps<{
  lines: CupLine[]
  /** Đọc kèm số ly cho trình đọc màn hình, ví dụ "khách này trả". */
  purpose: string
  disabled?: boolean
}>()
const picked = defineModel<Record<number, number>>({ required: true })
const change = (line: CupLine, by: number) => {
  picked.value = { ...picked.value, [line.id]: (picked.value[line.id] ?? 0) + by }
}
</script>

<style scoped>
.cups {
  padding: 0;
  margin: 0;
  list-style: none;
}

.cups li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--sd-s3);
  padding: var(--sd-s2) 0;
  border-top: 1px solid var(--sd-line);
}

.cups__name {
  display: grid;
  min-width: 0;
  overflow-wrap: anywhere;
}

.cups .desk-subtle {
  margin: 0;
}

.cups__stepper {
  display: grid;
  flex: none;
  grid-template-columns: 44px 36px 44px;
  align-items: center;
  text-align: center;
}

.cups__stepper button {
  height: 44px;
  border: 1px solid var(--sd-line);
  border-radius: var(--sd-r-sm);
  background: var(--sd-surface);
  color: var(--sd-ink);
  font-size: var(--sd-fs-h2);
  cursor: pointer;
}

.cups__stepper button:disabled {
  opacity: .4;
  cursor: not-allowed;
}

.cups__stepper output {
  font-weight: var(--sd-fw-bold);
}
</style>
