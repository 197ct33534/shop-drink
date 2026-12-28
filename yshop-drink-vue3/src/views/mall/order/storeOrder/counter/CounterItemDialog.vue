<template>
  <el-dialog v-model="visible" :title="item?.name" width="min(560px, 94vw)" top="6vh" append-to-body class="counter-item">
    <template v-if="item">
      <fieldset v-for="(group, index) in item.groups" :key="index" class="counter-item__group">
        <legend>{{ group.name === 'Size' ? 'Cỡ ly' : group.name }}</legend>
        <button
          v-for="value in group.values"
          :key="value"
          type="button"
          class="counter-chip"
          :aria-pressed="choices[index] === value"
          :disabled="choices[index] !== value && !isChoiceAvailable(item, choices, index, value)"
          @click="choices[index] = choices[index] === value ? '' : value"
        >
          {{ value }}
        </button>
      </fieldset>
      <label class="counter-item__note">
        <span>Ghi chú cho ly này</span>
        <el-input v-model="note" :maxlength="MAX_NOTE" show-word-limit placeholder="Ví dụ: ít đá, cho thêm ống hút" />
      </label>
      <div class="counter-item__quantity">
        <span>Số ly</span>
        <el-input-number v-model="quantity" :min="1" :max="Math.max(1, available)" :precision="0" :disabled="!available" />
        <span class="desk-subtle" role="status">{{ stockNote }}</span>
      </div>
    </template>
    <template #footer>
      <el-button @click="visible = false">Quay lại</el-button>
      <el-button type="primary" :disabled="!variant || !available || full" @click="submit">
        {{ line ? 'Lưu' : 'Thêm vào giỏ' }}<template v-if="variant"> · {{ formatMoney(Number(variant.price) * quantity, 'VND') }}</template>
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import type { CounterItem } from '@/api/mall/order/storeOrder/counter'
import { formatMoney } from '@/utils/formatMoney'
import {
  describeChoices, findVariant, initialChoices, isChoiceAvailable, lineKey, MAX_LINES, MAX_NOTE, MAX_QUANTITY,
  quantityElsewhere, type CartLine
} from './cart.mjs'

/** Chọn tùy chọn, số ly và ghi chú. Có `line` là đang sửa một dòng trong giỏ. */
const props = defineProps<{ item?: CounterItem; line?: CartLine; lines: CartLine[] }>()
const emit = defineEmits<{ save: [line: CartLine] }>()
const visible = defineModel<boolean>({ required: true })
const choices = ref<string[]>([])
const quantity = ref(1)
const note = ref('')

// Không dùng flush 'sync': lúc đó `item` và `line` của lần mở trước chưa kịp đổi.
watch(visible, (open) => {
  if (!open || !props.item) return
  choices.value = props.line ? [...props.line.choices] : initialChoices(props.item)
  quantity.value = props.line?.quantity ?? 1
  note.value = props.line?.note ?? ''
})

const variant = computed(() => props.item && findVariant(props.item, choices.value))
const available = computed(() => {
  if (!variant.value || !props.item) return 0
  const elsewhere = quantityElsewhere(props.lines, props.item.id, variant.value.sku, props.line && lineKey(props.line))
  return Math.max(0, Math.min(variant.value.stock, MAX_QUANTITY) - elsewhere)
})
const full = computed(() => !props.line && props.lines.length >= MAX_LINES)
const stockNote = computed(() => {
  if (full.value) return `Giỏ đã đủ ${MAX_LINES} dòng.`
  if (!variant.value) return props.item?.groups.length ? 'Chọn đủ các tùy chọn.' : ''
  if (!available.value) return 'Đã hết, hoặc phần còn lại đang nằm trong giỏ.'
  return available.value <= 10 ? `Còn ${available.value} ly` : ''
})
watch(available, (left) => {
  if (left && quantity.value > left) quantity.value = left
})

const submit = () => {
  if (!props.item || !variant.value || !available.value || full.value) return
  emit('save', {
    productId: props.item.id,
    sku: variant.value.sku,
    name: props.item.name,
    choices: [...choices.value],
    options: describeChoices(props.item, choices.value),
    price: Number(variant.value.price),
    quantity: quantity.value,
    note: note.value
  })
  visible.value = false
}
</script>

<style>
.counter-chip {
  min-height: 44px;
  padding: 0 var(--sd-s4);
  border: 1px solid var(--sd-line);
  border-radius: var(--sd-r-pill);
  background: var(--sd-surface);
  color: var(--sd-ink);
  font: inherit;
  font-weight: var(--sd-fw-semi);
  white-space: nowrap;
  cursor: pointer;
}

.counter-chip[aria-pressed='true'] {
  border-color: var(--sd-brand);
  background: var(--sd-brand);
  color: var(--sd-surface);
}

.counter-chip:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.counter-item__group .counter-chip:disabled {
  text-decoration: line-through;
}

.counter-chip:focus-visible {
  outline: 2px solid var(--sd-brand);
  outline-offset: 2px;
}

.counter-item__group {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sd-s2);
  margin: 0 0 var(--sd-s4);
  padding: 0;
  border: 0;
}

.counter-item__group legend {
  margin-bottom: var(--sd-s2);
  padding: 0;
  font-weight: var(--sd-fw-semi);
}

.counter-item__note {
  display: grid;
  gap: var(--sd-s2);
  margin-bottom: var(--sd-s4);
  font-weight: var(--sd-fw-semi);
}

.counter-item__quantity {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--sd-s3);
}

.counter-item .el-input__wrapper,
.counter-item .el-button {
  min-height: 44px;
}

.counter-item .el-input-number {
  width: 160px;
}
</style>
