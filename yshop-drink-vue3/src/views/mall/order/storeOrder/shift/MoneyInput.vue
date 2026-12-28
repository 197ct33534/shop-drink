<template>
  <el-input
    :model-value="typed"
    inputmode="numeric"
    autocomplete="off"
    :disabled="disabled"
    @update:model-value="type"
  >
    <template #suffix>₫</template>
  </el-input>
</template>

<script setup lang="ts">
/** Ô nhập số đồng nguyên, tự chấm phân cách hàng nghìn. */
defineProps<{ disabled?: boolean }>()
const amount = defineModel<number>()
const typed = computed(() => (amount.value === undefined ? '' : amount.value.toLocaleString('vi-VN')))
const type = (value: string) => {
  const digits = value.replace(/\D/g, '').slice(0, 9)
  amount.value = digits ? Number(digits) : undefined
}
</script>
