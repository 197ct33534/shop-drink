<template>
  <div class="hours-windows">
    <div v-for="(item, index) in windows" :key="index" class="hours-window">
      <el-time-picker
        :model-value="item.opensAt"
        format="HH:mm"
        value-format="HH:mm"
        :clearable="false"
        placeholder="Giờ mở"
        :aria-label="`${label}, giờ mở`"
        :disabled="disabled"
        @update:model-value="(opensAt) => change(index, { opensAt })"
      />
      <span>đến</span>
      <el-time-picker
        :model-value="item.closesAt"
        format="HH:mm"
        value-format="HH:mm"
        :clearable="false"
        placeholder="Giờ đóng"
        :aria-label="`${label}, giờ đóng`"
        :disabled="disabled"
        @update:model-value="(closesAt) => change(index, { closesAt })"
      />
      <span v-if="closesNextDay(item)" class="desk-subtle">hôm sau</span>
      <el-button :disabled="disabled" :aria-label="`Bỏ khung giờ này của ${label}`" @click="windows = windows.filter((other) => other !== item)">Bỏ</el-button>
    </div>
    <el-button v-if="windows.length < MAX_WINDOWS" :disabled="disabled" @click="windows = [...windows, nextWindow(windows)]">
      {{ windows.length ? 'Thêm khung giờ' : 'Đặt giờ bán' }}
    </el-button>
  </div>
</template>

<script setup lang="ts">
import type { HoursWindow } from '@/api/mall/store/shop/hours'
import { closesNextDay, MAX_WINDOWS, nextWindow } from './hours.mjs'

defineProps<{ label: string; disabled?: boolean }>()
const windows = defineModel<HoursWindow[]>({ required: true })

const change = (index: number, part: Partial<HoursWindow>) => {
  windows.value = windows.value.map((item, at) => (at === index ? { ...item, ...part } : item))
}
</script>

<style scoped>
.hours-windows,
.hours-window {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sd-s2);
}

.hours-window :deep(.el-date-editor) {
  width: 116px;
  height: 44px;
}

.hours-window .desk-subtle {
  margin: 0;
}

.hours-windows :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>
