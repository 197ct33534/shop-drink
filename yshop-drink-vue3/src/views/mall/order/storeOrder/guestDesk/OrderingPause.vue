<template>
  <div v-if="desk" class="ordering" :data-tone="tone">
    <el-switch
      :model-value="!!desk.pause"
      active-text="Tạm ngừng nhận đơn QR"
      :loading="saving"
      @change="(value) => (value ? openDialog() : resume())"
    />
    <p role="status">
      <template v-if="desk.pause">
        <strong>Khách không gửi được đơn mới.</strong> {{ desk.pause.reason }} ·
        {{ desk.pause.pausedBy ?? 'Nhân viên' }} tạm ngừng lúc {{ describeMoment(desk.pause.pausedAt, desk.now) }} ·
        {{ desk.pause.resumeAt ? 'tự nhận đơn lại lúc ' + describeMoment(desk.pause.resumeAt, desk.now) : 'chờ nhân viên mở lại' }}
      </template>
      <template v-else-if="desk.current.state !== 'OPEN'">
        <strong>Ngoài giờ bán của khách.</strong> Khách đang thấy: {{ desk.current.message }} Quầy vẫn bán bình thường.
      </template>
      <template v-else>Khách đang gửi được đơn qua mã QR.</template>
    </p>
    <el-button v-if="desk.pause" link type="primary" :disabled="saving" @click="openDialog">Đổi giờ mở lại</el-button>

    <el-dialog v-model="dialog" title="Tạm ngừng nhận đơn QR" width="min(520px, 94vw)" :close-on-click-modal="false">
      <form id="ordering-pause" class="ordering__form" @submit.prevent="submit">
        <p class="desk-subtle">
          Khách vẫn xem được thực đơn nhưng không gửi được đơn mới, gồm cả đơn giao hàng. Quầy vẫn bán, đơn đã nhận vẫn pha và thu tiền.
        </p>
        <label>
          <span>Lý do, khách sẽ thấy câu này</span>
          <el-input v-model="reason" maxlength="120" :disabled="saving" placeholder="Ví dụ: Quán đang đông" />
        </label>
        <div class="desk-inline-actions">
          <el-button v-for="text in reasons" :key="text" :disabled="saving" @click="reason = text">{{ text }}</el-button>
        </div>
        <label>
          <span>Nhận đơn lại</span>
          <el-select v-model="until" :disabled="saving">
            <el-option v-for="choice in choices" :key="choice.value" :label="choice.label" :value="choice.value" />
          </el-select>
        </label>
        <el-date-picker
          v-if="until === 'time'"
          v-model="resumeTime"
          type="datetime"
          format="HH:mm · DD/MM/YYYY"
          value-format="YYYY-MM-DD HH:mm"
          placeholder="Chọn giờ nhận đơn lại"
          aria-label="Giờ nhận đơn lại"
          :disabled="saving"
        />
        <p v-if="until === 'manual'" class="desk-note">Sang ngày mai khách vẫn chưa đặt được, cho tới khi có người tắt ô này.</p>
      </form>
      <template #footer>
        <el-button :disabled="saving" @click="dialog = false">Quay lại</el-button>
        <el-button type="primary" native-type="submit" form="ordering-pause" :loading="saving" :disabled="!reason.trim() || (until === 'time' && !vietnamEpoch(resumeTime ?? ''))">
          Tạm ngừng
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { getOrderingDesk, pauseOrdering, resumeOrdering, type OrderingDesk } from '@/api/mall/store/shop/hours'
import { describeMoment, vietnamEpoch } from '@/views/mall/store/shop/hours.mjs'
import { useAutoRefresh } from './autoRefresh'

const props = defineProps<{ shopId?: number }>()
const message = useMessage()
const desk = ref<OrderingDesk>()
const saving = ref(false)
const dialog = ref(false)
const reason = ref('')
const until = ref<number | 'time' | 'manual'>(30)
const resumeTime = ref<string>()
const reasons = ['Quán đang đông', 'Tạm hết nguyên liệu', 'Máy đang hỏng']
const choices: { value: number | 'time' | 'manual'; label: string }[] = [
  { value: 15, label: 'Sau 15 phút' },
  { value: 30, label: 'Sau 30 phút' },
  { value: 60, label: 'Sau 1 giờ' },
  { value: 120, label: 'Sau 2 giờ' },
  { value: 'time', label: 'Vào giờ tôi chọn' },
  { value: 'manual', label: 'Khi nhân viên mở lại' }
]
const tone = computed(() => (desk.value?.pause ? 'danger' : desk.value?.current.state === 'OPEN' ? 'done' : 'pending'))

let latestRequest = 0
const load = async () => {
  const branch = props.shopId
  if (branch === undefined) return
  const request = ++latestRequest
  const latest = await getOrderingDesk(branch, true)
  if (request === latestRequest) desk.value = latest
  synced()
}
const { synced } = useAutoRefresh(load, () => props.shopId === undefined || saving.value)
watch(() => props.shopId, () => {
  ++latestRequest
  desk.value = undefined
  dialog.value = false
  load().catch(() => undefined) // Lượt tự cập nhật sau sẽ thử lại.
})

const run = async (action: (branch: number) => Promise<OrderingDesk>, success: string) => {
  const branch = props.shopId
  if (branch === undefined || saving.value) return false
  saving.value = true
  try {
    const latest = await action(branch)
    ++latestRequest // bỏ lượt tải đang chạy từ trước thao tác này
    if (branch === props.shopId) desk.value = latest
    message.success(success)
    return true
  } catch {
    return false // The API client reports the error.
  } finally {
    saving.value = false
  }
}

const openDialog = () => {
  reason.value = desk.value?.pause?.reason ?? ''
  until.value = 30
  resumeTime.value = undefined
  dialog.value = true
}
const submit = async () => {
  const text = reason.value.trim()
  const choice = until.value
  if (!text || saving.value) return
  const saved = await run(async (branch) => {
    // Tính từ giờ máy chủ, vì đồng hồ máy tính bảng có thể lệch.
    const resumeAt = choice === 'manual' ? undefined
      : choice === 'time' ? vietnamEpoch(resumeTime.value ?? '')
        : (await getOrderingDesk(branch)).now + choice * 60_000
    if (choice === 'time' && !resumeAt) throw new Error('Chưa chọn giờ')
    return pauseOrdering(branch, text, resumeAt)
  }, 'Đã tạm ngừng nhận đơn QR')
  if (saved) dialog.value = false
}
const resume = async () => {
  try {
    await message.confirm('Nhận đơn QR trở lại ngay bây giờ?')
  } catch {
    return
  }
  await run(resumeOrdering, 'Đã nhận đơn QR trở lại')
}
</script>

<style scoped>
.ordering {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sd-s1) var(--sd-s4);
  margin-bottom: var(--sd-s3);
  padding: var(--sd-s1) var(--sd-s3);
  border-radius: var(--sd-r-sm);
  background: var(--desk-soft);
}

.ordering > :deep(.el-switch) {
  height: 44px;
}

.ordering > p {
  flex: 1 1 260px;
  margin: 0;
}

.ordering__form {
  display: grid;
  gap: var(--sd-s3);
}

.ordering__form > * {
  margin: 0;
}

.ordering__form label {
  display: grid;
  gap: var(--sd-s2);
  font-weight: var(--sd-fw-semi);
}

.ordering__form :deep(.el-date-editor) {
  width: 100%;
  height: 44px;
}

.ordering__form .desk-inline-actions {
  row-gap: var(--sd-s2);
}
</style>
